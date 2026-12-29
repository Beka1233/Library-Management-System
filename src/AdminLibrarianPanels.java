import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/*
 * =====================================================================
 * FILE: AdminLibrarianPanels.java
 * PURPOSE:
 *   Contains all management screens used by ADMIN and LIBRARIAN roles:
 *     1. Dashboard (live KPIs + recent borrowing activity)
 *     2. Book Management (CRUD, cover image upload/preview, search, sort)
 *     3. Users Management (reused for Student Members AND Admin-only Librarians)
 *     4. Borrow & Return (atomic transactions, automatic fines & reservations)
 *     5. Reservations Queue (mark READY, fulfill loan, cancel, delete)
 *     6. Late Fines (mark PAID, recalculate overdue fines)
 *     7. Reports & Export (all 6 required reports, CSV export, Print)
 *     8. System Settings (Admin-only, saved directly to MySQL `system_settings`)
 * CONCEPTS DEMONSTRATED:
 *   - SWING & AWT GUI (JTable, JSplitPane, JFileChooser, JSpinner, JComboBox)
 *   - EVENT HANDLING (ActionListener & KeyListener live validation)
 *   - EXCEPTION HANDLING (catches InvalidInputException & SQLException)
 *   - MULTITHREADING (SwingWorker keeps UI responsive during MySQL queries)
 * =====================================================================
 */
public final class AdminLibrarianPanels {

    private AdminLibrarianPanels() {}

    // =================================================================
    // 1. DASHBOARD PANEL (with Pending Return Approvals & Role Scope)
    // =================================================================
    public static JPanel createDashboard(Consumer<String> navigate, User currentUser) {
        boolean isAdmin = currentUser.isAdmin();
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        UIStyle.StyledButton refreshBtn = UIStyle.StyledButton.secondary("Refresh");
        panel.add(UIStyle.pageHeader(isAdmin ? "Admin Dashboard" : "Librarian Dashboard",
                "Live summary of books, students, active loans, return approvals, overdue fines, and reservations", refreshBtn), BorderLayout.NORTH);

        UIStyle.StatCard cTitles  = new UIStyle.StatCard("Book Titles", "0", "0 total copies", UIStyle.PRIMARY);
        UIStyle.StatCard cAvail   = new UIStyle.StatCard("Available Copies", "0", "Ready to borrow", UIStyle.SUCCESS);
        UIStyle.StatCard cStuds   = new UIStyle.StatCard("Students", "0", "Registered HU members", UIStyle.INFO);
        UIStyle.StatCard cLibs    = new UIStyle.StatCard("Librarians", "0", "Staff accounts", new Color(80, 62, 148));
        UIStyle.StatCard cActive  = new UIStyle.StatCard("Active Loans", "0", "Currently borrowed", UIStyle.PRIMARY_DARK);
        UIStyle.StatCard cPending = new UIStyle.StatCard("Pending Returns", "0", "Awaiting desk approval", UIStyle.WARNING);
        UIStyle.StatCard cOver    = new UIStyle.StatCard("Overdue Loans", "0", "Auto-flagged daily", UIStyle.DANGER);
        UIStyle.StatCard cFines   = new UIStyle.StatCard("Unpaid Fines", "0.00 ETB", "Pending collection", UIStyle.DANGER);

        JPanel kpis = new JPanel(new GridLayout(2, 4, 12, 12));
        kpis.setOpaque(false);
        kpis.add(cTitles); kpis.add(cAvail);   kpis.add(cStuds); kpis.add(cLibs);
        kpis.add(cActive); kpis.add(cPending); kpis.add(cOver);  kpis.add(cFines);

        // Role Scope Summary Banner (clearly separates Admin vs Librarian duties!)
        UIStyle.RoundedPanel roleBanner = new UIStyle.RoundedPanel(10,
                isAdmin ? new Color(232, 244, 239) : new Color(232, 242, 246), UIStyle.BORDER);
        roleBanner.setLayout(new BorderLayout(10, 0));
        roleBanner.setBorder(new EmptyBorder(8, 14, 8, 14));
        String roleDesc = isAdmin
                ? "<html><b>ADMIN Scope:</b> Full governance — Manage Librarians, edit System Settings, view Audit Log, permanently delete records, &amp; supervise/approve returns.</html>"
                : "<html><b>LIBRARIAN Scope:</b> Daily operations — Manage Books &amp; Students, issue loans, <b>Approve/Reject Returns</b>, manage Reservations &amp; Fines, Reports. <i>(No Delete / Staff / Settings / Audit Log access)</i></html>";
        roleBanner.add(UIStyle.label(roleDesc, UIStyle.FONT_SMALL, UIStyle.TEXT_PRIMARY), BorderLayout.CENTER);
        UIStyle.StyledButton reviewBtn = UIStyle.StyledButton.warning("Review Returns");
        reviewBtn.addActionListener(e -> navigate.accept("BORROWS"));
        roleBanner.add(reviewBtn, BorderLayout.EAST);

        DefaultTableModel tm = readOnlyModel(new String[]{"Record ID", "Student", "Book", "Borrow Date", "Due Date", "Return Date", "Status", "Approval", "Overdue Days", "Fine (ETB)"});
        JTable table = new JTable(tm);
        UIStyle.styleTable(table);
        UIStyle.RoundedPanel recentCard = new UIStyle.RoundedPanel(12);
        recentCard.setLayout(new BorderLayout(0, 8));
        recentCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        recentCard.add(UIStyle.label("Recent Borrowing & Return Activity", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY), BorderLayout.NORTH);
        recentCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel topBlock = new JPanel(new BorderLayout(0, 10));
        topBlock.setOpaque(false);
        topBlock.add(kpis, BorderLayout.NORTH);
        topBlock.add(roleBanner, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(topBlock, BorderLayout.NORTH);
        center.add(recentCard, BorderLayout.CENTER);
        panel.add(center, BorderLayout.CENTER);

        Runnable refresh = () -> new SwingWorker<Void, Void>() {
            DatabaseManager.DashboardStats st;
            List<BorrowRecord> list;
            Exception err;
            @Override protected Void doInBackground() {
                try {
                    DatabaseManager.refreshOverdueAndFines();
                    st = DatabaseManager.getDashboardStats();
                    list = DatabaseManager.getBorrowRecords("ALL", "");
                } catch (Exception e) { err = e; }
                return null;
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                String cur = DatabaseManager.getCurrency();
                cTitles.setValue(String.valueOf(st.titles()));
                cTitles.setSubtitle(st.totalCopies() + " total copies");
                cAvail.setValue(String.valueOf(st.availableCopies()));
                cStuds.setValue(String.valueOf(st.members()));
                cLibs.setValue(String.valueOf(st.librarians()));
                cActive.setValue(String.valueOf(st.activeBorrows()));
                cPending.setValue(String.valueOf(st.pendingReturns()));
                cPending.setSubtitle(st.pendingReservations() + " open reservations");
                cOver.setValue(String.valueOf(st.overdueBorrows()));
                cFines.setValue(String.format("%.2f %s", st.unpaidFines(), cur));
                tm.setRowCount(0);
                for (int i = 0; i < Math.min(12, list.size()); i++) tm.addRow(list.get(i).toTableRow());
            }
        }.execute();

        refreshBtn.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 2. BOOK MANAGEMENT PANEL (CRUD + Cover Upload + Live Validation)
    // =================================================================
    public static JPanel createBookPanel(User actor) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JComboBox<String> fieldBox = new JComboBox<>(new String[]{"All Fields", "Title", "Author", "Category", "Book ID", "ISBN"});
        JTextField searchField = UIStyle.textField(16);
        JCheckBox availOnly = new JCheckBox("Available only"); availOnly.setOpaque(false);
        UIStyle.StyledButton searchBtn = UIStyle.StyledButton.info("Search");
        UIStyle.StyledButton resetBtn  = UIStyle.StyledButton.secondary("Reset");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(fieldBox); bar.add(searchField); bar.add(availOnly); bar.add(searchBtn); bar.add(resetBtn);
        panel.add(UIStyle.pageHeader("Book Management", "Add, update, delete, search, sort books and upload cover images", bar), BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"Book ID", "Title", "Author", "Category", "Publisher", "Year", "ISBN", "Copies", "Status"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        UIStyle.RoundedPanel tCard = new UIStyle.RoundedPanel(12);
        tCard.setLayout(new BorderLayout(0, 6)); tCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        tCard.add(new JScrollPane(table), BorderLayout.CENTER);
        tCard.add(UIStyle.hintLabel("Tip: Click any column header to sort. Select a row to edit or view its cover."), BorderLayout.SOUTH);

        // Right-side editor card
        UIStyle.BookCoverView coverView = new UIStyle.BookCoverView(130, 175);
        JLabel codeLbl   = UIStyle.label("(Auto)", UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY);
        JLabel imgLbl    = UIStyle.hintLabel("Default generated cover");
        JLabel hintLbl   = UIStyle.hintLabel("Author & Category cannot contain numbers.");
        JTextField titleF = UIStyle.textField(16);
        JTextField authorF = UIStyle.textField(16);
        JTextField catF = UIStyle.textField(16);
        JTextField pubF = UIStyle.textField(16);
        JTextField isbnF = UIStyle.textField(16);
        JSpinner yearSp = new JSpinner(new SpinnerNumberModel(2024, 1000, 2100, 1));
        JSpinner totalSp = new JSpinner(new SpinnerNumberModel(1, 0, 999, 1));
        JSpinner availSp = new JSpinner(new SpinnerNumberModel(1, 0, 999, 1));
        JTextArea descA = new JTextArea(3, 16); descA.setLineWrap(true); descA.setWrapStyleWord(true); descA.setFont(UIStyle.FONT_BODY);

        // EVENT HANDLING: KeyListeners block numbers in Author & Category immediately!
        SecurityUtil.attachNoDigitsFilter(authorF, hintLbl, "Author Name");
        SecurityUtil.attachNoDigitsFilter(catF, hintLbl, "Category");

        List<Book> books = new ArrayList<>();
        Book[] selected = new Book[1];
        byte[][] uploadedBytes = new byte[1][];
        String[] uploadedName = new String[1];

        UIStyle.RoundedPanel fCard = new UIStyle.RoundedPanel(12);
        fCard.setLayout(new BorderLayout(0, 8)); fCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        fCard.setMinimumSize(new Dimension(350, 400));

        JPanel covHead = new JPanel(new BorderLayout(10, 4)); covHead.setOpaque(false);
        covHead.add(coverView, BorderLayout.WEST);
        JPanel covInfo = new JPanel(); covInfo.setOpaque(false); covInfo.setLayout(new BoxLayout(covInfo, BoxLayout.Y_AXIS));
        covInfo.add(UIStyle.label("Book Cover", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY));
        covInfo.add(UIStyle.hintLabel("PNG/JPG/GIF (max 5 MB)"));
        covInfo.add(Box.createVerticalStrut(6));
        UIStyle.StyledButton upBtn = UIStyle.StyledButton.info("Upload Cover...");
        covInfo.add(upBtn);
        covInfo.add(Box.createVerticalStrut(4));
        covInfo.add(imgLbl);
        covInfo.add(Box.createVerticalStrut(8));
        covInfo.add(UIStyle.label("Book ID:", UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY));
        covInfo.add(codeLbl);
        covHead.add(covInfo, BorderLayout.CENTER);
        fCard.add(covHead, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout()); fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 4, 4, 4); gc.fill = GridBagConstraints.HORIZONTAL;
        int r = 0;
        r = addRow(fields, gc, r, "Title *", titleF);
        r = addRow(fields, gc, r, "Author (no digits) *", authorF);
        r = addRow(fields, gc, r, "Category (no digits) *", catF);
        r = addRow(fields, gc, r, "Publisher *", pubF);
        r = addRow(fields, gc, r, "ISBN", isbnF);
        r = addRow(fields, gc, r, "Year *", yearSp);
        r = addRow(fields, gc, r, "Total Copies *", totalSp);
        r = addRow(fields, gc, r, "Available *", availSp);
        r = addRow(fields, gc, r, "Description", new JScrollPane(descA));
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2; fields.add(hintLbl, gc);
        fCard.add(new JScrollPane(fields), BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(2, 2, 8, 8)); btns.setOpaque(false);
        UIStyle.StyledButton addBtn = UIStyle.StyledButton.primary("Add Book");
        UIStyle.StyledButton updBtn = UIStyle.StyledButton.info("Update Book");
        UIStyle.StyledButton delBtn = UIStyle.StyledButton.danger(actor.canDeleteRecords() ? "Delete Book" : "Delete (Admin Only)");
        delBtn.setEnabled(actor.canDeleteRecords());
        if (!actor.canDeleteRecords()) delBtn.setToolTipText("Only Administrators can permanently delete books.");
        UIStyle.StyledButton clrBtn = UIStyle.StyledButton.secondary("Clear Form");
        btns.add(addBtn); btns.add(updBtn); btns.add(delBtn); btns.add(clrBtn);
        fCard.add(btns, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tCard, fCard);
        split.setResizeWeight(0.60); split.setDividerSize(8); split.setBorder(null); split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);

        Runnable clear = () -> {
            selected[0] = null; uploadedBytes[0] = null; uploadedName[0] = null; table.clearSelection();
            codeLbl.setText("(Auto)"); titleF.setText(""); authorF.setText(""); catF.setText("");
            pubF.setText(""); isbnF.setText(""); yearSp.setValue(2024); totalSp.setValue(1); availSp.setValue(1);
            descA.setText(""); coverView.setPlaceholder("No Cover", ""); imgLbl.setText("Default generated cover");
            hintLbl.setText("Author & Category cannot contain numbers."); hintLbl.setForeground(UIStyle.TEXT_SECONDARY);
        };

        Runnable refresh = () -> new SwingWorker<List<Book>, Void>() {
            Exception err;
            @Override protected List<Book> doInBackground() {
                try { return DatabaseManager.searchBooks(searchField.getText(), String.valueOf(fieldBox.getSelectedItem()), availOnly.isSelected()); }
                catch (Exception e) { err = e; return List.of(); }
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                try {
                    books.clear(); books.addAll(get()); tm.setRowCount(0);
                    for (Book b : books) tm.addRow(b.toTableRow());
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        }.execute();

        // EVENT HANDLING: Table selection loads full book including cover BLOB
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                Book rowBook = books.get(table.convertRowIndexToModel(table.getSelectedRow()));
                new SwingWorker<Book, Void>() {
                    @Override protected Book doInBackground() throws Exception { return DatabaseManager.getBookById(rowBook.getBookId()); }
                    @Override protected void done() {
                        try {
                            Book b = get(); if (b == null) return;
                            selected[0] = b; uploadedBytes[0] = null; uploadedName[0] = null;
                            codeLbl.setText(b.getBookCode()); titleF.setText(b.getTitle()); authorF.setText(b.getAuthor());
                            catF.setText(b.getCategory()); pubF.setText(b.getPublisher());
                            isbnF.setText(b.getIsbn() == null ? "" : b.getIsbn());
                            yearSp.setValue(b.getYear()); totalSp.setValue(b.getTotalCopies()); availSp.setValue(b.getAvailableCopies());
                            descA.setText(b.getDescription() == null ? "" : b.getDescription());
                            coverView.setCoverBytes(b.getCoverImage(), b.getTitle(), b.getAuthor());
                            imgLbl.setText(b.getCoverFilename() != null ? b.getCoverFilename() : "Default generated cover");
                        } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
                    }
                }.execute();
            }
        });

        // EVENT HANDLING: Upload Cover Image
        upBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF)", "png", "jpg", "jpeg", "gif"));
            if (fc.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
                try {
                    File f = fc.getSelectedFile();
                    uploadedBytes[0] = SecurityUtil.readAndValidateImage(f);
                    uploadedName[0] = f.getName();
                    coverView.setCoverBytes(uploadedBytes[0], titleF.getText(), authorF.getText());
                    imgLbl.setText(f.getName());
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        });

        addBtn.addActionListener(e -> {
            try {
                Book b = new Book(0, null, isbnF.getText().trim(), titleF.getText(), authorF.getText(),
                        pubF.getText(), catF.getText(), (Integer) yearSp.getValue(),
                        (Integer) totalSp.getValue(), (Integer) availSp.getValue(),
                        descA.getText().trim(), uploadedBytes[0], uploadedName[0]);
                String code = DatabaseManager.insertBook(b);
                UIStyle.showInfo(panel, "Book added successfully with ID: " + code);
                clear.run(); refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        updBtn.addActionListener(e -> {
            if (selected[0] == null) { UIStyle.showWarning(panel, "Select a book to update first."); return; }
            try {
                Book b = new Book(selected[0].getBookId(), selected[0].getBookCode(), isbnF.getText().trim(),
                        titleF.getText(), authorF.getText(), pubF.getText(), catF.getText(),
                        (Integer) yearSp.getValue(), (Integer) totalSp.getValue(), (Integer) availSp.getValue(),
                        descA.getText().trim(), uploadedBytes[0], uploadedName[0]);
                DatabaseManager.updateBook(b);
                UIStyle.showInfo(panel, "Book '" + b.getBookCode() + "' updated.");
                uploadedBytes[0] = null; refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        delBtn.addActionListener(e -> {
            if (selected[0] == null) { UIStyle.showWarning(panel, "Select a book to delete first."); return; }
            if (!UIStyle.confirm(panel, "Confirm Delete", "Delete book:\n" + selected[0].getDisplaySummary() + "?")) return;
            try {
                DatabaseManager.deleteBook(selected[0].getBookId(), actor);
                UIStyle.showInfo(panel, "Book deleted.");
                clear.run(); refresh.run();
            } catch (Exception ex) {
                UIStyle.showError(panel, "Cannot delete book (it may have borrow records).\n" + ex.getMessage());
            }
        });

        clrBtn.addActionListener(e -> clear.run());
        searchBtn.addActionListener(e -> refresh.run());
        searchField.addActionListener(e -> refresh.run());
        availOnly.addActionListener(e -> refresh.run());
        resetBtn.addActionListener(e -> { searchField.setText(""); fieldBox.setSelectedIndex(0); availOnly.setSelected(false); refresh.run(); });

        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 3. USERS PANEL (Reused for Student Members AND Admin-only Librarians!)
    // =================================================================
    public static JPanel createUsersPanel(User.Role role, String title, String subtitle, User actor) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JTextField searchF = UIStyle.textField(16);
        UIStyle.StyledButton searchBtn = UIStyle.StyledButton.info("Search");
        UIStyle.StyledButton resetBtn  = UIStyle.StyledButton.secondary("Reset");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(UIStyle.label("Search:", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_SECONDARY));
        bar.add(searchF); bar.add(searchBtn); bar.add(resetBtn);
        panel.add(UIStyle.pageHeader(title, subtitle, bar), BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"HU ID", "Full Name", "HU Email", "Phone", "Building / Dorm", "Registered", "Status"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        UIStyle.RoundedPanel tCard = new UIStyle.RoundedPanel(12);
        tCard.setLayout(new BorderLayout()); tCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        tCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JTextField huIdF  = UIStyle.textField(16);
        JTextField nameF  = UIStyle.textField(16);
        JTextField emailF = UIStyle.textField(16);
        JTextField phoneF = UIStyle.textField(16);
        JTextField addrF  = UIStyle.textField(16);
        JTextField buildF = UIStyle.textField(16);
        JTextField dormF  = UIStyle.textField(16);
        JPasswordField passF = UIStyle.passwordField(16);
        JCheckBox activeChk = new JCheckBox("Account Active", true); activeChk.setOpaque(false);
        JLabel hintLbl = UIStyle.hintLabel("Phone: 09XXXXXXXX | Building: include letters | Dorm: digits only");

        // EVENT HANDLING: Live KeyListener + DocumentListener + ActionListener + FocusListener
        SecurityUtil.attachUniversityIdFilter(huIdF, hintLbl);
        SecurityUtil.attachNoDigitsFilter(nameF, hintLbl, "Full Name");
        SecurityUtil.attachPhoneFilter(phoneF, hintLbl);
        SecurityUtil.attachBuildingNameFilter(buildF, hintLbl);
        SecurityUtil.attachDormNumberFilter(dormF, hintLbl);

        List<User> list = new ArrayList<>();
        User[] selected = new User[1];

        UIStyle.RoundedPanel fCard = new UIStyle.RoundedPanel(12);
        fCard.setLayout(new BorderLayout(0, 8)); fCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        fCard.setMinimumSize(new Dimension(340, 400));
        fCard.add(UIStyle.label(role == User.Role.LIBRARIAN ? "Librarian Account" : "Student Account",
                UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY), BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout()); fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 4, 5, 4); gc.fill = GridBagConstraints.HORIZONTAL;
        int r = 0;
        r = addRow(fields, gc, r, "HU ID (1201/17) *", huIdF);
        r = addRow(fields, gc, r, "Full Name *", nameF);
        r = addRow(fields, gc, r, "HU Email *", emailF);
        r = addRow(fields, gc, r, "Phone (09XXXXXXXX) *", phoneF);
        r = addRow(fields, gc, r, "Address *", addrF);
        r = addRow(fields, gc, r, "Building Name *", buildF);
        r = addRow(fields, gc, r, "Dorm / Office # *", dormF);
        r = addRow(fields, gc, r, "Password (new) *", passF);
        gc.gridx = 1; gc.gridy = r++; fields.add(activeChk, gc);
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2; fields.add(hintLbl, gc);
        fCard.add(new JScrollPane(fields), BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(role == User.Role.MEMBER ? 3 : 2, 2, 8, 8)); btns.setOpaque(false);
        UIStyle.StyledButton addBtn = UIStyle.StyledButton.primary("Add " + (role == User.Role.LIBRARIAN ? "Librarian" : "Student"));
        UIStyle.StyledButton updBtn = UIStyle.StyledButton.info("Update");
        UIStyle.StyledButton delBtn = UIStyle.StyledButton.danger(actor.canDeleteRecords() ? "Delete" : "Delete (Admin Only)");
        delBtn.setEnabled(actor.canDeleteRecords());
        if (!actor.canDeleteRecords()) delBtn.setToolTipText("Librarians can deactivate accounts instead of deleting them.");
        UIStyle.StyledButton clrBtn = UIStyle.StyledButton.secondary("Clear");
        btns.add(addBtn); btns.add(updBtn); btns.add(delBtn); btns.add(clrBtn);
        if (role == User.Role.MEMBER) {
            UIStyle.StyledButton histBtn = UIStyle.StyledButton.warning("Borrow History");
            histBtn.addActionListener(e -> {
                if (selected[0] == null) { UIStyle.showWarning(panel, "Select a student first."); return; }
                try {
                    List<BorrowRecord> h = DatabaseManager.getBorrowRecordsByUser(selected[0].getUserId());
                    DefaultTableModel hm = readOnlyModel(new String[]{"Record ID", "Student", "Book", "Borrow Date", "Due Date", "Return Date", "Status", "Approval", "Overdue Days", "Fine (ETB)"});
                    for (BorrowRecord br : h) hm.addRow(br.toTableRow());
                    JTable ht = new JTable(hm); UIStyle.styleTable(ht);
                    JScrollPane sp = new JScrollPane(ht); sp.setPreferredSize(new Dimension(880, 300));
                    JOptionPane.showMessageDialog(panel, sp, "Borrow History — " + selected[0].getDisplaySummary(), JOptionPane.PLAIN_MESSAGE);
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            });
            btns.add(histBtn);
        }
        fCard.add(btns, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tCard, fCard);
        split.setResizeWeight(0.62); split.setDividerSize(8); split.setBorder(null); split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);

        Runnable clear = () -> {
            selected[0] = null; table.clearSelection();
            huIdF.setText(""); huIdF.setEnabled(true); passF.setText(""); passF.setEnabled(true);
            nameF.setText(""); emailF.setText(""); phoneF.setText(""); addrF.setText("");
            buildF.setText(""); dormF.setText(""); activeChk.setSelected(true);
        };

        Runnable refresh = () -> new SwingWorker<List<User>, Void>() {
            Exception err;
            @Override protected List<User> doInBackground() {
                try { return DatabaseManager.getUsersByRole(role, searchF.getText()); }
                catch (Exception e) { err = e; return List.of(); }
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                try {
                    list.clear(); list.addAll(get()); tm.setRowCount(0);
                    for (User u : list) tm.addRow(u.toTableRow());
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        }.execute();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                User u = list.get(table.convertRowIndexToModel(table.getSelectedRow()));
                selected[0] = u;
                huIdF.setText(u.getUniversityId()); huIdF.setEnabled(false);
                passF.setText(""); passF.setEnabled(false);
                nameF.setText(u.getFullName()); emailF.setText(u.getEmail());
                phoneF.setText(u.getPhone()); addrF.setText(u.getAddress());
                buildF.setText(u.getBuildingName()); dormF.setText(u.getDormNumber());
                activeChk.setSelected(u.isActive());
            }
        });

        addBtn.addActionListener(e -> {
            try {
                String pw = new String(passF.getPassword());
                User u = DatabaseManager.registerUser(huIdF.getText(), pw, pw, nameF.getText(),
                        emailF.getText(), phoneF.getText(), addrF.getText(), buildF.getText(), dormF.getText(), role);
                DatabaseManager.logActivity(actor.getUserId(), "USER_CREATED", "Created " + role + " " + u.getUniversityId());
                UIStyle.showInfo(panel, u.getEntityType() + " registered: " + u.getUniversityId());
                clear.run(); refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        updBtn.addActionListener(e -> {
            if (selected[0] == null) { UIStyle.showWarning(panel, "Select an account to update."); return; }
            try {
                DatabaseManager.updateUserProfile(selected[0], nameF.getText(), emailF.getText(),
                        phoneF.getText(), addrF.getText(), buildF.getText(), dormF.getText(), activeChk.isSelected());
                UIStyle.showInfo(panel, "Account updated successfully.");
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        delBtn.addActionListener(e -> {
            if (selected[0] == null) { UIStyle.showWarning(panel, "Select an account to delete."); return; }
            if (!UIStyle.confirm(panel, "Confirm Delete", "Delete account:\n" + selected[0].getDisplaySummary() + "?")) return;
            try {
                DatabaseManager.deleteUserById(selected[0].getUserId(), actor);
                UIStyle.showInfo(panel, "Account deleted.");
                clear.run(); refresh.run();
            } catch (Exception ex) {
                UIStyle.showError(panel, "Cannot delete account (may have loan history). Deactivate it instead.\n" + ex.getMessage());
            }
        });

        clrBtn.addActionListener(e -> clear.run());
        searchBtn.addActionListener(e -> refresh.run());
        searchF.addActionListener(e -> refresh.run());
        resetBtn.addActionListener(e -> { searchF.setText(""); refresh.run(); });

        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 4. BORROW & RETURN PANEL (2-Step Return Approval Workflow!)
    // =================================================================
    public static JPanel createBorrowReturnPanel(User staff) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        JComboBox<String> statusBox = new JComboBox<>(new String[]{"ALL", "RETURN_PENDING", "OVERDUE", "ACTIVE", "RETURNED"});
        JTextField searchF = UIStyle.textField(14);
        UIStyle.StyledButton filterBtn = UIStyle.StyledButton.info("Filter");
        UIStyle.StyledButton syncBtn   = UIStyle.StyledButton.warning("Sync Overdue");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(statusBox); bar.add(searchF); bar.add(filterBtn); bar.add(syncBtn);
        panel.add(UIStyle.pageHeader("Borrow & Return Approvals",
                "Issue books, APPROVE or REJECT student return requests (physical inspection required), and track overdue fines", bar), BorderLayout.NORTH);

        JComboBox<UserItem> userBox = new JComboBox<>();
        JComboBox<BookItem> bookBox = new JComboBox<>();
        JTextField notesF = UIStyle.textField(12);
        UIStyle.StyledButton issueBtn = UIStyle.StyledButton.primary("Issue Book");

        UIStyle.RoundedPanel issueCard = new UIStyle.RoundedPanel(12);
        issueCard.setLayout(new GridBagLayout()); issueCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        GridBagConstraints gc = new GridBagConstraints(); gc.insets = new Insets(4, 6, 4, 6); gc.fill = GridBagConstraints.HORIZONTAL;
        gc.gridx = 0; gc.weightx = 0; issueCard.add(UIStyle.label("Student:", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 1; gc.weightx = 0.35; issueCard.add(userBox, gc);
        gc.gridx = 2; gc.weightx = 0; issueCard.add(UIStyle.label("Book:", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 3; gc.weightx = 0.40; issueCard.add(bookBox, gc);
        gc.gridx = 4; gc.weightx = 0; issueCard.add(UIStyle.label("Notes:", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 5; gc.weightx = 0.25; issueCard.add(notesF, gc);
        gc.gridx = 6; gc.weightx = 0; issueCard.add(issueBtn, gc);

        DefaultTableModel tm = readOnlyModel(new String[]{"Record ID", "Student", "Book", "Borrow Date", "Due Date", "Return Date", "Status", "Approval", "Overdue Days", "Fine (ETB)"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        List<BorrowRecord> rows = new ArrayList<>();

        UIStyle.RoundedPanel tCard = new UIStyle.RoundedPanel(12);
        tCard.setLayout(new BorderLayout(0, 8)); tCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        tCard.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new BorderLayout()); actions.setOpaque(false);
        actions.add(UIStyle.hintLabel("Unapproved RETURN_PENDING books stay counted as borrowed and continue accruing overdue fines if late."), BorderLayout.WEST);
        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); rightBtns.setOpaque(false);
        UIStyle.StyledButton retBtn = UIStyle.StyledButton.primary("Approve Return");
        UIStyle.StyledButton rejBtn = UIStyle.StyledButton.warning("Reject Return");
        UIStyle.StyledButton delBtn = UIStyle.StyledButton.danger(staff.canDeleteRecords() ? "Delete Returned" : "Delete (Admin Only)");
        delBtn.setEnabled(staff.canDeleteRecords());
        if (!staff.canDeleteRecords()) delBtn.setToolTipText("Only Administrators can permanently delete returned records.");
        rightBtns.add(retBtn); rightBtns.add(rejBtn); rightBtns.add(delBtn);
        actions.add(rightBtns, BorderLayout.EAST);
        tCard.add(actions, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 12)); center.setOpaque(false);
        center.add(issueCard, BorderLayout.NORTH); center.add(tCard, BorderLayout.CENTER);
        panel.add(center, BorderLayout.CENTER);

        Runnable refresh = () -> new SwingWorker<Void, Void>() {
            List<User> us; List<Book> bs; List<BorrowRecord> brs; Exception err;
            @Override protected Void doInBackground() {
                try {
                    us = DatabaseManager.getUsersByRole(User.Role.MEMBER, "");
                    bs = DatabaseManager.searchBooks("", "All Fields", false);
                    brs = DatabaseManager.getBorrowRecords(String.valueOf(statusBox.getSelectedItem()), searchF.getText());
                } catch (Exception e) { err = e; }
                return null;
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                userBox.removeAllItems(); for (User u : us) userBox.addItem(new UserItem(u));
                bookBox.removeAllItems(); for (Book b : bs) bookBox.addItem(new BookItem(b));
                rows.clear(); rows.addAll(brs); tm.setRowCount(0);
                for (BorrowRecord r : rows) tm.addRow(r.toTableRow());
            }
        }.execute();

        issueBtn.addActionListener(e -> {
            UserItem ui = (UserItem) userBox.getSelectedItem();
            BookItem bi = (BookItem) bookBox.getSelectedItem();
            if (ui == null || bi == null) { UIStyle.showWarning(panel, "Select a student and a book."); return; }
            try {
                UIStyle.showInfo(panel, DatabaseManager.borrowBook(ui.u.getUserId(), bi.b.getBookId(), notesF.getText(), staff.getUserId()));
                notesF.setText(""); refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        retBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a borrow record first."); return; }
            BorrowRecord rec = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            if (rec.getStatus() == BorrowRecord.Status.RETURNED) {
                UIStyle.showWarning(panel, "This return is already approved."); return;
            }
            String prompt = rec.getStatus() == BorrowRecord.Status.RETURN_PENDING
                    ? "Confirm you received the physical book and APPROVE return:\n" + rec.getDisplaySummary()
                    : "Mark direct desk return as APPROVED by " + staff.getFullName() + ":\n" + rec.getDisplaySummary();
            if (!UIStyle.confirm(panel, "Approve Return", prompt)) return;
            try {
                UIStyle.showInfo(panel, DatabaseManager.approveReturn(rec.getRecordId(), staff));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        rejBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a RETURN_PENDING record to reject."); return; }
            BorrowRecord rec = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            if (rec.getStatus() != BorrowRecord.Status.RETURN_PENDING) {
                UIStyle.showWarning(panel, "Only RETURN_PENDING requests can be rejected."); return;
            }
            String reason = JOptionPane.showInputDialog(panel,
                    "Enter reason for rejecting return request for '" + rec.getBookTitle() + "':",
                    "Physical book not received at library desk");
            if (reason == null) return;
            try {
                UIStyle.showInfo(panel, DatabaseManager.rejectReturn(rec.getRecordId(), staff, reason));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        delBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a returned record to delete."); return; }
            BorrowRecord rec = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            if (rec.getStatus() != BorrowRecord.Status.RETURNED) { UIStyle.showWarning(panel, "Only RETURNED records can be deleted."); return; }
            if (!UIStyle.confirm(panel, "Confirm Delete", "Delete record " + rec.getRecordCode() + "?")) return;
            try { DatabaseManager.deleteReturnedRecord(rec.getRecordId(), staff); refresh.run(); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        syncBtn.addActionListener(e -> {
            try {
                int n = DatabaseManager.refreshOverdueAndFines();
                UIStyle.showInfo(panel, "Overdue status, pending-return fines & expired reservations synced! Newly flagged: " + n);
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        filterBtn.addActionListener(e -> refresh.run());
        statusBox.addActionListener(e -> refresh.run());
        searchF.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 5. RESERVATIONS PANEL (FIFO Queue + Hold Expiration)
    // =================================================================
    public static JPanel createReservationsPanel(User staff) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        JComboBox<String> statusBox = new JComboBox<>(new String[]{"ALL", "PENDING", "READY", "FULFILLED", "EXPIRED", "CANCELLED"});
        JTextField searchF = UIStyle.textField(14);
        UIStyle.StyledButton filterBtn = UIStyle.StyledButton.info("Filter");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(statusBox); bar.add(searchF); bar.add(filterBtn);
        panel.add(UIStyle.pageHeader("Book Reservations (FIFO Queue)",
                "Manage serialized First-Come, First-Served queues for unavailable books", bar), BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"Res ID", "Student", "Book", "Reserved At", "Queue #", "Available", "Hold Until", "Status"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        List<Reservation> rows = new ArrayList<>();

        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(12);
        card.setLayout(new BorderLayout(0, 8)); card.setBorder(new EmptyBorder(12, 14, 12, 14));
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); acts.setOpaque(false);
        UIStyle.StyledButton readyBtn = UIStyle.StyledButton.info("Mark Ready (Start Hold)");
        UIStyle.StyledButton fulfillBtn = UIStyle.StyledButton.primary("Fulfill (Issue Loan)");
        UIStyle.StyledButton cancelBtn = UIStyle.StyledButton.warning("Cancel");
        UIStyle.StyledButton delBtn = UIStyle.StyledButton.danger(staff.canDeleteRecords() ? "Delete" : "Delete (Admin Only)");
        delBtn.setEnabled(staff.canDeleteRecords());
        if (!staff.canDeleteRecords()) delBtn.setToolTipText("Librarians can cancel reservations; only Admins can delete them.");
        acts.add(readyBtn); acts.add(fulfillBtn); acts.add(cancelBtn); acts.add(delBtn);
        card.add(acts, BorderLayout.SOUTH);
        panel.add(card, BorderLayout.CENTER);

        Runnable refresh = () -> {
            try {
                rows.clear();
                rows.addAll(DatabaseManager.getReservations(String.valueOf(statusBox.getSelectedItem()), searchF.getText()));
                tm.setRowCount(0);
                for (Reservation r : rows) tm.addRow(r.toTableRow());
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        };

        readyBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) return;
            Reservation r = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            try { DatabaseManager.updateReservationStatus(r.getReservationId(), Reservation.Status.READY); refresh.run(); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });
        fulfillBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) return;
            Reservation r = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            try {
                UIStyle.showInfo(panel, DatabaseManager.borrowBook(r.getUserId(), r.getBookId(), "Fulfilled " + r.getReservationCode(), staff.getUserId()));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });
        cancelBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) return;
            Reservation r = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            try { DatabaseManager.updateReservationStatus(r.getReservationId(), Reservation.Status.CANCELLED); refresh.run(); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });
        delBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) return;
            Reservation r = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            if (!UIStyle.confirm(panel, "Confirm Delete", "Delete reservation " + r.getReservationCode() + "?")) return;
            try { DatabaseManager.deleteReservation(r.getReservationId(), staff); refresh.run(); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        filterBtn.addActionListener(e -> refresh.run());
        statusBox.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 6. LATE FINES PANEL
    // =================================================================
    public static JPanel createFinesPanel(User staff) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        JComboBox<String> statusBox = new JComboBox<>(new String[]{"ALL", "UNPAID", "PAID"});
        JTextField searchF = UIStyle.textField(14);
        UIStyle.StyledButton filterBtn = UIStyle.StyledButton.info("Filter");
        UIStyle.StyledButton recalcBtn = UIStyle.StyledButton.warning("Recalculate Fines");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(statusBox); bar.add(searchF); bar.add(filterBtn); bar.add(recalcBtn);
        panel.add(UIStyle.pageHeader("Late-Return Fines", "Automatically calculated using rate stored in MySQL system_settings", bar), BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"Fine ID", "Record ID", "Student", "Book Title", "Days Late", "Rate", "Amount (ETB)", "Status", "Assessed", "Paid Date"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        JLabel sumLbl = UIStyle.label("Unpaid: 0.00 ETB | Paid: 0.00 ETB", UIStyle.FONT_BODY_BOLD, UIStyle.DANGER);
        List<Fine> rows = new ArrayList<>();

        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(12);
        card.setLayout(new BorderLayout(0, 8)); card.setBorder(new EmptyBorder(12, 14, 12, 14));
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel bot = new JPanel(new BorderLayout()); bot.setOpaque(false);
        bot.add(sumLbl, BorderLayout.WEST);
        UIStyle.StyledButton payBtn = UIStyle.StyledButton.primary("Mark Selected Paid");
        bot.add(payBtn, BorderLayout.EAST);
        card.add(bot, BorderLayout.SOUTH);
        panel.add(card, BorderLayout.CENTER);

        Runnable refresh = () -> {
            try {
                rows.clear();
                rows.addAll(DatabaseManager.getFines(String.valueOf(statusBox.getSelectedItem()), searchF.getText()));
                tm.setRowCount(0);
                double unpaid = 0, paid = 0;
                for (Fine f : rows) {
                    tm.addRow(f.toTableRow());
                    if (f.getStatus() == Fine.Status.PAID) paid += f.getAmount();
                    else unpaid += f.getAmount();
                }
                sumLbl.setText(String.format("Unpaid: %.2f %s   |   Collected: %.2f %s",
                        unpaid, DatabaseManager.getCurrency(), paid, DatabaseManager.getCurrency()));
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        };

        payBtn.addActionListener(e -> {
            if (table.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a fine record."); return; }
            Fine f = rows.get(table.convertRowIndexToModel(table.getSelectedRow()));
            if (f.getStatus() == Fine.Status.PAID) { UIStyle.showWarning(panel, "Already paid."); return; }
            if (!UIStyle.confirm(panel, "Confirm Payment", "Mark fine " + f.getFineCode() + " as PAID?")) return;
            try { DatabaseManager.markFinePaid(f.getFineId(), staff); UIStyle.showInfo(panel, "Fine marked PAID."); refresh.run(); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        recalcBtn.addActionListener(e -> {
            try { DatabaseManager.refreshOverdueAndFines(); refresh.run(); UIStyle.showInfo(panel, "Fines recalculated."); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        filterBtn.addActionListener(e -> refresh.run());
        statusBox.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 7. REPORTS & EXPORT PANEL (All 6 Group 2 Reports)
    // =================================================================
    public static JPanel createReportsPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        JComboBox<String> typeBox = new JComboBox<>(new String[]{
                "Borrowed Books", "Returned Books", "Overdue Books", "Reservations", "Fines", "Available Books"
        });
        UIStyle.StyledButton genBtn = UIStyle.StyledButton.primary("Generate");
        UIStyle.StyledButton csvBtn = UIStyle.StyledButton.info("Export CSV");
        UIStyle.StyledButton prtBtn = UIStyle.StyledButton.secondary("Print");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(typeBox); bar.add(genBtn); bar.add(csvBtn); bar.add(prtBtn);
        panel.add(UIStyle.pageHeader("Reports & Export", "Generate, print, or export CSV for all 6 library reports", bar), BorderLayout.NORTH);

        JLabel titleLbl = UIStyle.label("Select a report", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY);
        JLabel sumLbl   = UIStyle.label(" ", UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY);
        DefaultTableModel tm = new DefaultTableModel() { @Override public boolean isCellEditable(int r, int c) { return false; } };
        JTable table = new JTable(tm); UIStyle.styleTable(table);

        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(12);
        card.setLayout(new BorderLayout(0, 8)); card.setBorder(new EmptyBorder(14, 16, 14, 16));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.add(titleLbl, BorderLayout.WEST);
        top.add(UIStyle.label("Date: " + LocalDate.now(), UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY), BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        card.add(sumLbl, BorderLayout.SOUTH);
        panel.add(card, BorderLayout.CENTER);

        Runnable refresh = () -> {
            try {
                DatabaseManager.refreshOverdueAndFines();
                DatabaseManager.ReportData data = DatabaseManager.generateReport(String.valueOf(typeBox.getSelectedItem()));
                titleLbl.setText(data.title());
                tm.setDataVector(data.rows().toArray(new Object[0][]), data.columns());
                sumLbl.setText(data.summary());
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        };

        csvBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setSelectedFile(new File("library_report_" + LocalDate.now() + ".csv"));
            fc.setFileFilter(new FileNameExtensionFilter("CSV (*.csv)", "csv"));
            if (fc.showSaveDialog(panel) == JFileChooser.APPROVE_OPTION) {
                try {
                    File f = fc.getSelectedFile();
                    if (!f.getName().toLowerCase().endsWith(".csv")) f = new File(f.getAbsolutePath() + ".csv");
                    SecurityUtil.exportTableToCsv(tm, f);
                    UIStyle.showInfo(panel, "Exported to:\n" + f.getAbsolutePath());
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        });

        prtBtn.addActionListener(e -> {
            try { table.print(JTable.PrintMode.FIT_WIDTH, new MessageFormat(titleLbl.getText()), new MessageFormat("Page {0}")); }
            catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        genBtn.addActionListener(e -> refresh.run());
        typeBox.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 8. SYSTEM SETTINGS PANEL (ADMIN ONLY — Stored in MySQL!)
    // =================================================================
    public static JPanel createSettingsPanel(Runnable onSavedCallback, User admin) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        panel.add(UIStyle.pageHeader("System Settings (Admin Only)",
                "All library rules are stored in MySQL table `system_settings` and take effect immediately", null), BorderLayout.NORTH);

        JTextField libNameF  = UIStyle.textField(24);
        JSpinner maxBooksSp  = new JSpinner(new SpinnerNumberModel(3, 1, 20, 1));
        JSpinner loanDaysSp  = new JSpinner(new SpinnerNumberModel(7, 1, 90, 1));
        JSpinner holdHrsSp   = new JSpinner(new SpinnerNumberModel(48, 1, 336, 1));
        JTextField fineRateF = UIStyle.textField(12);
        JTextField currencyF = UIStyle.textField(10);

        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(12);
        card.setLayout(new BorderLayout(0, 14)); card.setBorder(new EmptyBorder(22, 26, 22, 26));
        card.setMaximumSize(new Dimension(620, 410));

        JPanel form = new JPanel(new GridBagLayout()); form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 8, 8, 8); gc.fill = GridBagConstraints.HORIZONTAL;
        int r = 0;
        r = addRow(form, gc, r, "Library Name", libNameF);
        r = addRow(form, gc, r, "Max Borrow Books per Student", maxBooksSp);
        r = addRow(form, gc, r, "Default Loan Duration (days)", loanDaysSp);
        r = addRow(form, gc, r, "Reservation READY Hold (hours)", holdHrsSp);
        r = addRow(form, gc, r, "Late Fine per Day", fineRateF);
        addRow(form, gc, r, "Currency Code", currencyF);
        card.add(form, BorderLayout.CENTER);

        UIStyle.StyledButton saveBtn = UIStyle.StyledButton.primary("Save Settings to MySQL");
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT)); foot.setOpaque(false);
        foot.add(saveBtn);
        card.add(foot, BorderLayout.SOUTH);

        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT)); wrap.setOpaque(false);
        wrap.add(card);
        panel.add(wrap, BorderLayout.CENTER);

        Runnable refresh = () -> {
            libNameF.setText(DatabaseManager.getLibraryName());
            maxBooksSp.setValue(DatabaseManager.getMaxBorrowBooks());
            loanDaysSp.setValue(DatabaseManager.getLoanDays());
            holdHrsSp.setValue(DatabaseManager.getReservationHoldHours());
            fineRateF.setText(String.format("%.2f", DatabaseManager.getFinePerDay()));
            currencyF.setText(DatabaseManager.getCurrency());
        };

        saveBtn.addActionListener(e -> {
            try {
                if (!admin.canManageSystemSettings()) {
                    throw new InvalidInputException("Permission Denied", "Only Administrators can modify System Settings.");
                }
                String name = SecurityUtil.validateNotBlank(libNameF.getText(), "Library Name");
                double rate = Double.parseDouble(fineRateF.getText().trim());
                if (rate < 0) throw new InvalidInputException("Fine rate cannot be negative.");
                String cur = SecurityUtil.validateNameNoDigits(currencyF.getText(), "Currency Code");
                DatabaseManager.updateSetting("library_name", name);
                DatabaseManager.updateSetting("max_borrow_books", String.valueOf(maxBooksSp.getValue()));
                DatabaseManager.updateSetting("loan_days", String.valueOf(loanDaysSp.getValue()));
                DatabaseManager.updateSetting("reservation_hold_hours", String.valueOf(holdHrsSp.getValue()));
                DatabaseManager.updateSetting("fine_per_day", String.format("%.2f", rate));
                DatabaseManager.updateSetting("currency", cur.toUpperCase());
                DatabaseManager.logActivity(admin.getUserId(), "SETTINGS_UPDATED",
                        "max=" + maxBooksSp.getValue() + ", days=" + loanDaysSp.getValue() +
                                ", hold=" + holdHrsSp.getValue() + "h, fine=" + String.format("%.2f %s", rate, cur.toUpperCase()));
                UIStyle.showInfo(panel, "Settings saved to MySQL database successfully!");
                if (onSavedCallback != null) onSavedCallback.run();
            } catch (NumberFormatException nfe) {
                UIStyle.showError(panel, "Fine rate must be a valid number (e.g. 10.00).");
            } catch (Exception ex) {
                UIStyle.showError(panel, ex.getMessage());
            }
        });

        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 9. SYSTEM AUDIT LOG PANEL (ADMIN ONLY)
    // =================================================================
    public static JPanel createAuditLogPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        JTextField searchF = UIStyle.textField(18);
        UIStyle.StyledButton searchBtn = UIStyle.StyledButton.info("Search");
        UIStyle.StyledButton refBtn = UIStyle.StyledButton.secondary("Refresh");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(searchF); bar.add(searchBtn); bar.add(refBtn);
        panel.add(UIStyle.pageHeader("System Audit Log (Admin Only)",
                "Tracks return approvals/rejections, password resets, reservations, deletions, and policy changes", bar), BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"Log #", "Timestamp", "Actor", "Role", "Action", "Details"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(12);
        card.setLayout(new BorderLayout(0, 6)); card.setBorder(new EmptyBorder(12, 14, 12, 14));
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        card.add(UIStyle.hintLabel("Showing latest 200 security & operational events recorded in MySQL table `activity_log`."), BorderLayout.SOUTH);
        panel.add(card, BorderLayout.CENTER);

        Runnable refresh = () -> new SwingWorker<List<DatabaseManager.ActivityLog>, Void>() {
            Exception err;
            @Override protected List<DatabaseManager.ActivityLog> doInBackground() {
                try { return DatabaseManager.getActivityLogs(searchF.getText()); }
                catch (Exception e) { err = e; return List.of(); }
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                try {
                    tm.setRowCount(0);
                    for (DatabaseManager.ActivityLog log : get()) {
                        tm.addRow(new Object[]{log.logId(), log.createdAt(), log.actor(), log.role(), log.action(), log.details()});
                    }
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        }.execute();

        searchBtn.addActionListener(e -> refresh.run());
        searchF.addActionListener(e -> refresh.run());
        refBtn.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // ---- Small Helpers ----
    private record UserItem(User u) { @Override public String toString() { return u.getUniversityId() + " - " + u.getFullName(); } }
    private record BookItem(Book b) { @Override public String toString() { return b.getBookCode() + " - " + b.getTitle() + " (" + b.getAvailableCopies() + " avail)"; } }

    private static DefaultTableModel readOnlyModel(String[] cols) {
        return new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
    }

    private static int addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent c) {
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0.38;
        p.add(UIStyle.label(label, UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 1; gc.weightx = 0.62;
        p.add(c, gc);
        return row + 1;
    }
}

