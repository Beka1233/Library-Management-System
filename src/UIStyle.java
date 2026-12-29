
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/*
 * =====================================================================
 * FILE: UIStyle.java
 * PURPOSE:
 *   Central Swing/AWT design helper so all screens share the same clean
 *   Haramaya University emerald-and-slate look. Contains:
 *     - Color palette & fonts
 *     - Reusable rounded card panel (RoundedPanel)
 *     - Reusable styled flat button with hover effect (StyledButton)
 *     - KPI metric card for dashboard (StatCard)
 *     - Book cover preview panel (BookCoverView)
 *     - Consistent JTable styling, text fields, headers, and dialogs
 * CONCEPTS DEMONSTRATED:
 *   - SWING & AWT GUI (Graphics2D, RenderingHints, LayoutManagers)
 *   - OOP INHERITANCE (custom subclasses of JPanel and JButton)
 *   - EVENT HANDLING (MouseAdapter for button hover effects)
 * =====================================================================
 */
public final class UIStyle {

    // ---- Color Palette ----
    public static final Color PRIMARY        = new Color(15, 92, 67);
    public static final Color PRIMARY_DARK   = new Color(11, 71, 51);
    public static final Color PRIMARY_LIGHT  = new Color(230, 242, 238);
    public static final Color SIDEBAR_BG     = new Color(16, 42, 38);
    public static final Color SIDEBAR_HOVER  = new Color(27, 66, 59);
    public static final Color SIDEBAR_ACTIVE = new Color(28, 107, 80);

    public static final Color BG_CANVAS      = new Color(244, 246, 245);
    public static final Color CARD_BG        = Color.WHITE;
    public static final Color BORDER         = new Color(218, 225, 222);

    public static final Color TEXT_PRIMARY   = new Color(28, 37, 35);
    public static final Color TEXT_SECONDARY = new Color(96, 110, 106);
    public static final Color TEXT_ON_DARK   = new Color(236, 242, 240);

    public static final Color INFO           = new Color(30, 107, 123);
    public static final Color SUCCESS        = new Color(28, 125, 78);
    public static final Color WARNING        = new Color(196, 134, 22);
    public static final Color DANGER         = new Color(185, 56, 44);

    // ---- Fonts ----
    public static final String FONT_NAME = pickFont();
    public static final Font FONT_TITLE     = new Font(FONT_NAME, Font.BOLD, 22);
    public static final Font FONT_SUBTITLE  = new Font(FONT_NAME, Font.BOLD, 15);
    public static final Font FONT_BODY      = new Font(FONT_NAME, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_NAME, Font.BOLD, 13);
    public static final Font FONT_SMALL     = new Font(FONT_NAME, Font.PLAIN, 12);
    public static final Font FONT_KPI       = new Font(FONT_NAME, Font.BOLD, 26);

    private UIStyle() {}

    private static String pickFont() {
        for (String name : new String[]{"Segoe UI", "Inter", "Arial", "SansSerif"}) {
            for (String avail : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
                if (avail.equalsIgnoreCase(name)) return name;
            }
        }
        return "SansSerif";
    }

    public static void applyLookAndFeel() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BODY_BOLD);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TableHeader.font", FONT_BODY_BOLD);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BODY_BOLD);
    }

    public static JTextField textField(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setFont(FONT_BODY);
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1), new EmptyBorder(6, 9, 6, 9)));
        tf.setBackground(Color.WHITE);
        tf.setForeground(TEXT_PRIMARY);
        return tf;
    }

    public static JPasswordField passwordField(int cols) {
        JPasswordField pf = new JPasswordField(cols);
        pf.setFont(FONT_BODY);
        pf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1), new EmptyBorder(6, 9, 6, 9)));
        pf.setBackground(Color.WHITE);
        pf.setForeground(TEXT_PRIMARY);
        return pf;
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    public static JLabel hintLabel(String text) {
        return label(text, new Font(FONT_NAME, Font.ITALIC, 11), TEXT_SECONDARY);
    }

    public static JPanel pageHeader(String title, String subtitle, JComponent right) {
        JPanel p = new JPanel(new BorderLayout(12, 4));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(0, 0, 12, 0));
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(label(title, FONT_TITLE, TEXT_PRIMARY));
        if (subtitle != null && !subtitle.isEmpty()) {
            JLabel sub = label(subtitle, FONT_SMALL, TEXT_SECONDARY);
            sub.setBorder(new EmptyBorder(2, 0, 0, 0));
            left.add(sub);
        }
        p.add(left, BorderLayout.WEST);
        if (right != null) p.add(right, BorderLayout.EAST);
        return p;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(32);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(235, 239, 237));
        table.setSelectionBackground(PRIMARY_LIGHT);
        table.setSelectionForeground(PRIMARY_DARK);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true); // Built-in column sorting
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);

        JTableHeader h = table.getTableHeader();
        h.setBackground(new Color(237, 241, 239));
        h.setForeground(TEXT_PRIMARY);
        h.setFont(FONT_BODY_BOLD);
        h.setPreferredSize(new Dimension(0, 36));
        h.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean sel,
                                                           boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(tbl, val, sel, focus, row, col);
                if (c instanceof JLabel lbl) {
                    lbl.setBorder(new EmptyBorder(0, 8, 0, 8));
                    String text = val == null ? "" : val.toString();
                    if (!sel) {
                        c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 251, 250));
                        c.setForeground(TEXT_PRIMARY);
                        lbl.setFont(FONT_BODY);
                        if (text.equalsIgnoreCase("OVERDUE") || text.equalsIgnoreCase("UNPAID")
                                || text.equalsIgnoreCase("UNAVAILABLE") || text.equalsIgnoreCase("INACTIVE")
                                || text.equalsIgnoreCase("EXPIRED")) {
                            c.setForeground(DANGER);
                            lbl.setFont(FONT_BODY_BOLD);
                        } else if (text.equalsIgnoreCase("RETURN_PENDING")) {
                            c.setForeground(WARNING);
                            lbl.setFont(FONT_BODY_BOLD);
                        } else if (text.equalsIgnoreCase("AVAILABLE") || text.equalsIgnoreCase("PAID")
                                || text.equalsIgnoreCase("RETURNED") || text.equalsIgnoreCase("READY")) {
                            c.setForeground(SUCCESS);
                            lbl.setFont(FONT_BODY_BOLD);
                        } else if (text.equalsIgnoreCase("PENDING") || text.equalsIgnoreCase("ACTIVE")) {
                            c.setForeground(INFO);
                            lbl.setFont(FONT_BODY_BOLD);
                        }
                    } else {
                        c.setBackground(PRIMARY_LIGHT);
                        c.setForeground(PRIMARY_DARK);
                    }
                }
                return c;
            }
        });
    }

    // ---- Message Dialog Helpers ----
    public static void showInfo(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Success / Information", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showWarning(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Validation Warning", JOptionPane.WARNING_MESSAGE);
    }

    public static void showError(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String msg) {
        return JOptionPane.showConfirmDialog(parent, msg, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    // =================================================================
    // REUSABLE CUSTOM SWING/AWT COMPONENTS
    // =================================================================

    /** Rounded card panel drawn with AWT Graphics2D. */
    public static class RoundedPanel extends JPanel {
        private final int arc;
        private final Color fill;
        private final Color border;

        public RoundedPanel(int arc) { this(arc, CARD_BG, BORDER); }

        public RoundedPanel(int arc, Color fill, Color border) {
            this.arc = arc;
            this.fill = fill;
            this.border = border;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            if (border != null) {
                g2.setColor(border);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Flat rounded button with mouse hover effects. */
    public static class StyledButton extends JButton {
        private final Color base, hover, textCol;
        private Color current, borderCol;

        public StyledButton(String text, Color base, Color hover, Color textCol) {
            super(text);
            this.base = base;
            this.hover = hover;
            this.textCol = textCol;
            this.current = base;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setForeground(textCol);
            setFont(FONT_BODY_BOLD);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMargin(new Insets(8, 14, 8, 14));

            // EVENT HANDLING: MouseAdapter provides hover and press visual feedback
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (isEnabled()) { current = hover; repaint(); } }
                @Override public void mouseExited(MouseEvent e)  { current = base; repaint(); }
                @Override public void mousePressed(MouseEvent e) { if (isEnabled()) { current = hover.darker(); repaint(); } }
                @Override public void mouseReleased(MouseEvent e){ if (isEnabled()) { current = hover; repaint(); } }
            });
        }

        public static StyledButton primary(String t)   { return new StyledButton(t, PRIMARY, PRIMARY_DARK, Color.WHITE); }
        public static StyledButton info(String t)      { return new StyledButton(t, INFO, new Color(20, 82, 95), Color.WHITE); }
        public static StyledButton warning(String t)   { return new StyledButton(t, WARNING, new Color(162, 108, 14), Color.WHITE); }
        public static StyledButton danger(String t)    { return new StyledButton(t, DANGER, new Color(148, 40, 32), Color.WHITE); }
        public static StyledButton secondary(String t) {
            StyledButton b = new StyledButton(t, Color.WHITE, new Color(235, 240, 238), TEXT_PRIMARY);
            b.borderCol = BORDER;
            return b;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isEnabled() ? current : new Color(202, 208, 206));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            if (borderCol != null) {
                g2.setColor(borderCol);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            }
            g2.dispose();
            setForeground(isEnabled() ? textCol : Color.DARK_GRAY);
            super.paintComponent(g);
        }
    }

    /** Dashboard KPI Metric Card with colored accent bar. */
    public static class StatCard extends RoundedPanel {
        private final JLabel valueLbl;
        private final JLabel subLbl;
        private final Color accent;

        public StatCard(String title, String value, String subtitle, Color accent) {
            super(12, Color.WHITE, BORDER);
            this.accent = accent;
            setLayout(new BorderLayout(0, 5));
            setBorder(new EmptyBorder(14, 18, 14, 18));
            add(label(title.toUpperCase(), new Font(FONT_NAME, Font.BOLD, 11), TEXT_SECONDARY), BorderLayout.NORTH);
            valueLbl = label(value, FONT_KPI, accent);
            subLbl = label(subtitle == null ? "" : subtitle, FONT_SMALL, TEXT_SECONDARY);
            add(valueLbl, BorderLayout.CENTER);
            add(subLbl, BorderLayout.SOUTH);
        }

        public void setValue(String v)    { valueLbl.setText(v); }
        public void setSubtitle(String s) { subLbl.setText(s); }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(accent);
            g2.fillRoundRect(0, 0, 5, getHeight() - 1, 5, 5);
            g2.dispose();
        }
    }

    /** Book cover image viewer (scales MySQL LONGBLOB image or draws placeholder). */
    public static class BookCoverView extends JPanel {
        private Image img;
        private final int w, h;

        public BookCoverView(int w, int h) {
            this.w = w; this.h = h;
            Dimension d = new Dimension(w, h);
            setPreferredSize(d); setMinimumSize(d); setMaximumSize(d);
            setBackground(new Color(235, 240, 238));
            setBorder(BorderFactory.createLineBorder(BORDER, 1));
            setPlaceholder("No Book", "");
        }

        public void setCoverBytes(byte[] bytes, String title, String author) {
            BufferedImage bi = SecurityUtil.bytesToImage(bytes);
            this.img = (bi != null)
                    ? SecurityUtil.scaleToFit(bi, w - 4, h - 4)
                    : SecurityUtil.createPlaceholderCover(title, author, w - 4, h - 4);
            repaint();
        }

        public void setPlaceholder(String title, String author) {
            this.img = SecurityUtil.createPlaceholderCover(title, author, w - 4, h - 4);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (img != null) {
                g.drawImage(img, (getWidth() - img.getWidth(null)) / 2,
                        (getHeight() - img.getHeight(null)) / 2, null);
            }
        }
    }
}
