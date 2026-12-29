
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * =====================================================================
 * FILE: MainWindow.java
 * PURPOSE:
 *   Main desktop application window displayed after login.
 *   Demonstrates Role-Based Access Control (RBAC) for ALL 3 roles:
 *     - ADMIN     : Full access + Manage Librarians + System Settings (MySQL)
 *     - LIBRARIAN : Books, Members, Borrow/Return, Reservations, Fines, Reports
 *     - MEMBER    : Student Catalog, My Loans/Reservations/Fines, My Profile
 *   Includes an ALWAYS-VISIBLE "Log Out" button in the top header bar
 *   AND in the sidebar so leaving back to LoginWindow is always easy!
 * CONCEPTS DEMONSTRATED:
 *   - OOP POLYMORPHISM (uses User.isAdmin(), canManageLibrarians(), etc.)
 *   - SWING/AWT (CardLayout, BorderLayout, JScrollPane)
 *   - MULTITHREADING (starts & stops background OverdueChecker daemon thread)
 *   - EVENT HANDLING (ActionListener for every menu button and Log Out)
 * =====================================================================
 */
public class MainWindow extends JFrame {

    private final User currentUser;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final Map<String, Runnable> refreshHooks = new LinkedHashMap<>();
    private final JLabel statusLbl = UIStyle.label("Overdue checker: starting...", UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY);
    private final JLabel policyLbl = UIStyle.label(" ", UIStyle.FONT_SMALL, UIStyle.TEXT_SECONDARY);
    private final OverdueChecker overdueChecker;
    private String activeKey;

    public MainWindow(User user) {
        super("Haramaya University Library — " + user.getEntityType() + " Portal (" + user.getUniversityId() + ")");
        this.currentUser = user;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1280, 780);
        setMinimumSize(new Dimension(1024, 650));
        setLocationRelativeTo(null);

        // MULTITHREADING: Background daemon thread checks overdue loans & fines
        overdueChecker = new OverdueChecker(msg -> statusLbl.setText("● " + msg));

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (UIStyle.confirm(MainWindow.this, "Exit", "Are you sure you want to exit the system?")) {
                    overdueChecker.stop();
                    System.exit(0);
                }
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UIStyle.BG_CANVAS);
        root.add(buildSidebar(), BorderLayout.WEST);

        // Right column: Top Header Bar (with ALWAYS-VISIBLE Log Out!) + Content + Status Bar
        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(UIStyle.BG_CANVAS);
        right.add(buildTopHeader(), BorderLayout.NORTH);

        content.setBackground(UIStyle.BG_CANVAS);
        content.setBorder(new EmptyBorder(16, 20, 14, 20));
        registerPanelsByRole();
        right.add(content, BorderLayout.CENTER);
        right.add(buildStatusBar(), BorderLayout.SOUTH);

        root.add(right, BorderLayout.CENTER);
        setContentPane(root);

        updatePolicyBar();
        navigateTo(currentUser.canManageLibraryData() ? "DASHBOARD" : "CATALOG");
        overdueChecker.start();
    }

    /** ALWAYS-VISIBLE top bar with user badge and prominent Log Out button. */
    private JPanel buildTopHeader() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIStyle.BORDER),
                new EmptyBorder(10, 20, 10, 20)));

        String roleTag = currentUser.getEntityType().toUpperCase();
        JLabel left = UIStyle.label(
                "Signed in as: " + currentUser.getFullName() + "  (" + currentUser.getUniversityId() + ")  •  " + roleTag,
                UIStyle.FONT_BODY_BOLD, UIStyle.PRIMARY_DARK);
        bar.add(left, BorderLayout.WEST);

        UIStyle.StyledButton logoutTopBtn = UIStyle.StyledButton.danger("Log Out");
        // EVENT HANDLING: ActionListener returns cleanly to LoginWindow
        logoutTopBtn.addActionListener(e -> performLogout());
        bar.add(logoutTopBtn, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(235, 0));
        sidebar.setBackground(UIStyle.SIDEBAR_BG);

        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(new EmptyBorder(20, 18, 16, 18));
        brand.add(UIStyle.label("HARAMAYA LIBRARY", new Font(UIStyle.FONT_NAME, Font.BOLD, 15), Color.WHITE));
        brand.add(Box.createVerticalStrut(3));
        brand.add(UIStyle.label(currentUser.getEntityType() + " Portal", UIStyle.FONT_SMALL, new Color(170, 210, 195)));
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel menu = new JPanel();
        menu.setOpaque(false);
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBorder(new EmptyBorder(4, 10, 8, 10));

        // OOP - POLYMORPHISM: Navigation options depend on the user's subclass permissions
        if (currentUser.canManageLibraryData()) {
            addNav(menu, "DASHBOARD", "Dashboard");
            addNav(menu, "BOOKS", "Book Management");
            addNav(menu, "MEMBERS", "Student Members");
            addNav(menu, "BORROWS", "Borrow & Return");
            addNav(menu, "RESERVATIONS", "Reservations");
            addNav(menu, "FINES", "Late Fines");
            addNav(menu, "REPORTS", "Reports & Export");
            if (currentUser.canManageLibrarians()) {
                addNav(menu, "LIBRARIANS", "Manage Librarians");
            }
            if (currentUser.canManageSystemSettings()) {
                addNav(menu, "SETTINGS", "System Settings");
            }
            if (currentUser.canViewAuditLog()) {
                addNav(menu, "AUDIT", "Audit Log");
            }
            addNav(menu, "PROFILE", "My Profile");
        } else {
            addNav(menu, "CATALOG", "Browse Books");
            addNav(menu, "MY_LOANS", "My Loans & Guide");
            addNav(menu, "PROFILE", "My Profile");
        }

        // Scrollable menu guarantees buttons never clip on small screens
        JScrollPane menuScroll = new JScrollPane(menu);
        menuScroll.setBorder(null);
        menuScroll.setOpaque(false);
        menuScroll.getViewport().setOpaque(false);
        sidebar.add(menuScroll, BorderLayout.CENTER);

        // Secondary Log Out button at bottom of sidebar as well
        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        foot.setBorder(new EmptyBorder(10, 12, 16, 12));
        UIStyle.StyledButton logoutSide = UIStyle.StyledButton.danger("Log Out");
        logoutSide.addActionListener(e -> performLogout());
        foot.add(logoutSide, BorderLayout.CENTER);
        sidebar.add(foot, BorderLayout.SOUTH);
        return sidebar;
    }

    private void addNav(JPanel menu, String key, String label) {
        JButton btn = new JButton("  " + label);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFont(UIStyle.FONT_BODY_BOLD);
        btn.setForeground(UIStyle.TEXT_ON_DARK);
        btn.setBackground(UIStyle.SIDEBAR_BG);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btn.setPreferredSize(new Dimension(210, 38));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                if (!key.equals(activeKey)) btn.setBackground(UIStyle.SIDEBAR_HOVER);
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                if (!key.equals(activeKey)) btn.setBackground(UIStyle.SIDEBAR_BG);
            }
        });
        btn.addActionListener(e -> navigateTo(key));
        navButtons.put(key, btn);
        menu.add(btn);
        menu.add(Box.createVerticalStrut(3));
    }

    private void registerPanelsByRole() {
        if (currentUser.canManageLibraryData()) {
            JPanel dash = AdminLibrarianPanels.createDashboard(this::navigateTo, currentUser);
            addPanel("DASHBOARD", dash);
            addPanel("BOOKS", AdminLibrarianPanels.createBookPanel(currentUser));
            addPanel("MEMBERS", AdminLibrarianPanels.createUsersPanel(
                    User.Role.MEMBER, "Student Members",
                    "Register, edit, deactivate, search, or view student borrow history", currentUser));
            addPanel("BORROWS", AdminLibrarianPanels.createBorrowReturnPanel(currentUser));
            addPanel("RESERVATIONS", AdminLibrarianPanels.createReservationsPanel(currentUser));
            addPanel("FINES", AdminLibrarianPanels.createFinesPanel(currentUser));
            addPanel("REPORTS", AdminLibrarianPanels.createReportsPanel());
            if (currentUser.canManageLibrarians()) {
                addPanel("LIBRARIANS", AdminLibrarianPanels.createUsersPanel(
                        User.Role.LIBRARIAN, "Manage Librarians (Admin Only)",
                        "Create, edit, activate/deactivate, or remove Librarian accounts", currentUser));
            }
            if (currentUser.canManageSystemSettings()) {
                addPanel("SETTINGS", AdminLibrarianPanels.createSettingsPanel(this::updatePolicyBar, currentUser));
            }
            if (currentUser.canViewAuditLog()) {
                addPanel("AUDIT", AdminLibrarianPanels.createAuditLogPanel());
            }
            addPanel("PROFILE", MemberPanels.createProfilePanel(currentUser));
        } else {
            addPanel("CATALOG", MemberPanels.createCatalogPanel(currentUser));
            addPanel("MY_LOANS", MemberPanels.createMyLoansPanel(currentUser));
            addPanel("PROFILE", MemberPanels.createProfilePanel(currentUser));
        }
    }

    private void addPanel(String key, JPanel panel) {
        content.add(panel, key);
        Object hook = panel.getClientProperty("refresh");
        if (hook instanceof Runnable r) refreshHooks.put(key, r);
    }

    public void navigateTo(String key) {
        if (!navButtons.containsKey(key)) return;
        activeKey = key;
        navButtons.forEach((k, b) -> b.setBackground(k.equals(key) ? UIStyle.SIDEBAR_ACTIVE : UIStyle.SIDEBAR_BG));
        cards.show(content, key);
        Runnable r = refreshHooks.get(key);
        if (r != null) r.run();
    }

    public void updatePolicyBar() {
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                return String.format("DB Policy: Max %d books  |  %d-day loan  |  %.2f %s/day late fine  |  %dh reserve hold",
                        DatabaseManager.getMaxBorrowBooks(), DatabaseManager.getLoanDays(),
                        DatabaseManager.getFinePerDay(), DatabaseManager.getCurrency(),
                        DatabaseManager.getReservationHoldHours());
            }
            @Override protected void done() {
                try { policyLbl.setText(get()); } catch (Exception ignored) {}
            }
        }.execute();
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIStyle.BORDER),
                new EmptyBorder(6, 18, 6, 18)));
        bar.add(statusLbl, BorderLayout.WEST);
        bar.add(policyLbl, BorderLayout.EAST);
        return bar;
    }

    /** Cleanly stops background thread, closes current window, and returns to LoginWindow. */
    private void performLogout() {
        if (!UIStyle.confirm(this, "Log Out", "Are you sure you want to log out?")) return;
        overdueChecker.stop();
        new LoginWindow().setVisible(true);
        dispose();
    }
}
