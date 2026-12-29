
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * =====================================================================
 * FILE: MemberPanels.java
 * PURPOSE:
 *   Contains the student-facing screens (and shared Profile screen):
 *     1. Browse Catalog (search, filter, preview cover, live policy banner, borrow/reserve)
 *     2. My Loans & Student Guide:
 *          - 3 VERTICALLY STACKED guide cards (no cramped same-row tabs!)
 *          - Every button has a live, clear explanation right underneath it
 *            (max loan days, late penalties, 2-step return approval, FIFO queue)
 *     3. My Profile (update info with live listeners, change password, view Role Permissions)
 * CONCEPTS DEMONSTRATED:
 *   - SWING & AWT GUI (JSplitPane, CardLayout, custom stacked Guide Cards, BookCoverView)
 *   - EVENT HANDLING (ActionListener, MouseListener, KeyListener, DocumentListener)
 *   - EXCEPTION HANDLING (catches InvalidInputException & SQLException)
 *   - MULTITHREADING (SwingWorker prevents freezing during DB access)
 * =====================================================================
 */
public final class MemberPanels {

    private MemberPanels() {}

    // =================================================================
    // 1. STUDENT CATALOG PANEL (Browse, Search, Cover Preview, Borrow/Reserve)
    // =================================================================
    public static JPanel createCatalogPanel(User student) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);

        JComboBox<String> fieldBox = new JComboBox<>(new String[]{"All Fields", "Title", "Author", "Category", "ISBN"});
        JTextField searchF = UIStyle.textField(16);
        JCheckBox availOnly = new JCheckBox("Available only"); availOnly.setOpaque(false);
        UIStyle.StyledButton searchBtn = UIStyle.StyledButton.info("Search");
        UIStyle.StyledButton resetBtn  = UIStyle.StyledButton.secondary("Reset");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bar.setOpaque(false);
        bar.add(fieldBox); bar.add(searchF); bar.add(availOnly); bar.add(searchBtn); bar.add(resetBtn);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(UIStyle.pageHeader("Browse Library Books",
                "Search by title, author, or category. Borrow available books or reserve unavailable ones.", bar), BorderLayout.NORTH);

        // Friendly policy quick-guide strip pulled dynamically from MySQL settings
        UIStyle.RoundedPanel guideStrip = new UIStyle.RoundedPanel(10, UIStyle.PRIMARY_LIGHT, UIStyle.BORDER);
        guideStrip.setLayout(new BorderLayout());
        guideStrip.setBorder(new EmptyBorder(8, 14, 8, 14));
        JLabel policyStripLbl = UIStyle.label("Loading library borrowing guide...", UIStyle.FONT_SMALL, UIStyle.PRIMARY_DARK);
        guideStrip.add(policyStripLbl, BorderLayout.CENTER);
        top.add(guideStrip, BorderLayout.SOUTH);
        panel.add(top, BorderLayout.NORTH);

        DefaultTableModel tm = readOnlyModel(new String[]{"Book ID", "Title", "Author", "Category", "Publisher", "Year", "ISBN", "Copies", "Status"});
        JTable table = new JTable(tm); UIStyle.styleTable(table);
        List<Book> books = new ArrayList<>();
        Book[] selected = new Book[1];

        UIStyle.RoundedPanel tCard = new UIStyle.RoundedPanel(12);
        tCard.setLayout(new BorderLayout(0, 6)); tCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        tCard.add(new JScrollPane(table), BorderLayout.CENTER);
        tCard.add(UIStyle.hintLabel("Tip: Select any book to preview its cover. 'Reserve' joins the First-Come, First-Served queue when 0 copies are free."), BorderLayout.SOUTH);

        // Side preview card
        UIStyle.BookCoverView coverView = new UIStyle.BookCoverView(160, 215);
        JLabel titleLbl  = UIStyle.label("Select a book", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY);
        JLabel authorLbl = UIStyle.label(" ", UIStyle.FONT_BODY, UIStyle.TEXT_SECONDARY);
        JLabel metaLbl   = UIStyle.label(" ", UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY);
        JLabel availLbl  = UIStyle.label(" ", UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY);
        JTextArea descA  = new JTextArea(); descA.setEditable(false); descA.setLineWrap(true); descA.setWrapStyleWord(true);
        descA.setBackground(new Color(248, 250, 249)); descA.setFont(UIStyle.FONT_SMALL); descA.setBorder(new EmptyBorder(8, 8, 8, 8));
        UIStyle.StyledButton borrowBtn  = UIStyle.StyledButton.primary("Borrow Book");  borrowBtn.setEnabled(false);
        UIStyle.StyledButton reserveBtn = UIStyle.StyledButton.warning("Reserve Book"); reserveBtn.setEnabled(false);

        UIStyle.RoundedPanel pCard = new UIStyle.RoundedPanel(12);
        pCard.setLayout(new BorderLayout(0, 10)); pCard.setBorder(new EmptyBorder(16, 16, 16, 16));
        pCard.setPreferredSize(new Dimension(310, 0));
        JPanel covWrap = new JPanel(new FlowLayout(FlowLayout.CENTER)); covWrap.setOpaque(false); covWrap.add(coverView);
        pCard.add(covWrap, BorderLayout.NORTH);

        JPanel info = new JPanel(); info.setOpaque(false); info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        titleLbl.setAlignmentX(0); authorLbl.setAlignmentX(0); metaLbl.setAlignmentX(0); availLbl.setAlignmentX(0);
        info.add(titleLbl); info.add(Box.createVerticalStrut(4));
        info.add(authorLbl); info.add(Box.createVerticalStrut(4));
        info.add(metaLbl); info.add(Box.createVerticalStrut(8));
        info.add(availLbl); info.add(Box.createVerticalStrut(8));
        JScrollPane dScroll = new JScrollPane(descA); dScroll.setAlignmentX(0); info.add(dScroll);
        pCard.add(info, BorderLayout.CENTER);

        JPanel acts = new JPanel(new GridLayout(1, 2, 8, 0)); acts.setOpaque(false);
        acts.add(borrowBtn); acts.add(reserveBtn);
        pCard.add(acts, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tCard, pCard);
        split.setResizeWeight(0.68); split.setDividerSize(8); split.setBorder(null); split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);

        Runnable refresh = () -> new SwingWorker<List<Book>, Void>() {
            Exception err;
            String policyText;
            @Override protected List<Book> doInBackground() {
                try {
                    policyText = String.format(
                            "<html><b>Quick Student Guide:</b> Borrow up to <b>%d book(s)</b> for <b>%d days</b>. " +
                                    "Late returns incur <b>%.2f %s/day</b>. Unavailable books? Click <b>Reserve</b> to join the " +
                                    "<b>FIFO queue</b> (held <b>%dh</b> when returned &amp; approved by a Librarian/Admin).</html>",
                            DatabaseManager.getMaxBorrowBooks(), DatabaseManager.getLoanDays(),
                            DatabaseManager.getFinePerDay(), DatabaseManager.getCurrency(),
                            DatabaseManager.getReservationHoldHours());
                    return DatabaseManager.searchBooks(searchF.getText(), String.valueOf(fieldBox.getSelectedItem()), availOnly.isSelected());
                } catch (Exception e) { err = e; return List.of(); }
            }
            @Override protected void done() {
                if (policyText != null) policyStripLbl.setText(policyText);
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }
                try {
                    books.clear(); books.addAll(get()); tm.setRowCount(0);
                    for (Book b : books) tm.addRow(b.toTableRow());
                } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
            }
        }.execute();

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                Book row = books.get(table.convertRowIndexToModel(table.getSelectedRow()));
                new SwingWorker<Book, Void>() {
                    @Override protected Book doInBackground() throws Exception { return DatabaseManager.getBookById(row.getBookId()); }
                    @Override protected void done() {
                        try {
                            Book b = get(); if (b == null) return;
                            selected[0] = b;
                            coverView.setCoverBytes(b.getCoverImage(), b.getTitle(), b.getAuthor());
                            titleLbl.setText("<html>" + b.getTitle() + "</html>");
                            authorLbl.setText("by " + b.getAuthor());
                            metaLbl.setText(b.getCategory() + " • " + b.getPublisher() + " (" + b.getYear() + ")");
                            if (b.isAvailable()) {
                                availLbl.setText("Available: " + b.getAvailableCopies() + " / " + b.getTotalCopies());
                                availLbl.setForeground(UIStyle.SUCCESS);
                                borrowBtn.setEnabled(true); reserveBtn.setEnabled(false);
                            } else {
                                availLbl.setText("Unavailable — Reservation Queue Open");
                                availLbl.setForeground(UIStyle.DANGER);
                                borrowBtn.setEnabled(false); reserveBtn.setEnabled(true);
                            }
                            descA.setText(b.getDescription() != null && !b.getDescription().isBlank() ? b.getDescription() : "No description.");
                        } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
                    }
                }.execute();
            }
        });

        borrowBtn.addActionListener(e -> {
            if (selected[0] == null) return;
            if (!UIStyle.confirm(panel, "Confirm Borrow",
                    "Borrow '" + selected[0].getTitle() + "'?\n" +
                            "Loan limit: " + DatabaseManager.getLoanDays() + " days. " +
                            "Late fine: " + String.format("%.2f %s/day.", DatabaseManager.getFinePerDay(), DatabaseManager.getCurrency()))) return;
            try {
                UIStyle.showInfo(panel, DatabaseManager.borrowBook(student.getUserId(), selected[0].getBookId(), "Student checkout", student.getUserId()));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        reserveBtn.addActionListener(e -> {
            if (selected[0] == null) return;
            if (!UIStyle.confirm(panel, "Confirm Reservation",
                    "Reserve unavailable book '" + selected[0].getTitle() + "'?\n" +
                            "You will be placed in a First-Come, First-Served queue and notified when a copy is returned & approved.")) return;
            try {
                UIStyle.showInfo(panel, DatabaseManager.reserveBook(student.getUserId(), selected[0].getBookId()));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        searchBtn.addActionListener(e -> refresh.run());
        searchF.addActionListener(e -> refresh.run());
        availOnly.addActionListener(e -> refresh.run());
        resetBtn.addActionListener(e -> { searchF.setText(""); fieldBox.setSelectedIndex(0); availOnly.setSelected(false); refresh.run(); });

        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 2. MY LOANS & STUDENT GUIDE (3 Vertically Stacked Guide Cards!)
    // =================================================================
    public static JPanel createMyLoansPanel(User student) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        UIStyle.StyledButton refBtn = UIStyle.StyledButton.secondary("Refresh All");
        panel.add(UIStyle.pageHeader("My Loans, Reservations & Fines",
                "Select a section on the left — each button includes a clear guide to library rules and how it works", refBtn), BorderLayout.NORTH);

        // Tables matching updated BorrowRecord (10 cols), Reservation (8 cols), Fine (10 cols)
        DefaultTableModel bm = readOnlyModel(new String[]{"Record ID", "Student", "Book", "Borrow Date", "Due Date", "Return Date", "Status", "Approval", "Overdue Days", "Fine (ETB)"});
        DefaultTableModel rm = readOnlyModel(new String[]{"Res ID", "Student", "Book", "Reserved At", "Queue #", "Available", "Hold Until", "Status"});
        DefaultTableModel fm = readOnlyModel(new String[]{"Fine ID", "Record ID", "Student", "Book Title", "Days Late", "Rate", "Amount (ETB)", "Status", "Assessed", "Paid Date"});
        JTable bt = new JTable(bm); UIStyle.styleTable(bt);
        JTable rt = new JTable(rm); UIStyle.styleTable(rt);
        JTable ft = new JTable(fm); UIStyle.styleTable(ft);

        JLabel fineSum = UIStyle.label("Unpaid Balance: 0.00 ETB", UIStyle.FONT_BODY_BOLD, UIStyle.SUCCESS);
        List<BorrowRecord> borrows = new ArrayList<>();
        List<Reservation> reserves = new ArrayList<>();

        // Right-side CardLayout holding the 3 detail views
        CardLayout detailCards = new CardLayout();
        JPanel detailArea = new JPanel(detailCards);
        detailArea.setOpaque(false);

        // ---- Card 1: Borrowed Books Detail ----
        UIStyle.RoundedPanel bCard = new UIStyle.RoundedPanel(12);
        bCard.setLayout(new BorderLayout(0, 10)); bCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel bTip = UIStyle.label(" ", UIStyle.FONT_SMALL, UIStyle.PRIMARY_DARK);
        bCard.add(makeTipHeader("My Borrowed Books", bTip, UIStyle.PRIMARY), BorderLayout.NORTH);
        bCard.add(new JScrollPane(bt), BorderLayout.CENTER);
        UIStyle.StyledButton retBtn = UIStyle.StyledButton.primary("Request Return (Pending Approval)");
        JPanel bAct = new JPanel(new BorderLayout()); bAct.setOpaque(false);
        bAct.add(UIStyle.hintLabel("Physical handover required: status stays RETURN_PENDING until a Librarian/Admin approves."), BorderLayout.WEST);
        bAct.add(retBtn, BorderLayout.EAST);
        bCard.add(bAct, BorderLayout.SOUTH);
        detailArea.add(bCard, "BORROWED");

        // ---- Card 2: Reservations Detail ----
        UIStyle.RoundedPanel rCard = new UIStyle.RoundedPanel(12);
        rCard.setLayout(new BorderLayout(0, 10)); rCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel rTip = UIStyle.label(" ", UIStyle.FONT_SMALL, new Color(120, 82, 10));
        rCard.add(makeTipHeader("My Reservations (FIFO Queue)", rTip, UIStyle.WARNING), BorderLayout.NORTH);
        rCard.add(new JScrollPane(rt), BorderLayout.CENTER);
        UIStyle.StyledButton canBtn = UIStyle.StyledButton.warning("Cancel Selected Reservation");
        JPanel rAct = new JPanel(new BorderLayout()); rAct.setOpaque(false);
        rAct.add(UIStyle.hintLabel("Queue #1 gets the book first. Two simultaneous reserves are serialized safely by the database."), BorderLayout.WEST);
        rAct.add(canBtn, BorderLayout.EAST);
        rCard.add(rAct, BorderLayout.SOUTH);
        detailArea.add(rCard, "RESERVES");

        // ---- Card 3: Fines Detail ----
        UIStyle.RoundedPanel fCard = new UIStyle.RoundedPanel(12);
        fCard.setLayout(new BorderLayout(0, 10)); fCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel fTip = UIStyle.label(" ", UIStyle.FONT_SMALL, new Color(128, 36, 28));
        fCard.add(makeTipHeader("My Late-Return Fines", fTip, UIStyle.DANGER), BorderLayout.NORTH);
        fCard.add(new JScrollPane(ft), BorderLayout.CENTER);
        JPanel fFoot = new JPanel(new BorderLayout()); fFoot.setOpaque(false);
        fFoot.add(fineSum, BorderLayout.WEST);
        fFoot.add(UIStyle.hintLabel("Pay unpaid fines at the circulation desk so a Librarian/Admin marks them PAID."), BorderLayout.EAST);
        fCard.add(fFoot, BorderLayout.SOUTH);
        detailArea.add(fCard, "FINES");

        // ---- Left Column: 3 Vertically Stacked Guide Cards (NOT in same row!) ----
        JLabel bBadge = makeBadge("0 Active", UIStyle.PRIMARY);
        JLabel rBadge = makeBadge("0 Active", UIStyle.WARNING);
        JLabel fBadge = makeBadge("0.00 ETB", UIStyle.SUCCESS);
        JLabel bGuide = new JLabel("Loading guide...");
        JLabel rGuide = new JLabel("Loading guide...");
        JLabel fGuide = new JLabel("Loading guide...");

        NavGuideCard navBorrowed = new NavGuideCard("1. My Borrowed Books", bBadge, bGuide, UIStyle.PRIMARY);
        NavGuideCard navReserves = new NavGuideCard("2. My Reservations",    rBadge, rGuide, UIStyle.WARNING);
        NavGuideCard navFines    = new NavGuideCard("3. My Fines",           fBadge, fGuide, UIStyle.DANGER);

        java.util.function.Consumer<String> switchView = key -> {
            navBorrowed.setActive("BORROWED".equals(key));
            navReserves.setActive("RESERVES".equals(key));
            navFines.setActive("FINES".equals(key));
            detailCards.show(detailArea, key);
        };
        navBorrowed.setOnClick(() -> switchView.accept("BORROWED"));
        navReserves.setOnClick(() -> switchView.accept("RESERVES"));
        navFines.setOnClick(() -> switchView.accept("FINES"));

        JPanel leftStack = new JPanel();
        leftStack.setOpaque(false);
        leftStack.setLayout(new BoxLayout(leftStack, BoxLayout.Y_AXIS));
        navBorrowed.setAlignmentX(0f);
        navReserves.setAlignmentX(0f);
        navFines.setAlignmentX(0f);
        leftStack.add(navBorrowed);
        leftStack.add(Box.createVerticalStrut(12));
        leftStack.add(navReserves);
        leftStack.add(Box.createVerticalStrut(12));
        leftStack.add(navFines);
        leftStack.add(Box.createVerticalGlue());

        JScrollPane leftScroll = new JScrollPane(leftStack);
        leftScroll.setBorder(null);
        leftScroll.setOpaque(false);
        leftScroll.getViewport().setOpaque(false);
        leftScroll.setPreferredSize(new Dimension(330, 0));
        leftScroll.setMinimumSize(new Dimension(300, 0));

        JPanel body = new JPanel(new BorderLayout(14, 0));
        body.setOpaque(false);
        body.add(leftScroll, BorderLayout.WEST);
        body.add(detailArea, BorderLayout.CENTER);
        panel.add(body, BorderLayout.CENTER);

        switchView.accept("BORROWED");

        Runnable refresh = () -> new SwingWorker<Void, Void>() {
            List<BorrowRecord> bl; List<Reservation> rl; List<Fine> fl;
            int maxBooks, loanDays, holdHours; double rate; String currency;
            Exception err;
            @Override protected Void doInBackground() {
                try {
                    DatabaseManager.refreshOverdueAndFines();
                    maxBooks = DatabaseManager.getMaxBorrowBooks();
                    loanDays = DatabaseManager.getLoanDays();
                    rate = DatabaseManager.getFinePerDay();
                    currency = DatabaseManager.getCurrency();
                    holdHours = DatabaseManager.getReservationHoldHours();
                    bl = DatabaseManager.getBorrowRecordsByUser(student.getUserId());
                    rl = DatabaseManager.getReservationsByUser(student.getUserId());
                    fl = DatabaseManager.getFinesByUser(student.getUserId());
                } catch (Exception e) { err = e; }
                return null;
            }
            @Override protected void done() {
                if (err != null) { UIStyle.showError(panel, err.getMessage()); return; }

                // Update dynamic student guides under every button!
                String rateStr = String.format("%.2f %s", rate, currency);
                bGuide.setText(String.format(
                        "<html>• Keep up to <b>%d book(s)</b> for a maximum of <b>%d day(s)</b>.<br>" +
                                "• <b>If late:</b> Auto-flagged <b>OVERDUE</b> and fined <b>%s/day</b>.<br>" +
                                "• <b>Return approval:</b> Hand the book to a Librarian/Admin to approve.</html>",
                        maxBooks, loanDays, rateStr));
                rGuide.setText(String.format(
                        "<html>• <b>Why reserve?</b> When all copies are borrowed (0 free), reserving secures your turn.<br>" +
                                "• <b>How it works:</b> Strict <b>First-Come, First-Served</b> queue (#1, #2...).<br>" +
                                "• Once approved back, #1 becomes <b>READY</b> for <b>%d hours</b>.</html>",
                        holdHours));
                fGuide.setText(String.format(
                        "<html>• Charged at <b>%s/day</b> after the due date.<br>" +
                                "• Clicking 'Request Return' does <b>NOT</b> stop fines until staff approves receipt.<br>" +
                                "• Pay at the library desk to mark fines <b>PAID</b>.</html>",
                        rateStr));

                bTip.setText(String.format(
                        "<html>Maximum stay: <b>%d days</b> • Max active/pending loans: <b>%d</b> • Overdue penalty: <b>%s/day</b>. " +
                                "Bring physical book to desk after clicking Request Return!</html>", loanDays, maxBooks, rateStr));
                rTip.setText(String.format(
                        "<html>When a book has 0 available copies, reserve to join the queue. " +
                                "If two students reserve at the same time, the database locks the book row so one gets <b>#1</b> and the other gets <b>#2</b>. " +
                                "Unclaimed <b>READY</b> holds expire after <b>%d hours</b>.</html>", holdHours));
                fTip.setText(String.format(
                        "<html>Current daily fine rate: <b>%s/day</b>. Fines pause only once a Librarian or Admin approves the physical return.</html>", rateStr));

                borrows.clear(); borrows.addAll(bl); bm.setRowCount(0);
                int activeLoanCount = 0, pendingAppCount = 0;
                for (BorrowRecord b : borrows) {
                    bm.addRow(b.toTableRow());
                    if (b.getStatus() != BorrowRecord.Status.RETURNED) activeLoanCount++;
                    if (b.getStatus() == BorrowRecord.Status.RETURN_PENDING) pendingAppCount++;
                }
                bBadge.setText(pendingAppCount > 0
                        ? activeLoanCount + " Active • " + pendingAppCount + " Pending"
                        : activeLoanCount + " Active");

                reserves.clear(); reserves.addAll(rl); rm.setRowCount(0);
                int openResCount = 0, readyCount = 0;
                for (Reservation r : reserves) {
                    rm.addRow(r.toTableRow());
                    if (r.getStatus() == Reservation.Status.PENDING || r.getStatus() == Reservation.Status.READY) openResCount++;
                    if (r.getStatus() == Reservation.Status.READY) readyCount++;
                }
                rBadge.setText(readyCount > 0 ? readyCount + " READY!" : openResCount + " In Queue");

                fm.setRowCount(0); double unpaid = 0;
                for (Fine f : fl) { fm.addRow(f.toTableRow()); if (f.getStatus() == Fine.Status.UNPAID) unpaid += f.getAmount(); }
                String unpaidText = String.format("%.2f %s", unpaid, currency);
                fBadge.setText(unpaid > 0 ? unpaidText + " Due" : "Cleared");
                fBadge.setForeground(unpaid > 0 ? UIStyle.DANGER : UIStyle.SUCCESS);
                fineSum.setText("Total Unpaid Balance: " + unpaidText);
                fineSum.setForeground(unpaid > 0 ? UIStyle.DANGER : UIStyle.SUCCESS);
            }
        }.execute();

        retBtn.addActionListener(e -> {
            if (bt.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a borrowed book first."); return; }
            BorrowRecord rec = borrows.get(bt.convertRowIndexToModel(bt.getSelectedRow()));
            if (rec.getStatus() == BorrowRecord.Status.RETURNED) {
                UIStyle.showWarning(panel, "This book return was already approved.");
                return;
            }
            if (rec.getStatus() == BorrowRecord.Status.RETURN_PENDING) {
                UIStyle.showWarning(panel, "Return request is already pending Librarian/Admin approval.\nPlease bring the physical book to the library desk.");
                return;
            }
            if (!UIStyle.confirm(panel, "Submit Return Request",
                    "Submit a return request for '" + rec.getBookTitle() + "'?\n\n" +
                            "Note: Status will become RETURN_PENDING until a Librarian or Admin inspects and approves the physical copy.")) return;
            try {
                UIStyle.showInfo(panel, DatabaseManager.requestReturn(rec.getRecordId(), student.getUserId()));
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        canBtn.addActionListener(e -> {
            if (rt.getSelectedRow() < 0) { UIStyle.showWarning(panel, "Select a reservation to cancel."); return; }
            Reservation res = reserves.get(rt.convertRowIndexToModel(rt.getSelectedRow()));
            if (res.getStatus() != Reservation.Status.PENDING && res.getStatus() != Reservation.Status.READY) {
                UIStyle.showWarning(panel, "Only PENDING or READY reservations can be cancelled.");
                return;
            }
            if (!UIStyle.confirm(panel, "Cancel Reservation", "Cancel reservation for '" + res.getBookTitle() + "'?")) return;
            try {
                DatabaseManager.updateReservationStatus(res.getReservationId(), Reservation.Status.CANCELLED);
                refresh.run();
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        refBtn.addActionListener(e -> refresh.run());
        panel.putClientProperty("refresh", refresh);
        return panel;
    }

    // =================================================================
    // 3. SHARED PROFILE PANEL (Admin, Librarian, and Student)
    // =================================================================
    public static JPanel createProfilePanel(User user) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setOpaque(false);
        panel.add(UIStyle.pageHeader("My Profile & Role Permissions",
                "Update your personal details, Building & Dorm recovery info, password, or review your role scope", null), BorderLayout.NORTH);

        JTextField nameF  = UIStyle.textField(20);
        JTextField emailF = UIStyle.textField(20);
        JTextField phoneF = UIStyle.textField(20);
        JTextField addrF  = UIStyle.textField(20);
        JTextField buildF = UIStyle.textField(20);
        JTextField dormF  = UIStyle.textField(20);
        JLabel hintLbl = UIStyle.hintLabel("Phone: 09XXXXXXXX | Building: include letters | Dorm: digits only");

        SecurityUtil.attachNoDigitsFilter(nameF, hintLbl, "Full Name");
        SecurityUtil.attachPhoneFilter(phoneF, hintLbl);
        SecurityUtil.attachBuildingNameFilter(buildF, hintLbl);
        SecurityUtil.attachDormNumberFilter(dormF, hintLbl);

        UIStyle.RoundedPanel infoCard = new UIStyle.RoundedPanel(12);
        infoCard.setLayout(new BorderLayout(0, 10)); infoCard.setBorder(new EmptyBorder(18, 20, 18, 20));
        infoCard.add(UIStyle.label("Account Information", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY), BorderLayout.NORTH);

        JPanel f1 = new JPanel(new GridBagLayout()); f1.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints(); gc.insets = new Insets(6, 4, 6, 4); gc.fill = GridBagConstraints.HORIZONTAL;
        int r = 0;
        r = addRow(f1, gc, r, "University ID", UIStyle.label(user.getUniversityId(), UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY));
        r = addRow(f1, gc, r, "Role", UIStyle.label(user.getEntityType(), UIStyle.FONT_BODY_BOLD, UIStyle.INFO));
        r = addRow(f1, gc, r, "Full Name *", nameF);
        r = addRow(f1, gc, r, "HU Email *", emailF);
        r = addRow(f1, gc, r, "Phone (09XXXXXXXX) *", phoneF);
        r = addRow(f1, gc, r, "Address *", addrF);
        r = addRow(f1, gc, r, "Building Name *", buildF);
        r = addRow(f1, gc, r, "Dorm Number (digits) *", dormF);
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2; f1.add(hintLbl, gc);
        infoCard.add(f1, BorderLayout.CENTER);
        UIStyle.StyledButton saveBtn = UIStyle.StyledButton.primary("Save Profile");
        JPanel pBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT)); pBtn.setOpaque(false); pBtn.add(saveBtn);
        infoCard.add(pBtn, BorderLayout.SOUTH);

        JPasswordField curP = UIStyle.passwordField(18);
        JPasswordField newP = UIStyle.passwordField(18);
        JPasswordField cnfP = UIStyle.passwordField(18);
        UIStyle.RoundedPanel passCard = new UIStyle.RoundedPanel(12);
        passCard.setLayout(new BorderLayout(0, 10)); passCard.setBorder(new EmptyBorder(18, 20, 18, 20));
        passCard.add(UIStyle.label("Change Password", UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY), BorderLayout.NORTH);
        JPanel f2 = new JPanel(new GridBagLayout()); f2.setOpaque(false);
        GridBagConstraints gc2 = new GridBagConstraints(); gc2.insets = new Insets(6, 4, 6, 4); gc2.fill = GridBagConstraints.HORIZONTAL;
        int r2 = 0;
        r2 = addRow(f2, gc2, r2, "Current Password *", curP);
        r2 = addRow(f2, gc2, r2, "New Password *", newP);
        addRow(f2, gc2, r2, "Confirm Password *", cnfP);
        passCard.add(f2, BorderLayout.CENTER);
        UIStyle.StyledButton chgBtn = UIStyle.StyledButton.info("Update Password");
        JPanel cBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT)); cBtn.setOpaque(false); cBtn.add(chgBtn);
        passCard.add(cBtn, BorderLayout.SOUTH);

        // Role Responsibilities Card (clearly shows Admin vs Librarian vs Student differences!)
        UIStyle.RoundedPanel roleCard = new UIStyle.RoundedPanel(12, UIStyle.PRIMARY_LIGHT, UIStyle.BORDER);
        roleCard.setLayout(new BorderLayout(0, 8));
        roleCard.setBorder(new EmptyBorder(14, 18, 14, 18));
        roleCard.add(UIStyle.label("My Role Scope: " + user.getEntityType().toUpperCase(),
                UIStyle.FONT_SUBTITLE, UIStyle.PRIMARY_DARK), BorderLayout.NORTH);
        StringBuilder sb = new StringBuilder("<html>");
        for (String line : user.getRoleResponsibilities()) {
            sb.append("• ").append(line).append("<br>");
        }
        sb.append("</html>");
        roleCard.add(UIStyle.label(sb.toString(), UIStyle.FONT_SMALL, UIStyle.TEXT_PRIMARY), BorderLayout.CENTER);

        JPanel rightCol = new JPanel(new BorderLayout(0, 14));
        rightCol.setOpaque(false);
        rightCol.add(passCard, BorderLayout.NORTH);
        rightCol.add(roleCard, BorderLayout.CENTER);

        JPanel grid = new JPanel(new GridLayout(1, 2, 16, 0)); grid.setOpaque(false);
        grid.add(infoCard); grid.add(rightCol);
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setOpaque(false); wrap.add(grid, BorderLayout.NORTH);
        panel.add(wrap, BorderLayout.CENTER);

        Runnable refresh = () -> {
            nameF.setText(user.getFullName()); emailF.setText(user.getEmail()); phoneF.setText(user.getPhone());
            addrF.setText(user.getAddress()); buildF.setText(user.getBuildingName()); dormF.setText(user.getDormNumber());
        };

        saveBtn.addActionListener(e -> {
            try {
                DatabaseManager.updateUserProfile(user, nameF.getText(), emailF.getText(), phoneF.getText(),
                        addrF.getText(), buildF.getText(), dormF.getText(), user.isActive());
                UIStyle.showInfo(panel, "Profile & hashed recovery info saved to MySQL successfully!");
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        chgBtn.addActionListener(e -> {
            try {
                String cur = new String(curP.getPassword());
                String np  = new String(newP.getPassword());
                String cp  = new String(cnfP.getPassword());
                if (!SecurityUtil.verifyPassword(cur, user.getPasswordHash())) {
                    throw new InvalidInputException("Current password is incorrect.");
                }
                SecurityUtil.validatePassword(np);
                if (np.equals(cur)) {
                    throw new InvalidInputException("New password must be different from your current password.");
                }
                if (!np.equals(cp)) throw new InvalidInputException("New passwords do not match.");
                DatabaseManager.updatePassword(user.getUserId(), np);
                user.setPasswordHash(SecurityUtil.hashPassword(np));
                curP.setText(""); newP.setText(""); cnfP.setText("");
                UIStyle.showInfo(panel, "Password updated successfully!");
            } catch (Exception ex) { UIStyle.showError(panel, ex.getMessage()); }
        });

        panel.putClientProperty("refresh", refresh);
        refresh.run();
        return panel;
    }

    // =================================================================
    // CUSTOM STACKED GUIDE CARD COMPONENT (for Student Portal)
    // =================================================================
    private static class NavGuideCard extends JPanel {
        private final Color accent;
        private boolean active;
        private boolean hovered;
        private Runnable onClick;

        NavGuideCard(String title, JLabel badge, JLabel guideText, Color accent) {
            this.accent = accent;
            setOpaque(false);
            setLayout(new BorderLayout(0, 8));
            setBorder(new EmptyBorder(14, 16, 14, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 165));

            JPanel head = new JPanel(new BorderLayout(8, 0));
            head.setOpaque(false);
            JLabel titleLbl = UIStyle.label(title, UIStyle.FONT_SUBTITLE, UIStyle.TEXT_PRIMARY);
            head.add(titleLbl, BorderLayout.WEST);
            head.add(badge, BorderLayout.EAST);

            guideText.setFont(UIStyle.FONT_SMALL);
            guideText.setForeground(UIStyle.TEXT_SECONDARY);

            JLabel hint = UIStyle.label("Click to open →", new Font(UIStyle.FONT_NAME, Font.BOLD, 11), accent);

            add(head, BorderLayout.NORTH);
            add(guideText, BorderLayout.CENTER);
            add(hint, BorderLayout.SOUTH);

            MouseAdapter clicker = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { if (onClick != null) onClick.run(); }
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hovered = false; repaint(); }
            };
            addMouseListener(clicker);
            head.addMouseListener(clicker);
            titleLbl.addMouseListener(clicker);
            badge.addMouseListener(clicker);
            guideText.addMouseListener(clicker);
            hint.addMouseListener(clicker);
        }

        void setOnClick(Runnable r) { this.onClick = r; }
        void setActive(boolean a)   { this.active = a; repaint(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = active ? new Color(235, 246, 241) : (hovered ? new Color(248, 250, 249) : Color.WHITE);
            Color border = active ? accent : UIStyle.BORDER;
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(active ? 2f : 1f));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            // Left accent bar
            g2.setColor(accent);
            g2.fillRoundRect(0, 0, 6, getHeight() - 1, 6, 6);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static JPanel makeTipHeader(String title, JLabel tip, Color accent) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIStyle.BORDER),
                new EmptyBorder(0, 0, 8, 0)));
        p.add(UIStyle.label(title, UIStyle.FONT_SUBTITLE, accent), BorderLayout.NORTH);
        p.add(tip, BorderLayout.CENTER);
        return p;
    }

    private static JLabel makeBadge(String text, Color color) {
        JLabel l = UIStyle.label(text, new Font(UIStyle.FONT_NAME, Font.BOLD, 11), color);
        l.setOpaque(true);
        l.setBackground(new Color(color.getRed(), color.getGreen(), color.getBlue(), 26));
        l.setBorder(new EmptyBorder(3, 8, 3, 8));
        return l;
    }

    private static DefaultTableModel readOnlyModel(String[] cols) {
        return new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
    }

    private static int addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent c) {
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0.36;
        p.add(UIStyle.label(label, UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 1; gc.weightx = 0.64;
        p.add(c, gc);
        return row + 1;
    }
}
