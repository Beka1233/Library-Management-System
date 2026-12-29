
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Objects;

/*
 * =====================================================================
 * FILE: LoginWindow.java
 * PURPOSE:
 *   Entry authentication window welcoming ALL Haramaya University students,
 *   librarians, and administrators. Includes:
 *     1. Sign In using University ID (e.g. 1201/17) OR @haramaya.edu.et email
 *     2. Student Sign Up dialog with live validation (HU ID length 7 + '/',
 *        Haramaya email only, no digits in names, Building Name & Dorm Number)
 *     3. Forgot Password recovery dialog verified by Building Name & Dorm Number
 *
 * CONCEPTS DEMONSTRATED:
 *   - SWING & AWT GUI (JFrame, JDialog, GridBagLayout, GradientPaint)
 *   - EVENT HANDLING (ActionListener & KeyListener live validation)
 *   - EXCEPTION HANDLING (catches InvalidInputException & SQLException)
 *   - MULTITHREADING (SwingWorker keeps GUI responsive during DB calls)
 * =====================================================================
 */
public class LoginWindow extends JFrame {

    private final JTextField idOrEmailField = UIStyle.textField(20);
    private final JPasswordField passwordField = UIStyle.passwordField(20);
    private final UIStyle.StyledButton loginBtn = UIStyle.StyledButton.primary("Sign In");
    private final JLabel dbStatusLbl = UIStyle.label(" ", UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY);

    public LoginWindow() {
        super("Haramaya University Library Management System — Sign In");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(940, 590);
        setMinimumSize(new Dimension(840, 540));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UIStyle.BG_CANVAS);

        // ---- Left Branding Panel (For ALL Haramaya University Students) ----
        JPanel brand = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2 = (Graphics2D) g.create();

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setPaint(new GradientPaint(
                        0, 0, UIStyle.SIDEBAR_BG,
                        getWidth(), getHeight(), UIStyle.PRIMARY
                ));

                g2.fillRect(0, 0, getWidth(), getHeight());

                g2.setColor(new Color(255, 255, 255, 18));

                g2.fillOval(-60, getHeight() - 210, 320, 320);
                g2.fillOval(getWidth() - 150, -70, 250, 250);

                g2.dispose();
            }
        };

        brand.setPreferredSize(new Dimension(400, 0));
        brand.setLayout(new GridBagLayout());
        brand.setBorder(new EmptyBorder(36, 36, 36, 36));

        JPanel bContent = new JPanel();
        bContent.setOpaque(false);
        bContent.setLayout(new BoxLayout(bContent, BoxLayout.Y_AXIS));

        JLabel uni = UIStyle.label("HARAMAYA UNIVERSITY", new Font(UIStyle.FONT_NAME, Font.BOLD, 12), new Color(180, 224, 206));
        JLabel title = UIStyle.label("<html>Library<br>Management<br>System</html>", new Font(UIStyle.FONT_NAME, Font.BOLD, 34), Color.WHITE);
        title.setBorder(new EmptyBorder(10, 0, 14, 0));
        JLabel desc = UIStyle.label(
                "<html>Serving <b>all Haramaya University students</b> across every college, faculty, and department.<br><br>" +
                        "Browse textbooks, borrow &amp; return books, reserve unavailable titles, track overdue fines, and manage your library account.</html>",
                UIStyle.FONT_BODY, new Color(214, 234, 226));

   /*  UIStyle.RoundedPanel demoCard = new UIStyle.RoundedPanel(10, new Color(255, 255, 255, 22), new Color(255, 255, 255, 50));
        demoCard.setLayout(new BoxLayout(demoCard, BoxLayout.Y_AXIS));
        demoCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        demoCard.add(UIStyle.label("Demo Accounts (ID or HU Email):", new Font(UIStyle.FONT_NAME, Font.BOLD, 12), Color.WHITE));
        demoCard.add(Box.createVerticalStrut(4));
        demoCard.add(UIStyle.label("Admin:      0001/15  |  admin123", UIStyle.FONT_SMALL, new Color(220, 240, 232)));
        demoCard.add(UIStyle.label("Librarian:  0002/15  |  lib123", UIStyle.FONT_SMALL, new Color(220, 240, 232)));
        demoCard.add(UIStyle.label("Student:    1201/17  |  student123", UIStyle.FONT_SMALL, new Color(220, 240, 232)));
        demoCard.add(UIStyle.label("Student:    1202/17  |  student123", UIStyle.FONT_SMALL, new Color(220, 240, 232)));
        demoCard.setAlignmentX(Component.LEFT_ALIGNMENT);*/

        /*bContent.add(demoCard);*/


        bContent.add(uni);
        bContent.add(title);
        bContent.add(desc);
        bContent.add(Box.createVerticalStrut(24));
        brand.add(bContent);

        // ---- Right Login Form ----
        JPanel rightOuter = new JPanel(new GridBagLayout());
        rightOuter.setBackground(UIStyle.BG_CANVAS);

        UIStyle.RoundedPanel card = new UIStyle.RoundedPanel(16, Color.WHITE, UIStyle.BORDER);
        card.setPreferredSize(new Dimension(400, 440));
        card.setLayout(new GridBagLayout());
        card.setBorder(new EmptyBorder(28, 30, 28, 30));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1.0;

        gc.gridy = 0;
        card.add(UIStyle.label("Welcome Back", UIStyle.FONT_TITLE, UIStyle.TEXT_PRIMARY), gc);

        gc.gridy = 1; gc.insets = new Insets(4, 0, 18, 0);
        card.add(UIStyle.label("Sign in with your HU ID (1201/17) or @haramaya.edu.et email",
                UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY), gc);

        gc.gridy = 2; gc.insets = new Insets(0, 0, 5, 0);
        card.add(UIStyle.label("University ID or HU Email", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);

        gc.gridy = 3; gc.insets = new Insets(0, 0, 14, 0);
        idOrEmailField.setToolTipText("Example: 1201/17 or beka@haramaya.edu.et");
        card.add(idOrEmailField, gc);

        gc.gridy = 4; gc.insets = new Insets(0, 0, 5, 0);
        card.add(UIStyle.label("Password", UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);

        gc.gridy = 5; gc.insets = new Insets(0, 0, 8, 0);
        card.add(passwordField, gc);

        JPanel helper = new JPanel(new BorderLayout());
        helper.setOpaque(false);
        JCheckBox showPass = new JCheckBox("Show password");
        showPass.setOpaque(false);
        showPass.setFont(UIStyle.FONT_SMALL);
        char echo = passwordField.getEchoChar();
        // EVENT HANDLING: ActionListener toggles password visibility
        showPass.addActionListener(e -> passwordField.setEchoChar(showPass.isSelected() ? (char) 0 : echo));

        JButton forgotBtn = new JButton("Forgot Password?");
        forgotBtn.setBorderPainted(false);
        forgotBtn.setContentAreaFilled(false);
        forgotBtn.setForeground(UIStyle.PRIMARY);
        forgotBtn.setFont(UIStyle.FONT_SMALL);
        forgotBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // EVENT HANDLING: ActionListener opens Building+Dorm recovery dialog
        forgotBtn.addActionListener(e -> showForgotPasswordDialog());

        helper.add(showPass, BorderLayout.WEST);
        helper.add(forgotBtn, BorderLayout.EAST);
        gc.gridy = 6; gc.insets = new Insets(0, 0, 18, 0);
        card.add(helper, gc);

        gc.gridy = 7; gc.insets = new Insets(0, 0, 10, 0);
        loginBtn.setPreferredSize(new Dimension(0, 42));
        card.add(loginBtn, gc);

        UIStyle.StyledButton signUpBtn = UIStyle.StyledButton.secondary("Student Registration (Sign Up)");
        signUpBtn.setPreferredSize(new Dimension(0, 38));
        // EVENT HANDLING: ActionListener opens student self-registration dialog
        signUpBtn.addActionListener(e -> showRegisterDialog());
        gc.gridy = 8; gc.insets = new Insets(0, 0, 12, 0);
        card.add(signUpBtn, gc);

        dbStatusLbl.setHorizontalAlignment(SwingConstants.CENTER);
        gc.gridy = 9; gc.insets = new Insets(2, 0, 0, 0);
        card.add(dbStatusLbl, gc);

        rightOuter.add(card);
        root.add(brand, BorderLayout.WEST);
        root.add(rightOuter, BorderLayout.CENTER);
        setContentPane(root);

        // EVENT HANDLING: ActionListener handles Sign In click & Enter key
        loginBtn.addActionListener(e -> doLogin());
        getRootPane().setDefaultButton(loginBtn);

        checkDatabaseConnection();
    }

    private void checkDatabaseConnection() {
        dbStatusLbl.setText("Checking MySQL connection...");
        // MULTITHREADING: Check DB off the Swing EDT
        new SwingWorker<Boolean, Void>() {
            private final StringBuilder err = new StringBuilder();
            @Override protected Boolean doInBackground() { return DatabaseManager.testConnection(err); }
            @Override protected void done() {
                try {
                    if (get()) {
                        dbStatusLbl.setText("● Connected to MySQL (" + DatabaseManager.getDbName() + ")");
                        dbStatusLbl.setForeground(UIStyle.SUCCESS);
                    } else {
                        dbStatusLbl.setText("● MySQL offline — start XAMPP MySQL");
                        dbStatusLbl.setForeground(UIStyle.DANGER);
                        dbStatusLbl.setToolTipText(err.toString());
                    }
                } catch (Exception ex) {
                    dbStatusLbl.setText("● DB Error: " + ex.getMessage());
                    dbStatusLbl.setForeground(UIStyle.DANGER);
                }
            }
        }.execute();
    }

    private void doLogin() {
        String id = idOrEmailField.getText().trim();
        String pass = new String(passwordField.getPassword());
        loginBtn.setEnabled(false);
        loginBtn.setText("Signing in...");

        new SwingWorker<User, Void>() {
            private Exception error;
            @Override protected User doInBackground() {
                try { return DatabaseManager.login(id, pass); }
                catch (Exception e) { error = e; return null; }
            }
            @Override protected void done() {
                loginBtn.setEnabled(true);
                loginBtn.setText("Sign In");
                // EXCEPTION HANDLING: Display clear validation or DB error to user
                if (error != null) {
                    UIStyle.showError(LoginWindow.this, error.getMessage());
                    return;
                }
                try {
                    User u = get();
                    if (u != null) {
                        new MainWindow(u).setVisible(true);
                        dispose();
                    }
                } catch (Exception ex) {
                    UIStyle.showError(LoginWindow.this, ex.getMessage());
                }
            }
        }.execute();
    }

    // -----------------------------------------------------------------
    // STUDENT SIGN UP DIALOG (University ID + HU Email + Building/Dorm)
    // -----------------------------------------------------------------
    private void showRegisterDialog() {
        JDialog dlg = new JDialog(this, "Student Self-Registration — Haramaya University", true);
        dlg.setSize(540, 660);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(UIStyle.BG_CANVAS);
        root.setBorder(new EmptyBorder(18, 22, 18, 22));
        root.add(UIStyle.pageHeader("Create Student Account",
                "Register with your HU ID (e.g. 1201/17), @haramaya.edu.et email & 09 phone", null), BorderLayout.NORTH);

        JTextField huIdField    = UIStyle.textField(18);
        JTextField nameField    = UIStyle.textField(18);
        JTextField emailField   = UIStyle.textField(18);
        JTextField phoneField   = UIStyle.textField(18);
        JTextField addrField    = UIStyle.textField(18);
        JTextField buildField   = UIStyle.textField(18);
        JTextField dormField    = UIStyle.textField(18);
        JPasswordField passF    = UIStyle.passwordField(18);
        JPasswordField confirmF = UIStyle.passwordField(18);
        JLabel hintLbl = UIStyle.hintLabel("Phone: 09XXXXXXXX | Building: include letters | Dorm: digits only");

        // EVENT HANDLING: Live KeyListener + DocumentListener + ActionListener + FocusListener
        SecurityUtil.attachUniversityIdFilter(huIdField, hintLbl);
        SecurityUtil.attachNoDigitsFilter(nameField, hintLbl, "Full Name");
        SecurityUtil.attachPhoneFilter(phoneField, hintLbl);
        SecurityUtil.attachBuildingNameFilter(buildField, hintLbl);
        SecurityUtil.attachDormNumberFilter(dormField, hintLbl);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIStyle.BORDER), new EmptyBorder(14, 16, 14, 16)));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 5, 5, 5);
        gc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        r = addRow(form, gc, r, "University ID (1201/17) *", huIdField);
        r = addRow(form, gc, r, "Full Name (no digits) *", nameField);
        r = addRow(form, gc, r, "HU Email (@haramaya.edu.et) *", emailField);
        r = addRow(form, gc, r, "Phone (09XXXXXXXX) *", phoneField);
        r = addRow(form, gc, r, "Campus / Address *", addrField);
        r = addRow(form, gc, r, "Password (min 6 chars) *", passF);
        r = addRow(form, gc, r, "Confirm Password *", confirmF);

        gc.gridx = 0; gc.gridy = r++; gc.gridwidth = 2;
        form.add(UIStyle.label("Security Recovery Info (hashed for Forgot Password)",
                UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY), gc);
        gc.gridwidth = 1;
        r = addRow(form, gc, r, "Building Name (e.g. Block 14) *", buildField);
        r = addRow(form, gc, r, "Dorm Number (digits, e.g. 205) *", dormField);
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2;
        form.add(hintLbl, gc);

        root.add(new JScrollPane(form), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        UIStyle.StyledButton cancel = UIStyle.StyledButton.secondary("Cancel");
        UIStyle.StyledButton submit = UIStyle.StyledButton.primary("Register Account");
        cancel.addActionListener(e -> dlg.dispose());
        submit.addActionListener(e -> {
            String huId = huIdField.getText().trim();
            String name = nameField.getText().trim();
            String email = emailField.getText().trim();
            String phone = phoneField.getText().trim();
            String addr = addrField.getText().trim();
            String build = buildField.getText().trim();
            String dorm = dormField.getText().trim();
            String pw = new String(passF.getPassword());
            String cpw = new String(confirmF.getPassword());

            submit.setEnabled(false);
            new SwingWorker<User, Void>() {
                private Exception error;
                @Override protected User doInBackground() {
                    try {
                        return DatabaseManager.registerUser(huId, pw, cpw, name, email, phone, addr,
                                build, dorm, User.Role.MEMBER);
                    } catch (Exception ex) { error = ex; return null; }
                }
                @Override protected void done() {
                    submit.setEnabled(true);
                    if (error != null) {
                        UIStyle.showError(dlg, error.getMessage());
                        return;
                    }
                    try {
                        User created = get();
                        UIStyle.showInfo(dlg, "Registration successful!\nUniversity ID: " + created.getUniversityId()
                                + "\nEmail: " + created.getEmail() + "\nYou can now sign in.");
                        idOrEmailField.setText(created.getUniversityId());
                        passwordField.setText("");
                        dlg.dispose();
                    } catch (Exception ex) {
                        UIStyle.showError(dlg, ex.getMessage());
                    }
                }
            }.execute();
        });
        btns.add(cancel);
        btns.add(submit);
        root.add(btns, BorderLayout.SOUTH);

        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    // -----------------------------------------------------------------
    // FORGOT PASSWORD DIALOG (Verified by Building Name & Dorm Number)
    // -----------------------------------------------------------------
    private void showForgotPasswordDialog() {
        JDialog dlg = new JDialog(this, "Forgot Password — Reset Account Password", true);
        dlg.setSize(520, 520);
        dlg.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(UIStyle.BG_CANVAS);
        root.setBorder(new EmptyBorder(18, 22, 18, 22));
        root.add(UIStyle.pageHeader("Password Recovery",
                "Verify your Building Name & Dorm Number, then set a NEW password", null), BorderLayout.NORTH);

        JTextField lookupField = UIStyle.textField(18);
        JTextField buildField  = UIStyle.textField(18);
        JTextField dormField   = UIStyle.textField(18);
        JPasswordField newP    = UIStyle.passwordField(18);
        JPasswordField confP   = UIStyle.passwordField(18);
        JLabel foundLbl = UIStyle.label(" ", UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY);
        JLabel hintLbl  = UIStyle.hintLabel("New password must be different from your old password (min 6 chars).");
        final User[] matched = new User[1];

        // Live validation listeners on Building Name & Dorm Number
        SecurityUtil.attachBuildingNameFilter(buildField, hintLbl);
        SecurityUtil.attachDormNumberFilter(dormField, hintLbl);

        JPanel step1 = new JPanel(new BorderLayout(8, 6));
        step1.setBackground(Color.WHITE);
        step1.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIStyle.BORDER), new EmptyBorder(12, 14, 12, 14)));
        step1.add(UIStyle.label("Step 1: Enter University ID (1201/17) or HU Email",
                UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        UIStyle.StyledButton findBtn = UIStyle.StyledButton.info("Find Account");
        row.add(lookupField, BorderLayout.CENTER);
        row.add(findBtn, BorderLayout.EAST);
        step1.add(row, BorderLayout.CENTER);

        JPanel step2 = new JPanel(new GridBagLayout());
        step2.setBackground(Color.WHITE);
        step2.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIStyle.BORDER), new EmptyBorder(12, 14, 12, 14)));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 4, 5, 4); gc.fill = GridBagConstraints.HORIZONTAL;
        gc.gridwidth = 2; gc.gridx = 0; gc.gridy = 0;
        step2.add(foundLbl, gc);
        gc.gridwidth = 1;
        int r = 1;
        r = addRow(step2, gc, r, "Building Name *", buildField);
        r = addRow(step2, gc, r, "Dorm Number (digits) *", dormField);
        r = addRow(step2, gc, r, "New Password *", newP);
        r = addRow(step2, gc, r, "Confirm New Password *", confP);

        JCheckBox showNewPass = new JCheckBox("Show new password");
        showNewPass.setOpaque(false);
        showNewPass.setFont(UIStyle.FONT_SMALL);
        char echoChar = newP.getEchoChar();
        showNewPass.addActionListener(ev -> {
            char c = showNewPass.isSelected() ? (char) 0 : echoChar;
            newP.setEchoChar(c);
            confP.setEchoChar(c);
        });
        gc.gridx = 1; gc.gridy = r++;
        step2.add(showNewPass, gc);

        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2;
        step2.add(hintLbl, gc);
        step2.setVisible(false);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(step1, BorderLayout.NORTH);
        center.add(step2, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        UIStyle.StyledButton resetBtn = UIStyle.StyledButton.primary("Reset Password");
        resetBtn.setEnabled(false);
        UIStyle.StyledButton cancelBtn = UIStyle.StyledButton.secondary("Cancel");
        cancelBtn.addActionListener(e -> dlg.dispose());

        Runnable doFind = () -> {
            findBtn.setEnabled(false);
            findBtn.setText("Searching...");
            String query = lookupField.getText();
            new SwingWorker<User, Void>() {
                Exception err;
                @Override protected User doInBackground() {
                    try { return DatabaseManager.findUserByIdOrEmail(query); }
                    catch (Exception ex) { err = ex; return null; }
                }
                @Override protected void done() {
                    findBtn.setEnabled(true);
                    findBtn.setText("Find Account");
                    if (err != null) {
                        step2.setVisible(false);
                        resetBtn.setEnabled(false);
                        matched[0] = null;
                        UIStyle.showError(dlg, err.getMessage());
                        return;
                    }
                    try {
                        matched[0] = get();
                        foundLbl.setText("Account found: " + matched[0].getFullName()
                                + " (" + matched[0].getUniversityId() + " • " + matched[0].getEntityType() + ")");
                        step2.setVisible(true);
                        resetBtn.setEnabled(true);
                        dlg.revalidate();
                        dlg.repaint();
                        buildField.requestFocusInWindow();
                    } catch (Exception ex) {
                        UIStyle.showError(dlg, ex.getMessage());
                    }
                }
            }.execute();
        };

        findBtn.addActionListener(e -> doFind.run());
        lookupField.addActionListener(e -> doFind.run());

        resetBtn.addActionListener(e -> {
            if (matched[0] == null) return;
            String building = buildField.getText();
            String dorm = dormField.getText();
            String np = new String(newP.getPassword());
            String cp = new String(confP.getPassword());
            resetBtn.setEnabled(false);
            resetBtn.setText("Updating...");

            new SwingWorker<Void, Void>() {
                Exception err;
                @Override protected Void doInBackground() {
                    try {
                        DatabaseManager.resetPasswordByBuildingDorm(matched[0].getUserId(), building, dorm, np, cp);
                    } catch (Exception ex) { err = ex; }
                    return null;
                }
                @Override protected void done() {
                    resetBtn.setEnabled(true);
                    resetBtn.setText("Reset Password");
                    if (err != null) {
                        UIStyle.showError(dlg, err.getMessage());
                        return;
                    }
                    UIStyle.showInfo(dlg,
                            "Password changed successfully in MySQL!\n\n" +
                                    "Account: " + matched[0].getUniversityId() + "\n" +
                                    "Your old password is no longer valid.\nPlease sign in with your NEW password.");
                    idOrEmailField.setText(matched[0].getUniversityId());
                    passwordField.setText("");
                    passwordField.requestFocusInWindow();
                    dlg.dispose();
                }
            }.execute();
        });

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(cancelBtn);
        btns.add(resetBtn);
        root.add(btns, BorderLayout.SOUTH);

        dlg.setContentPane(root);
        dlg.setVisible(true);
    }

    private int addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent c) {
        gc.gridx = 0; gc.gridy = row; gc.weightx = 0.42;
        p.add(UIStyle.label(label, UIStyle.FONT_BODY_BOLD, UIStyle.TEXT_PRIMARY), gc);
        gc.gridx = 1; gc.weightx = 0.58;
        p.add(c, gc);
        return row + 1;
    }
}
