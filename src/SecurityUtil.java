
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableModel;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.regex.Pattern;

/*
 * =====================================================================
 * FILE: SecurityUtil.java
 * PURPOSE:
 *   Central helper class for:
 *     1. Haramaya University input validation (throws InvalidInputException)
 *     2. Real-time Swing KeyListener, DocumentListener, FocusListener &
 *        ActionListener validation for HU ID, Phone (09XXXXXXXX), Building
 *        Name (not numbers only), Dorm Number (digits only), and Names
 *     3. Salted SHA-256 hashing for TWO distinct purposes:
 *          - password_hash        -> Sign In authentication
 *          - security_answer_hash -> Forgot Password recovery ("building|dorm")
 *     4. Book cover image validation, scaling, and placeholder drawing (AWT)
 *     5. CSV report export
 * CONCEPTS DEMONSTRATED:
 *   - EXCEPTION HANDLING (throws InvalidInputException on bad input)
 *   - EVENT HANDLING (KeyAdapter, DocumentListener, FocusAdapter, ActionListener)
 *   - AWT GRAPHICS (Graphics2D scaling and placeholder book covers)
 *   - SECURITY (salted SHA-256 password & recovery hashing)
 * =====================================================================
 */
public final class SecurityUtil {

    // Exactly 7 characters: 4 digits + '/' + 2 digits  (example: 1201/17)
    private static final Pattern HU_ID_PATTERN = Pattern.compile("^\\d{4}/\\d{2}$");

    // Must be a Haramaya University email (@haramaya.edu.et or @subdomain.haramaya.edu.et)
    private static final Pattern HU_EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._+-]+@([A-Za-z0-9-]+\\.)*haramaya\\.edu\\.et$", Pattern.CASE_INSENSITIVE);

    // Person / author names: letters, spaces, dots, apostrophes, hyphens — NO digits allowed
    private static final Pattern NAME_NO_DIGITS_PATTERN = Pattern.compile("^[A-Za-z .,'-]{2,120}$");

    // Ethiopian mobile phone format: MUST start with "09" followed by exactly 8 digits (10 digits total)
    private static final Pattern PHONE_PATTERN = Pattern.compile("^09\\d{8}$");

    // Building name: must contain at least one letter (cannot be numbers only or symbols only)
    private static final Pattern BUILDING_NAME_PATTERN = Pattern.compile("^(?=.*[A-Za-z])[A-Za-z0-9 .,'()/+\\-]{2,80}$");

    // Dorm number: digits ONLY (no strings/letters), 1 to 5 digits (positive integer > 0)
    private static final Pattern DORM_NUMBER_PATTERN = Pattern.compile("^\\d{1,5}$");

    private static final long MAX_IMAGE_BYTES = 5L * 1024L * 1024L; // 5 MB
    private static final String SALT_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecurityUtil() {}

    // -----------------------------------------------------------------
    // 1. VALIDATION METHODS (throw custom InvalidInputException)
    // -----------------------------------------------------------------

    /**
     * EXCEPTION HANDLING: Checks Haramaya University ID length (7) and '/' format (e.g., 1201/17).
     */
    public static String validateUniversityId(String id) throws InvalidInputException {
        String clean = id == null ? "" : id.trim();
        if (clean.isEmpty()) {
            throw new InvalidInputException("University ID", "University ID cannot be empty. Example: 1201/17");
        }
        if (clean.length() != 7) {
            throw new InvalidInputException("University ID",
                    "Invalid University ID length (" + clean.length() + ").\n" +
                            "Haramaya University ID must be exactly 7 characters with '/'. Example: 1201/17");
        }
        if (!clean.contains("/")) {
            throw new InvalidInputException("University ID",
                    "University ID must include a forward slash '/'. Example: 1201/17");
        }
        if (!HU_ID_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException("University ID",
                    "Invalid University ID format: '" + clean + "'.\n" +
                            "Use 4 digits, '/', and 2 digits. Example: 1201/17");
        }
        return clean;
    }

    /**
     * EXCEPTION HANDLING: Allows ONLY Haramaya University emails (@haramaya.edu.et or @*.haramaya.edu.et).
     * Rejects personal domains like gmail.com or yahoo.com.
     */
    public static String validateHaramayaEmail(String email) throws InvalidInputException {
        String clean = email == null ? "" : email.trim().toLowerCase();
        if (clean.isEmpty()) {
            throw new InvalidInputException("Email", "University email cannot be empty.");
        }
        if (!HU_EMAIL_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException("Email",
                    "Invalid email: '" + clean + "'.\n" +
                            "Only Haramaya University email is allowed (ending with @haramaya.edu.et or .haramaya.edu.et).\n" +
                            "Personal emails like @gmail.com are NOT permitted.");
        }
        return clean;
    }

    /**
     * EXCEPTION HANDLING: Prevents numbers or invalid symbols in author names or person names.
     */
    public static String validateNameNoDigits(String value, String fieldLabel) throws InvalidInputException {
        String clean = value == null ? "" : value.trim();
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldLabel, fieldLabel + " cannot be empty.");
        }
        if (clean.matches(".*\\d.*")) {
            throw new InvalidInputException(fieldLabel, fieldLabel + " cannot contain numbers!");
        }
        if (!NAME_NO_DIGITS_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException(fieldLabel,
                    fieldLabel + " must contain only letters and basic punctuation (at least 2 characters).");
        }
        return clean;
    }

    public static String validateNotBlank(String value, String fieldLabel) throws InvalidInputException {
        String clean = value == null ? "" : value.trim();
        if (clean.isEmpty()) {
            throw new InvalidInputException(fieldLabel, fieldLabel + " cannot be empty.");
        }
        return clean;
    }

    public static String validateNotOnlyNumbers(String value, String fieldLabel) throws InvalidInputException {
        String clean = validateNotBlank(value, fieldLabel);
        if (clean.matches("^\\d+$")) {
            throw new InvalidInputException(fieldLabel, fieldLabel + " cannot consist only of numbers!");
        }
        return clean;
    }

    /**
     * EXCEPTION HANDLING: Strictly enforces Ethiopian mobile format 09XXXXXXXX (10 digits starting with 09).
     */
    public static String validatePhone(String phone) throws InvalidInputException {
        String clean = phone == null ? "" : phone.trim();
        if (clean.isEmpty()) {
            throw new InvalidInputException("Phone", "Phone number cannot be empty. Format: 09XXXXXXXX");
        }
        if (!clean.matches("^\\d+$")) {
            throw new InvalidInputException("Phone", "Phone number must contain digits only (no letters or symbols). Format: 09XXXXXXXX");
        }
        if (!clean.startsWith("09")) {
            throw new InvalidInputException("Phone", "Phone number must start with '09'! Example: 0912345678");
        }
        if (!PHONE_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException("Phone",
                    "Phone number must be exactly 10 digits starting with '09' (you entered " + clean.length() + ").\n" +
                            "Example: 0912345678");
        }
        return clean;
    }

    /**
     * EXCEPTION HANDLING: Building name cannot be blank and cannot be numbers only (must include letters).
     */
    public static String validateBuildingName(String building) throws InvalidInputException {
        String clean = validateNotBlank(building, "Building Name");
        if (clean.matches("^\\d+$")) {
            throw new InvalidInputException("Building Name",
                    "Building Name cannot be numbers only! Include letters (e.g. 'Block 14', 'Admin Block').");
        }
        if (!BUILDING_NAME_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException("Building Name",
                    "Building Name must be 2–80 characters and contain at least one letter (e.g. 'Block 14', 'Library Block').");
        }
        return clean;
    }

    /**
     * EXCEPTION HANDLING: Dorm/Office number must be digits only (no strings/letters), e.g. 205.
     */
    public static String validateDormNumber(String dorm) throws InvalidInputException {
        String clean = validateNotBlank(dorm, "Dorm Number");
        if (!DORM_NUMBER_PATTERN.matcher(clean).matches()) {
            throw new InvalidInputException("Dorm Number",
                    "Dorm Number must contain digits only (no letters or text strings). Example: 205");
        }
        if (Integer.parseInt(clean) <= 0) {
            throw new InvalidInputException("Dorm Number", "Dorm Number must be greater than 0. Example: 205");
        }
        return clean;
    }

    public static String validatePassword(String password) throws InvalidInputException {
        if (password == null || password.length() < 6) {
            throw new InvalidInputException("Password", "Password must be at least 6 characters long.");
        }
        return password;
    }

    public static void validateBuildingAndDorm(String building, String dorm) throws InvalidInputException {
        validateBuildingName(building);
        validateDormNumber(dorm);
    }

    public static boolean isValidUniversityIdQuiet(String id) {
        return id != null && HU_ID_PATTERN.matcher(id.trim()).matches();
    }

    public static boolean isValidHaramayaEmailQuiet(String email) {
        return email != null && HU_EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhoneQuiet(String phone) {
        return phone != null && PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static boolean isValidBuildingNameQuiet(String building) {
        return building != null && BUILDING_NAME_PATTERN.matcher(building.trim()).matches();
    }

    public static boolean isValidDormNumberQuiet(String dorm) {
        if (dorm == null) return false;
        String clean = dorm.trim();
        return DORM_NUMBER_PATTERN.matcher(clean).matches() && Integer.parseInt(clean) > 0;
    }

    // -----------------------------------------------------------------
    // 2. LIVE EVENT LISTENERS (KeyListener filters for Swing fields)
    // -----------------------------------------------------------------

    /* EVENT HANDLING: Blocks digit typing in Name / Author / Category fields and shows a hint. */
    public static void attachNoDigitsFilter(JTextField field, JLabel hintLabel, String fieldLabel) {
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (Character.isDigit(c)) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText(fieldLabel + " cannot contain numbers!");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                } else if (hintLabel != null && !hintLabel.getText().isEmpty()) {
                    hintLabel.setText(" ");
                }
            }
        });
    }

    /** EVENT HANDLING: Restricts field to digits and '/' with max length 7 (example: 1201/17). */
    public static void attachUniversityIdFilter(JTextField field, JLabel hintLabel) {
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == KeyEvent.VK_BACK_SPACE || c == KeyEvent.VK_DELETE) return;
                String current = field.getText();
                if (current.length() >= 7 && field.getSelectedText() == null) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Max 7 characters! Example: 1201/17");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                    return;
                }
                if (!Character.isDigit(c) && c != '/') {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Only digits and '/' allowed (e.g. 1201/17)");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                    return;
                }
                if (c == '/' && current.contains("/")) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    return;
                }
                if (hintLabel != null) {
                    hintLabel.setText("Format: 4 digits + '/' + 2 digits (e.g. 1201/17)");
                    hintLabel.setForeground(UIStyle.TEXT_SECONDARY);
                }
            }
        });
    }

    /** EVENT HANDLING: Restricts field to digits only (for ISBN digits, etc.). */
    public static void attachDigitsOnlyFilter(JTextField field, int maxLen, JLabel hintLabel, String fieldLabel) {
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == KeyEvent.VK_BACK_SPACE || c == KeyEvent.VK_DELETE) return;
                if (!Character.isDigit(c)) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText(fieldLabel + " accepts digits only!");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                } else if (field.getText().length() >= maxLen && field.getSelectedText() == null) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                } else if (hintLabel != null) {
                    hintLabel.setText(" ");
                }
            }
        });
    }

    /**
     * EVENT HANDLING: Enforces Ethiopian phone format 09XXXXXXXX (10 digits starting with 09).
     * Uses KeyListener (blocks invalid typing), DocumentListener (checks pasted text),
     * FocusListener, and ActionListener (validates on Enter).
     */
    public static void attachPhoneFilter(JTextField field, JLabel hintLabel) {
        field.setToolTipText("Format: 09XXXXXXXX (exactly 10 digits starting with 09)");

        Runnable updateHint = () -> {
            if (hintLabel == null) return;
            String t = field.getText().trim();
            if (t.isEmpty()) {
                hintLabel.setText("Phone format: 09XXXXXXXX (10 digits starting with 09)");
                hintLabel.setForeground(UIStyle.TEXT_SECONDARY);
            } else if (!t.matches("^\\d+$")) {
                hintLabel.setText("Phone must contain digits only! Format: 09XXXXXXXX");
                hintLabel.setForeground(UIStyle.DANGER);
            } else if (t.length() >= 1 && t.charAt(0) != '0') {
                hintLabel.setText("Phone must start with '09'! First digit must be 0.");
                hintLabel.setForeground(UIStyle.DANGER);
            } else if (t.length() >= 2 && !t.startsWith("09")) {
                hintLabel.setText("Phone must start with '09'! Second digit must be 9.");
                hintLabel.setForeground(UIStyle.DANGER);
            } else if (t.length() < 10) {
                hintLabel.setText("Phone: " + t.length() + "/10 digits — enter " + (10 - t.length()) + " more digit(s).");
                hintLabel.setForeground(UIStyle.INFO);
            } else if (isValidPhoneQuiet(t)) {
                hintLabel.setText("Valid phone number (" + t + ").");
                hintLabel.setForeground(UIStyle.SUCCESS);
            } else {
                hintLabel.setText("Invalid phone! Must be 10 digits starting with 09.");
                hintLabel.setForeground(UIStyle.DANGER);
            }
        };

        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == KeyEvent.VK_BACK_SPACE || c == KeyEvent.VK_DELETE) return;
                String current = field.getText();
                int caret = field.getCaretPosition();
                boolean hasSelection = field.getSelectedText() != null;

                if (!Character.isDigit(c)) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Phone accepts digits only! Format: 09XXXXXXXX");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                    return;
                }
                if (current.length() >= 10 && !hasSelection) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Phone is capped at 10 digits (09XXXXXXXX).");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                    return;
                }
                // Enforce first two digits strictly as "0" and "9" when inserting at index 0 or 1
                int insertPos = hasSelection ? field.getSelectionStart() : caret;
                if (insertPos == 0 && c != '0') {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("First digit of phone must be '0' (format: 09XXXXXXXX).");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                    return;
                }
                if (insertPos == 1 && c != '9') {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Second digit of phone must be '9' (format: 09XXXXXXXX).");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                }
            }
        });

        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { SwingUtilities.invokeLater(updateHint); }
            @Override public void removeUpdate(DocumentEvent e) { SwingUtilities.invokeLater(updateHint); }
            @Override public void changedUpdate(DocumentEvent e) { SwingUtilities.invokeLater(updateHint); }
        });
        field.addActionListener(e -> updateHint.run());
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                String t = field.getText().trim();
                if (!t.isEmpty() && !isValidPhoneQuiet(t)) updateHint.run();
            }
        });
    }

    /**
     * EVENT HANDLING: Ensures Building Name is NOT numbers only (must contain at least one letter).
     * Uses DocumentListener, ActionListener (on Enter), and FocusListener for live feedback.
     */
    public static void attachBuildingNameFilter(JTextField field, JLabel hintLabel) {
        field.setToolTipText("Include letters — cannot be numbers only (e.g. Block 14, Admin Block)");

        Runnable check = () -> {
            if (hintLabel == null) return;
            String t = field.getText().trim();
            if (t.isEmpty()) {
                hintLabel.setText("Building Name example: Block 14 or Library Block (not numbers only).");
                hintLabel.setForeground(UIStyle.TEXT_SECONDARY);
            } else if (t.matches("^\\d+$")) {
                hintLabel.setText("Building Name cannot be numbers only! Include letters (e.g. Block " + t + ").");
                hintLabel.setForeground(UIStyle.DANGER);
            } else if (!isValidBuildingNameQuiet(t)) {
                hintLabel.setText("Building Name must be 2–80 chars and contain at least one letter.");
                hintLabel.setForeground(UIStyle.DANGER);
            } else {
                hintLabel.setText("Valid Building Name (" + t + ").");
                hintLabel.setForeground(UIStyle.SUCCESS);
            }
        };

        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
            @Override public void removeUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
            @Override public void changedUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
        });
        field.addActionListener(e -> {
            check.run();
            try { validateBuildingName(field.getText()); }
            catch (InvalidInputException ex) { UIStyle.showWarning(field, ex.getMessage()); }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                if (!field.getText().trim().isEmpty()) check.run();
            }
        });
    }

    /**
     * EVENT HANDLING: Ensures Dorm Number is digits ONLY (no strings/letters), e.g. 205.
     * Uses KeyListener (blocks letters immediately), DocumentListener (checks pasted text),
     * ActionListener (on Enter), and FocusListener.
     */
    public static void attachDormNumberFilter(JTextField field, JLabel hintLabel) {
        field.setToolTipText("Digits only — no letters or strings (e.g. 205)");

        Runnable check = () -> {
            if (hintLabel == null) return;
            String t = field.getText().trim();
            if (t.isEmpty()) {
                hintLabel.setText("Dorm Number must be digits only (e.g. 205).");
                hintLabel.setForeground(UIStyle.TEXT_SECONDARY);
            } else if (!t.matches("^\\d+$")) {
                hintLabel.setText("Dorm Number cannot be a string/letters! Digits only (e.g. 205).");
                hintLabel.setForeground(UIStyle.DANGER);
            } else if (!isValidDormNumberQuiet(t)) {
                hintLabel.setText("Dorm Number must be between 1 and 99999.");
                hintLabel.setForeground(UIStyle.DANGER);
            } else {
                hintLabel.setText("Valid Dorm Number (" + t + ").");
                hintLabel.setForeground(UIStyle.SUCCESS);
            }
        };

        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == KeyEvent.VK_BACK_SPACE || c == KeyEvent.VK_DELETE) return;
                if (!Character.isDigit(c)) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Dorm Number cannot contain letters/strings! Digits only (e.g. 205).");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                } else if (field.getText().length() >= 5 && field.getSelectedText() == null) {
                    e.consume();
                    Toolkit.getDefaultToolkit().beep();
                    if (hintLabel != null) {
                        hintLabel.setText("Dorm Number max length is 5 digits.");
                        hintLabel.setForeground(UIStyle.DANGER);
                    }
                }
            }
        });

        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
            @Override public void removeUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
            @Override public void changedUpdate(DocumentEvent e) { SwingUtilities.invokeLater(check); }
        });
        field.addActionListener(e -> {
            check.run();
            try { validateDormNumber(field.getText()); }
            catch (InvalidInputException ex) { UIStyle.showWarning(field, ex.getMessage()); }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                if (!field.getText().trim().isEmpty()) check.run();
            }
        });
    }

    // -----------------------------------------------------------------
    // 3. PASSWORD & BUILDING+DORM HASHING (Salted SHA-256)
    // -----------------------------------------------------------------

    public static String hashPassword(String plain) {
        String salt = generateSalt(11);
        return hashWithSalt(plain, salt);
    }

    /* Combines building name and dorm number normalized to lowercase before hashing. */
    public static String hashSecurityBuildingDorm(String building, String dorm) {
        String combined = building.trim().toLowerCase() + "|" + dorm.trim().toLowerCase();
        return hashPassword(combined);
    }

    public static boolean verifyPassword(String plain, String storedHash) {
        if (plain == null || storedHash == null || !storedHash.contains(":")) return false;
        String salt = storedHash.substring(0, storedHash.indexOf(':'));
        String computed = hashWithSalt(plain, salt);
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean verifyBuildingDorm(String building, String dorm, String storedHash) {
        if (building == null || dorm == null) return false;
        String combined = building.trim().toLowerCase() + "|" + dorm.trim().toLowerCase();
        return verifyPassword(combined, storedHash);
    }

    private static String generateSalt(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) sb.append(SALT_CHARS.charAt(RANDOM.nextInt(SALT_CHARS.length())));
        return sb.toString();
    }

    private static String hashWithSalt(String plain, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + plain).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format("%02x", b));
            return salt + ":" + hex;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable.", e);
        }
    }

    // -----------------------------------------------------------------
    // 4. IMAGE HELPERS (Book cover validation, scaling, default cover)
    // -----------------------------------------------------------------

    public static byte[] readAndValidateImage(File file) throws IOException, InvalidInputException {
        if (file == null || !file.exists()) throw new InvalidInputException("Cover Image", "Image file does not exist.");
        String name = file.getName().toLowerCase();
        if (!(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif"))) {
            throw new InvalidInputException("Cover Image", "Unsupported format. Choose PNG, JPG, JPEG, or GIF.");
        }
        if (file.length() > MAX_IMAGE_BYTES) {
            throw new InvalidInputException("Cover Image", "Image is too large (max 5 MB).");
        }
        byte[] raw = Files.readAllBytes(file.toPath());
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(raw));
        if (img == null) throw new InvalidInputException("Cover Image", "Selected file is not a valid image.");

        // Auto-resize large images so MySQL LONGBLOB & Swing UI stay fast
        int maxDim = 640;
        if (img.getWidth() > maxDim || img.getHeight() > maxDim) {
            double scale = Math.min((double) maxDim / img.getWidth(), (double) maxDim / img.getHeight());
            int w = Math.max(1, (int) (img.getWidth() * scale));
            int h = Math.max(1, (int) (img.getHeight() * scale));
            BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = scaled.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(img, 0, 0, w, h, Color.WHITE, null);
            g2.dispose();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(scaled, "jpg", baos);
            return baos.toByteArray();
        }
        return raw;
    }

    public static BufferedImage bytesToImage(byte[] data) {
        if (data == null || data.length == 0) return null;
        try { return ImageIO.read(new ByteArrayInputStream(data)); }
        catch (IOException e) { return null; }
    }

    public static Image scaleToFit(BufferedImage src, int maxW, int maxH) {
        if (src == null) return null;
        double ratio = Math.min((double) maxW / src.getWidth(), (double) maxH / src.getHeight());
        int w = Math.max(1, (int) (src.getWidth() * ratio));
        int h = Math.max(1, (int) (src.getHeight() * ratio));
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dst.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.drawImage(src, 0, 0, w, h, null);
        g2.dispose();
        return dst;
    }

    /** Generates a clean default book cover using AWT Graphics2D when no image was uploaded. */
    public static BufferedImage createPlaceholderCover(String title, String author, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int hash = Math.abs((title == null ? "Book" : title).hashCode());
        Color[] top = {new Color(15, 92, 67), new Color(24, 72, 108), new Color(72, 54, 128), new Color(122, 58, 44)};
        Color[] bot = {new Color(32, 134, 98), new Color(40, 118, 158), new Color(110, 88, 178), new Color(168, 86, 62)};
        int i = hash % top.length;
        g2.setPaint(new GradientPaint(0, 0, top[i], w, h, bot[i]));
        g2.fillRect(0, 0, w, h);
        g2.setColor(new Color(0, 0, 0, 45));
        g2.fillRect(0, 0, Math.max(8, w / 16), h);
        g2.setColor(new Color(255, 255, 255, 85));
        g2.drawRect(10, 10, w - 20, h - 20);

        g2.setColor(new Color(255, 255, 255, 210));
        g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(10, w / 16)));
        String brand = "HU LIBRARY";
        g2.drawString(brand, (w - g2.getFontMetrics().stringWidth(brand)) / 2, Math.max(30, h / 6));

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Serif", Font.BOLD, Math.max(12, w / 11)));
        FontMetrics fm = g2.getFontMetrics();
        String safeTitle = (title == null || title.isBlank()) ? "No Cover" : title.trim();
        int maxW = w - 28;
        int y = h / 2 - 10;
        StringBuilder line = new StringBuilder();
        int count = 0;
        for (String word : safeTitle.split("\\s+")) {
            String cand = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(cand) > maxW && !line.isEmpty()) {
                g2.drawString(line.toString(), (w - fm.stringWidth(line.toString())) / 2, y);
                y += fm.getHeight();
                line = new StringBuilder(word);
                if (++count >= 3) break;
            } else {
                line = new StringBuilder(cand);
            }
        }
        if (count < 4 && !line.isEmpty()) {
            g2.drawString(line.toString(), (w - fm.stringWidth(line.toString())) / 2, y);
        }

        if (author != null && !author.isBlank()) {
            g2.setColor(new Color(255, 255, 255, 215));
            g2.setFont(new Font("SansSerif", Font.PLAIN, Math.max(9, w / 16)));
            String a = author.length() > 22 ? author.substring(0, 20) + "..." : author;
            g2.drawString(a, (w - g2.getFontMetrics().stringWidth(a)) / 2, h - 22);
        }
        g2.dispose();
        return img;
    }

    // -----------------------------------------------------------------
    // 5. CSV EXPORT HELPER
    // -----------------------------------------------------------------

    public static void exportTableToCsv(TableModel model, File target) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8))) {
            bw.write('\uFEFF'); // UTF-8 BOM for Microsoft Excel compatibility
            int cols = model.getColumnCount();
            for (int c = 0; c < cols; c++) {
                if (c > 0) bw.write(',');
                bw.write(csvEscape(model.getColumnName(c)));
            }
            bw.newLine();
            for (int r = 0; r < model.getRowCount(); r++) {
                for (int c = 0; c < cols; c++) {
                    if (c > 0) bw.write(',');
                    Object v = model.getValueAt(r, c);
                    bw.write(csvEscape(v == null ? "" : v.toString()));
                }
                bw.newLine();
            }
        }
    }

    private static String csvEscape(String text) {
        String s = text.replace("\"", "\"\"");
        return (s.contains(",") || s.contains("\"") || s.contains("\n")) ? "\"" + s + "\"" : s;
    }
}
