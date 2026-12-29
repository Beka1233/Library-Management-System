

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/*
 * =====================================================================
 * FILE: DatabaseManager.java
 * PURPOSE:
 *   SINGLE, EASY-TO-READ database access & business-logic class for the
 *   entire Library Management System. Connects to XAMPP MySQL / MariaDB
 *   using JDBC PreparedStatements and handles:
 *     - Connection & System Settings (stored in MySQL `system_settings`)
 *     - Sign In (by University ID or Email), Sign Up, Forgot Password
 *     - Role management: ADMIN, LIBRARIAN, and MEMBER (Students)
 *     - Book CRUD + LONGBLOB cover image upload/display + Search/Sort
 *     - Transactional Borrow & Return (atomic commit/rollback + FOR UPDATE)
 *     - Reservations queue (auto-promoted to READY when a copy returns)
 *     - Automatic overdue tracking & late-return fine calculation
 *     - All 6 required Library Reports
 * CONCEPTS DEMONSTRATED:
 *   - JDBC (DriverManager, Connection, PreparedStatement, ResultSet)
 *   - DATABASE TRANSACTIONS (setAutoCommit(false), commit(), rollback())
 *   - EXCEPTION HANDLING (SQLException & InvalidInputException)
 *   - OOP POLYMORPHISM (mapUser creates Admin, Librarian, or Member)
 * =====================================================================
 */
public class DatabaseManager {

    // Simple records to return structured results to the Swing UI
    public record DashboardStats(int titles, int totalCopies, int availableCopies,
                                 int members, int librarians, int activeBorrows,
                                 int overdueBorrows, int pendingReturns,
                                 int pendingReservations, double unpaidFines) {}

    public record ReportData(String title, String[] columns, List<Object[]> rows, String summary) {}

    public record ActivityLog(int logId, String actor, String role, String action, String details, String createdAt) {}

    // Connection settings loaded ONLY from db.properties (needed before connecting to MySQL)
    private static final Properties DB_PROPS = new Properties();
    private static boolean driverLoaded = false;

    static {
        DB_PROPS.setProperty("db.host", "localhost");
        DB_PROPS.setProperty("db.port", "3306");
        DB_PROPS.setProperty("db.name", "library_db");
        DB_PROPS.setProperty("db.user", "root");
        DB_PROPS.setProperty("db.password", "");
        DB_PROPS.setProperty("db.params", "useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Africa/Addis_Ababa");
        loadProps("db.properties");
        loadProps("db.local.properties");
    }

    private static void loadProps(String path) {
        try (FileInputStream fis = new FileInputStream(path)) {
            DB_PROPS.load(fis);
        } catch (IOException ignored) {}
    }

    // -----------------------------------------------------------------
    // 1. JDBC CONNECTION
    // -----------------------------------------------------------------

    public static String getDbName() {
        return DB_PROPS.getProperty("db.name", "library_db");
    }

    public static Connection getConnection() throws SQLException {
        if (!driverLoaded) {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
                driverLoaded = true;
            } catch (ClassNotFoundException e) {
                throw new SQLException("MySQL JDBC driver not found! Place mysql-connector-j.jar in the lib/ folder.");
            }
        }
        String url = "jdbc:mysql://" + DB_PROPS.getProperty("db.host") + ":" + DB_PROPS.getProperty("db.port")
                + "/" + DB_PROPS.getProperty("db.name") + "?" + DB_PROPS.getProperty("db.params");
        return DriverManager.getConnection(url, DB_PROPS.getProperty("db.user"), DB_PROPS.getProperty("db.password"));
    }

    public static boolean testConnection(StringBuilder errorOut) {
        try (Connection c = getConnection()) {
            return c != null && !c.isClosed();
        } catch (SQLException e) {
            if (errorOut != null) errorOut.append(e.getMessage());
            return false;
        }
    }

    // -----------------------------------------------------------------
    // 2. SYSTEM SETTINGS (Stored in MySQL table `system_settings`)
    // -----------------------------------------------------------------

    public static String getSetting(String key, String fallback) {
        String sql = "SELECT setting_value FROM system_settings WHERE setting_key = ?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : fallback;
            }
        } catch (SQLException e) {
            return fallback;
        }
    }

    public static int getSettingInt(String key, int fallback) {
        try { return Integer.parseInt(getSetting(key, String.valueOf(fallback)).trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    public static double getSettingDouble(String key, double fallback) {
        try { return Double.parseDouble(getSetting(key, String.valueOf(fallback)).trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    public static void updateSetting(String key, String value) throws SQLException {
        String sql = "INSERT INTO system_settings (setting_key, setting_value) VALUES (?, ?) " +
                "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, value.trim());
            ps.executeUpdate();
        }
    }

    public static String getLibraryName()        { return getSetting("library_name", "Haramaya University Library"); }
    public static int getMaxBorrowBooks()        { return getSettingInt("max_borrow_books", 3); }
    public static int getLoanDays()              { return getSettingInt("loan_days", 7); }
    public static double getFinePerDay()         { return getSettingDouble("fine_per_day", 10.0); }
    public static String getCurrency()           { return getSetting("currency", "ETB"); }
    public static int getOverdueCheckSeconds()   { return Math.max(15, getSettingInt("overdue_check_seconds", 60)); }
    public static int getReservationHoldHours()  { return Math.max(1, getSettingInt("reservation_hold_hours", 48)); }

    // -----------------------------------------------------------------
    // 3. AUTHENTICATION & USER MANAGEMENT (ADMIN / LIBRARIAN / MEMBER)
    // -----------------------------------------------------------------

    /** OOP - POLYMORPHISM: Instantiates Admin, Librarian, or Member based on DB role column. */
    private static User mapUser(ResultSet rs) throws SQLException {
        int id = rs.getInt("user_id");
        String huId = rs.getString("university_id");
        String hash = rs.getString("password_hash");
        String role = rs.getString("role");
        String name = rs.getString("full_name");
        String email = rs.getString("email");
        String phone = rs.getString("phone");
        String addr = rs.getString("address");
        String building = rs.getString("building_name");
        String dorm = rs.getString("dorm_number");
        String secHash = rs.getString("security_answer_hash");
        java.sql.Date rd = rs.getDate("registration_date");
        LocalDate regDate = rd != null ? rd.toLocalDate() : LocalDate.now();
        boolean active = rs.getBoolean("is_active");

        return switch (role.toUpperCase()) {
            case "ADMIN"     -> new Admin(id, huId, hash, name, email, phone, addr, building, dorm, secHash, regDate, active);
            case "LIBRARIAN" -> new Librarian(id, huId, hash, name, email, phone, addr, building, dorm, secHash, regDate, active);
            default          -> new Member(id, huId, hash, name, email, phone, addr, building, dorm, secHash, regDate, active);
        };
    }

    /** Sign In using Haramaya University ID (e.g. 1201/17) OR Haramaya email. */
    public static User login(String idOrEmail, String password) throws SQLException, InvalidInputException {
        String clean = SecurityUtil.validateNotBlank(idOrEmail, "University ID or Email");
        SecurityUtil.validateNotBlank(password, "Password");

        // Validate that login input is either valid HU ID format or valid Haramaya email
        if (!SecurityUtil.isValidUniversityIdQuiet(clean) && !SecurityUtil.isValidHaramayaEmailQuiet(clean)) {
            throw new InvalidInputException(
                    "Enter a valid University ID (example: 1001/17) OR a Haramaya email (@haramaya.edu.et).");
        }

        String sql = "SELECT * FROM users WHERE university_id = ? OR LOWER(email) = LOWER(?)";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, clean);
            ps.setString(2, clean);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new InvalidInputException("No account found with that ID or email.");
                User user = mapUser(rs);
                if (!SecurityUtil.verifyPassword(password, user.getPasswordHash())) {
                    throw new InvalidInputException("Incorrect password.");
                }
                if (!user.isActive()) {
                    throw new InvalidInputException("This account is deactivated. Contact the Administrator.");
                }
                return user;
            }
        }
    }

    /** Registers a new account (MEMBER, LIBRARIAN, etc.) with full validation & uniqueness checks. */
    public static User registerUser(String universityId, String password, String confirmPass,
                                    String fullName, String email, String phone, String address,
                                    String buildingName, String dormNumber, User.Role role)
            throws SQLException, InvalidInputException {

        universityId = SecurityUtil.validateUniversityId(universityId);
        fullName     = SecurityUtil.validateNameNoDigits(fullName, "Full Name");
        email        = SecurityUtil.validateHaramayaEmail(email);
        phone        = SecurityUtil.validatePhone(phone);
        address      = SecurityUtil.validateNotBlank(address, "Address / Campus");
        SecurityUtil.validateBuildingAndDorm(buildingName, dormNumber);
        SecurityUtil.validatePassword(password);
        if (!password.equals(confirmPass)) {
            throw new InvalidInputException("Password", "Passwords do not match.");
        }

        if (existsUniversityId(universityId, null)) {
            throw new InvalidInputException("University ID", "University ID '" + universityId + "' is already registered.");
        }
        if (existsEmail(email, null)) {
            throw new InvalidInputException("Email", "Email '" + email + "' is already registered.");
        }

        String sql = "INSERT INTO users (university_id, password_hash, role, full_name, email, phone, address, " +
                "building_name, dorm_number, security_answer_hash, registration_date, is_active) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURDATE(), 1)";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, universityId);
            ps.setString(2, SecurityUtil.hashPassword(password));
            ps.setString(3, role.name());
            ps.setString(4, fullName);
            ps.setString(5, email);
            ps.setString(6, phone);
            ps.setString(7, address);
            ps.setString(8, buildingName.trim());
            ps.setString(9, dormNumber.trim());
            ps.setString(10, SecurityUtil.hashSecurityBuildingDorm(buildingName, dormNumber));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int newId = keys.next() ? keys.getInt(1) : 0;
                return findUserById(newId);
            }
        }
    }

    public static User findUserByIdOrEmail(String idOrEmail) throws SQLException, InvalidInputException {
        String clean = SecurityUtil.validateNotBlank(idOrEmail, "University ID or Email");
        String sql = "SELECT * FROM users WHERE university_id = ? OR LOWER(email) = LOWER(?)";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, clean);
            ps.setString(2, clean);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new InvalidInputException("No account found with that ID or email.");
                return mapUser(rs);
            }
        }
    }

    public static User findUserById(int userId) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM users WHERE user_id = ?")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        }
    }

    /**
     * Password recovery verifying Building Name AND Dorm Number.
     * Rejects reusing the old password and verifies the DB row actually updated.
     */
    public static void resetPasswordByBuildingDorm(int userId, String building, String dorm,
                                                   String newPass, String confirmPass)
            throws SQLException, InvalidInputException {
        SecurityUtil.validateBuildingAndDorm(building, dorm);
        SecurityUtil.validatePassword(newPass);
        if (!newPass.equals(confirmPass)) {
            throw new InvalidInputException("Password", "New passwords do not match.");
        }
        User user = findUserById(userId);
        if (user == null) throw new InvalidInputException("Account not found.");
        if (!SecurityUtil.verifyBuildingDorm(building, dorm, user.getSecurityAnswerHash())) {
            throw new InvalidInputException("Building name or dorm number does not match our records!");
        }
        // IMPORTANT FIX: Force the user to actually change away from the old password
        if (SecurityUtil.verifyPassword(newPass, user.getPasswordHash())) {
            throw new InvalidInputException("New Password",
                    "New password cannot be the same as your old password! Please choose a different password.");
        }
        updatePassword(userId, newPass);
        logActivity(userId, "PASSWORD_RESET", "Reset forgotten password via Building+Dorm verification for " + user.getUniversityId());
    }

    public static void updatePassword(int userId, String newPlainPassword) throws SQLException {
        String newHash = SecurityUtil.hashPassword(newPlainPassword);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET password_hash = ? WHERE user_id = ?")) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Password update failed: user account (ID " + userId + ") not found in database.");
            }
        }
    }

    public static void updateUserProfile(User u, String fullName, String email, String phone,
                                         String address, String building, String dorm, boolean active)
            throws SQLException, InvalidInputException {
        fullName = SecurityUtil.validateNameNoDigits(fullName, "Full Name");
        email    = SecurityUtil.validateHaramayaEmail(email);
        phone    = SecurityUtil.validatePhone(phone);
        address  = SecurityUtil.validateNotBlank(address, "Address");
        building = SecurityUtil.validateBuildingName(building);
        dorm     = SecurityUtil.validateDormNumber(dorm);
        if (existsEmail(email, u.getUserId())) {
            throw new InvalidInputException("Email", "Email is already used by another account.");
        }
        String newSecHash = SecurityUtil.hashSecurityBuildingDorm(building, dorm);
        String sql = "UPDATE users SET full_name=?, email=?, phone=?, address=?, " +
                "building_name=?, dorm_number=?, security_answer_hash=?, is_active=? WHERE user_id=?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, fullName);
            ps.setString(2, email);
            ps.setString(3, phone);
            ps.setString(4, address);
            ps.setString(5, building);
            ps.setString(6, dorm);
            ps.setString(7, newSecHash);
            ps.setBoolean(8, active);
            ps.setInt(9, u.getUserId());
            ps.executeUpdate();
        }
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setAddress(address);
        u.setBuildingName(building);
        u.setDormNumber(dorm);
        u.setSecurityAnswerHash(newSecHash);
        u.setActive(active);
    }

    public static List<User> getUsersByRole(User.Role role, String search) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM users WHERE role = ?");
        boolean hasSearch = search != null && !search.trim().isEmpty();
        if (hasSearch) {
            sql.append(" AND (university_id LIKE ? OR full_name LIKE ? OR email LIKE ? OR phone LIKE ?)");
        }
        sql.append(" ORDER BY university_id ASC");
        List<User> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            ps.setString(1, role.name());
            if (hasSearch) {
                String like = "%" + search.trim() + "%";
                for (int i = 2; i <= 5; i++) ps.setString(i, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapUser(rs));
            }
        }
        return list;
    }

    public static void deleteUserById(int userId, User actor) throws SQLException, InvalidInputException {
        if (actor == null || !actor.canDeleteRecords()) {
            throw new InvalidInputException("Permission Denied", "Only Administrators can permanently delete user accounts.");
        }
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE user_id = ? AND role <> 'ADMIN'")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
        logActivity(actor.getUserId(), "USER_DELETED", "Deleted user_id=" + userId);
    }

    private static boolean existsUniversityId(String huId, Integer excludeId) throws SQLException {
        String sql = excludeId == null
                ? "SELECT 1 FROM users WHERE university_id = ?"
                : "SELECT 1 FROM users WHERE university_id = ? AND user_id <> ?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, huId);
            if (excludeId != null) ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    private static boolean existsEmail(String email, Integer excludeId) throws SQLException {
        String sql = excludeId == null
                ? "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?)"
                : "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?) AND user_id <> ?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            if (excludeId != null) ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    // -----------------------------------------------------------------
    // 4. BOOK MANAGEMENT (CRUD + Search + Cover Image LONGBLOB)
    // -----------------------------------------------------------------

    private static Book mapBook(ResultSet rs, boolean includeBlob) throws SQLException {
        byte[] cover = includeBlob ? rs.getBytes("cover_image") : null;
        return new Book(
                rs.getInt("book_id"), rs.getString("book_code"), rs.getString("isbn"),
                rs.getString("title"), rs.getString("author"), rs.getString("publisher"),
                rs.getString("category"), rs.getInt("pub_year"),
                rs.getInt("total_copies"), rs.getInt("available_copies"),
                rs.getString("description"), cover, rs.getString("cover_filename")
        );
    }

    public static List<Book> searchBooks(String term, String field, boolean availableOnly) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT book_id, book_code, isbn, title, author, publisher, category, pub_year, " +
                        "total_copies, available_copies, description, cover_filename FROM books WHERE 1=1");
        List<String> params = new ArrayList<>();
        if (availableOnly) sql.append(" AND available_copies > 0");
        String clean = term == null ? "" : term.trim();
        if (!clean.isEmpty()) {
            String like = "%" + clean + "%";
            switch (field == null ? "All Fields" : field) {
                case "Title"    -> { sql.append(" AND title LIKE ?"); params.add(like); }
                case "Author"   -> { sql.append(" AND author LIKE ?"); params.add(like); }
                case "Category" -> { sql.append(" AND category LIKE ?"); params.add(like); }
                case "Book ID"  -> { sql.append(" AND book_code LIKE ?"); params.add(like); }
                case "ISBN"     -> { sql.append(" AND isbn LIKE ?"); params.add(like); }
                default -> {
                    sql.append(" AND (book_code LIKE ? OR title LIKE ? OR author LIKE ? OR category LIKE ? OR isbn LIKE ?)");
                    for (int i = 0; i < 5; i++) params.add(like);
                }
            }
        }
        sql.append(" ORDER BY title ASC");
        List<Book> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setString(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapBook(rs, false));
            }
        }
        return list;
    }

    public static Book getBookById(int bookId) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM books WHERE book_id = ?")) {
            ps.setInt(1, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapBook(rs, true) : null;
            }
        }
    }

    public static String insertBook(Book b) throws SQLException, InvalidInputException {
        validateBook(b);
        String code = generateNextCode("books", "book_code", "B", 3);
        String sql = "INSERT INTO books (book_code, isbn, title, author, publisher, category, pub_year, " +
                "total_copies, available_copies, description, cover_image, cover_filename) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            setNullableString(ps, 2, b.getIsbn());
            ps.setString(3, b.getTitle());
            ps.setString(4, b.getAuthor());
            ps.setString(5, b.getPublisher());
            ps.setString(6, b.getCategory());
            ps.setInt(7, b.getYear());
            ps.setInt(8, b.getTotalCopies());
            ps.setInt(9, b.getAvailableCopies());
            ps.setString(10, b.getDescription());
            if (b.getCoverImage() != null && b.getCoverImage().length > 0) {
                ps.setBytes(11, b.getCoverImage());
                ps.setString(12, b.getCoverFilename());
            } else {
                ps.setNull(11, Types.LONGVARBINARY);
                ps.setNull(12, Types.VARCHAR);
            }
            ps.executeUpdate();
            return code;
        }
    }

    public static void updateBook(Book b) throws SQLException, InvalidInputException {
        validateBook(b);
        boolean hasNewImage = b.getCoverImage() != null && b.getCoverImage().length > 0;
        String sql = hasNewImage
                ? "UPDATE books SET isbn=?, title=?, author=?, publisher=?, category=?, pub_year=?, " +
                "total_copies=?, available_copies=?, description=?, cover_image=?, cover_filename=? WHERE book_id=?"
                : "UPDATE books SET isbn=?, title=?, author=?, publisher=?, category=?, pub_year=?, " +
                "total_copies=?, available_copies=?, description=? WHERE book_id=?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            setNullableString(ps, 1, b.getIsbn());
            ps.setString(2, b.getTitle());
            ps.setString(3, b.getAuthor());
            ps.setString(4, b.getPublisher());
            ps.setString(5, b.getCategory());
            ps.setInt(6, b.getYear());
            ps.setInt(7, b.getTotalCopies());
            ps.setInt(8, b.getAvailableCopies());
            ps.setString(9, b.getDescription());
            if (hasNewImage) {
                ps.setBytes(10, b.getCoverImage());
                ps.setString(11, b.getCoverFilename());
                ps.setInt(12, b.getBookId());
            } else {
                ps.setInt(10, b.getBookId());
            }
            ps.executeUpdate();
        }
    }

    public static void deleteBook(int bookId, User actor) throws SQLException, InvalidInputException {
        if (actor == null || !actor.canDeleteRecords()) {
            throw new InvalidInputException("Permission Denied", "Only Administrators can permanently delete books.");
        }
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM books WHERE book_id = ?")) {
            ps.setInt(1, bookId);
            ps.executeUpdate();
        }
        logActivity(actor.getUserId(), "BOOK_DELETED", "Deleted book_id=" + bookId);
    }

    private static void validateBook(Book b) throws InvalidInputException {
        b.setTitle(SecurityUtil.validateNotOnlyNumbers(b.getTitle(), "Book Title"));
        b.setAuthor(SecurityUtil.validateNameNoDigits(b.getAuthor(), "Author Name"));
        b.setCategory(SecurityUtil.validateNameNoDigits(b.getCategory(), "Category"));
        b.setPublisher(SecurityUtil.validateNotOnlyNumbers(b.getPublisher(), "Publisher"));
        if (b.getYear() < 1000 || b.getYear() > 2100) {
            throw new InvalidInputException("Year", "Publication year must be between 1000 and 2100.");
        }
        if (b.getTotalCopies() < 0 || b.getAvailableCopies() < 0) {
            throw new InvalidInputException("Copies", "Copy counts cannot be negative.");
        }
        if (b.getAvailableCopies() > b.getTotalCopies()) {
            throw new InvalidInputException("Copies", "Available copies cannot exceed total copies.");
        }
    }

    // -----------------------------------------------------------------
    // 5. BORROW & RETURN (Atomic Transactions + 2-Step Approval Workflow)
    // -----------------------------------------------------------------

    private static final String BORROW_SELECT =
            "SELECT br.*, u.university_id, u.full_name, b.book_code, b.title, " +
                    "COALESCE(f.amount, 0) AS fine_amount, ap.full_name AS approved_by_name " +
                    "FROM borrow_records br JOIN users u ON br.user_id = u.user_id " +
                    "JOIN books b ON br.book_id = b.book_id " +
                    "LEFT JOIN fines f ON br.record_id = f.record_id " +
                    "LEFT JOIN users ap ON br.approved_by = ap.user_id ";

    public static List<BorrowRecord> getBorrowRecords(String statusFilter, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(BORROW_SELECT).append("WHERE 1=1");
        List<String> params = new ArrayList<>();
        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append(" AND br.status = ?");
            params.add(statusFilter.toUpperCase());
        }
        if (search != null && !search.trim().isEmpty()) {
            String like = "%" + search.trim() + "%";
            sql.append(" AND (br.record_code LIKE ? OR u.university_id LIKE ? OR u.full_name LIKE ? OR b.book_code LIKE ? OR b.title LIKE ?)");
            for (int i = 0; i < 5; i++) params.add(like);
        }
        sql.append(" ORDER BY FIELD(br.status, 'RETURN_PENDING', 'OVERDUE', 'ACTIVE', 'RETURNED'), br.borrow_date DESC, br.record_id DESC");
        List<BorrowRecord> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setString(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapBorrow(rs));
            }
        }
        return list;
    }

    public static List<BorrowRecord> getBorrowRecordsByUser(int userId) throws SQLException {
        List<BorrowRecord> list = new ArrayList<>();
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(BORROW_SELECT + "WHERE br.user_id = ? ORDER BY FIELD(br.status, 'RETURN_PENDING', 'OVERDUE', 'ACTIVE', 'RETURNED'), br.borrow_date DESC")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapBorrow(rs));
            }
        }
        return list;
    }

    private static BorrowRecord mapBorrow(ResultSet rs) throws SQLException {
        BorrowRecord r = new BorrowRecord();
        r.setRecordId(rs.getInt("record_id"));
        r.setRecordCode(rs.getString("record_code"));
        r.setUserId(rs.getInt("user_id"));
        r.setUniversityId(rs.getString("university_id"));
        r.setMemberName(rs.getString("full_name"));
        r.setBookId(rs.getInt("book_id"));
        r.setBookCode(rs.getString("book_code"));
        r.setBookTitle(rs.getString("title"));
        r.setBorrowDate(rs.getDate("borrow_date").toLocalDate());
        r.setDueDate(rs.getDate("due_date").toLocalDate());
        java.sql.Date rd = rs.getDate("return_date");
        r.setReturnDate(rd != null ? rd.toLocalDate() : null);
        Timestamp reqTs = rs.getTimestamp("return_requested_at");
        r.setReturnRequestedAt(reqTs != null ? reqTs.toLocalDateTime() : null);
        int apId = rs.getInt("approved_by");
        r.setApprovedBy(rs.wasNull() ? null : apId);
        r.setApprovedByName(rs.getString("approved_by_name"));
        Timestamp apTs = rs.getTimestamp("approved_at");
        r.setApprovedAt(apTs != null ? apTs.toLocalDateTime() : null);
        r.setStatus(BorrowRecord.Status.valueOf(rs.getString("status")));
        r.setNotes(rs.getString("notes"));
        r.setFineAmount(rs.getDouble("fine_amount"));
        return r;
    }

    /**
     * DATABASE TRANSACTION: Atomically borrows a book.
     * Also protects READY reservations so another student cannot steal a reserved copy!
     */
    public static String borrowBook(int userId, int bookId, String notes) throws SQLException, InvalidInputException {
        return borrowBook(userId, bookId, notes, userId);
    }

    public static String borrowBook(int userId, int bookId, String notes, int actorUserId) throws SQLException, InvalidInputException {
        int maxBooks = getMaxBorrowBooks();
        int loanDays = getLoanDays();

        try (Connection c = getConnection()) {
            c.setAutoCommit(false); // START TRANSACTION
            try {
                try (PreparedStatement ps = c.prepareStatement("SELECT is_active FROM users WHERE user_id = ? FOR UPDATE")) {
                    ps.setInt(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Student account not found.");
                        if (!rs.getBoolean("is_active")) throw new InvalidInputException("This account is deactivated.");
                    }
                }
                // Count ACTIVE, OVERDUE, AND RETURN_PENDING loans so unapproved returns don't bypass max limit
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM borrow_records WHERE user_id = ? AND status IN ('ACTIVE', 'OVERDUE', 'RETURN_PENDING')")) {
                    ps.setInt(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        if (rs.getInt(1) >= maxBooks) {
                            throw new InvalidInputException("Borrowing limit reached! Maximum active/pending books is " + maxBooks + ".");
                        }
                    }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT 1 FROM borrow_records WHERE user_id = ? AND book_id = ? AND status IN ('ACTIVE', 'OVERDUE', 'RETURN_PENDING')")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) throw new InvalidInputException("You already have an active or pending-return loan for this book.");
                    }
                }

                String title;
                int avail;
                try (PreparedStatement ps = c.prepareStatement("SELECT title, available_copies FROM books WHERE book_id = ? FOR UPDATE")) {
                    ps.setInt(1, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Book not found.");
                        title = rs.getString("title");
                        avail = rs.getInt("available_copies");
                    }
                }
                if (avail <= 0) {
                    throw new InvalidInputException("No available copies of '" + title + "'. You can reserve it instead.");
                }

                // CONCURRENCY & QUEUE PROTECTION: Do not let another student steal a copy held READY for someone else
                int otherReadyCount = 0;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM reservations WHERE book_id = ? AND status = 'READY' AND user_id <> ? FOR UPDATE")) {
                    ps.setInt(1, bookId);
                    ps.setInt(2, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) otherReadyCount = rs.getInt(1);
                    }
                }
                if (avail - otherReadyCount <= 0) {
                    throw new InvalidInputException(
                            "All available copies of '" + title + "' are currently HELD for students ahead in the reservation queue.\n" +
                                    "Please place a reservation so you receive the next returned copy in order!");
                }

                try (PreparedStatement ps = c.prepareStatement("UPDATE books SET available_copies = available_copies - 1 WHERE book_id = ?")) {
                    ps.setInt(1, bookId);
                    ps.executeUpdate();
                }

                String code = generateNextCode(c, "borrow_records", "record_code", "BR", 4);
                LocalDate today = LocalDate.now();
                LocalDate due = today.plusDays(loanDays);
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO borrow_records (record_code, user_id, book_id, borrow_date, due_date, return_date, status, notes) " +
                                "VALUES (?, ?, ?, ?, ?, NULL, 'ACTIVE', ?)")) {
                    ps.setString(1, code);
                    ps.setInt(2, userId);
                    ps.setInt(3, bookId);
                    ps.setDate(4, java.sql.Date.valueOf(today));
                    ps.setDate(5, java.sql.Date.valueOf(due));
                    ps.setString(6, notes != null && !notes.isBlank() ? notes.trim() : loanDays + "-day loan");
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE reservations SET status = 'FULFILLED', expires_at = NULL WHERE user_id = ? AND book_id = ? AND status IN ('PENDING', 'READY')")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    ps.executeUpdate();
                }

                logActivity(c, actorUserId, "BOOK_BORROWED", code + " | user_id=" + userId + " borrowed '" + title + "' (due " + due + ")");
                c.commit(); // COMMIT TRANSACTION
                return "Borrowed '" + title + "' (" + code + "). Due date: " + due;
            } catch (Exception ex) {
                c.rollback(); // ROLLBACK on any error
                if (ex instanceof InvalidInputException ie) throw ie;
                if (ex instanceof SQLException se) throw se;
                throw new SQLException(ex);
            }
        }
    }

    /**
     * STEP 1 OF RETURN WORKFLOW (Student):
     * Marks loan as RETURN_PENDING awaiting Librarian/Admin physical inspection & approval.
     * Does NOT increment available_copies, does NOT stop fines, and does NOT promote reservations yet!
     */
    public static String requestReturn(int recordId, int studentUserId) throws SQLException, InvalidInputException {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                String status, recCode, title;
                int ownerId;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT br.user_id, br.status, br.record_code, b.title " +
                                "FROM borrow_records br JOIN books b ON br.book_id = b.book_id WHERE br.record_id = ? FOR UPDATE")) {
                    ps.setInt(1, recordId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Borrow record not found.");
                        ownerId = rs.getInt("user_id");
                        status = rs.getString("status");
                        recCode = rs.getString("record_code");
                        title = rs.getString("title");
                    }
                }
                if (ownerId != studentUserId) {
                    throw new InvalidInputException("You can only request return for your own borrowed books.");
                }
                if ("RETURNED".equalsIgnoreCase(status)) {
                    throw new InvalidInputException("This book has already been returned and approved.");
                }
                if ("RETURN_PENDING".equalsIgnoreCase(status)) {
                    throw new InvalidInputException("Return request is already pending Librarian/Admin approval.");
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE borrow_records SET status = 'RETURN_PENDING', return_requested_at = NOW() WHERE record_id = ?")) {
                    ps.setInt(1, recordId);
                    ps.executeUpdate();
                }
                logActivity(c, studentUserId, "RETURN_REQUESTED", recCode + " | Student requested return of '" + title + "'");
                c.commit();
                return "Return request submitted for '" + title + "' (" + recCode + ").\n\n" +
                        "STATUS: RETURN_PENDING\n" +
                        "Please bring the physical book to the library desk. A Librarian or Admin must inspect and APPROVE " +
                        "the return before it is marked RETURNED, copies are released, and overdue fines stop.";
            } catch (Exception ex) {
                c.rollback();
                if (ex instanceof InvalidInputException ie) throw ie;
                if (ex instanceof SQLException se) throw se;
                throw new SQLException(ex);
            }
        }
    }

    /**
     * STEP 2 OF RETURN WORKFLOW (Librarian or Admin ONLY):
     * Atomically approves return of the physical book, records approved_by, increments available_copies,
     * finalizes any overdue fine, and promotes the oldest PENDING reservation to READY with hold expiry.
     */
    public static String approveReturn(int recordId, User staff) throws SQLException, InvalidInputException {
        if (staff == null || !staff.canApproveReturns()) {
            throw new InvalidInputException("Permission Denied", "Only a Librarian or Administrator can approve book returns.");
        }
        double rate = getFinePerDay();
        String currency = getCurrency();
        int holdHours = getReservationHoldHours();

        try (Connection c = getConnection()) {
            c.setAutoCommit(false); // START TRANSACTION
            try {
                int userId, bookId;
                LocalDate due;
                String status, recCode, title;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT br.user_id, br.book_id, br.due_date, br.status, br.record_code, b.title " +
                                "FROM borrow_records br JOIN books b ON br.book_id = b.book_id WHERE br.record_id = ? FOR UPDATE")) {
                    ps.setInt(1, recordId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Borrow record not found.");
                        userId = rs.getInt("user_id");
                        bookId = rs.getInt("book_id");
                        due = rs.getDate("due_date").toLocalDate();
                        status = rs.getString("status");
                        recCode = rs.getString("record_code");
                        title = rs.getString("title");
                    }
                }
                if ("RETURNED".equalsIgnoreCase(status)) {
                    throw new InvalidInputException("This book return has already been approved.");
                }

                LocalDate today = LocalDate.now();
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE borrow_records SET return_date = ?, status = 'RETURNED', approved_by = ?, approved_at = NOW() WHERE record_id = ?")) {
                    ps.setDate(1, java.sql.Date.valueOf(today));
                    ps.setInt(2, staff.getUserId());
                    ps.setInt(3, recordId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE books SET available_copies = LEAST(total_copies, available_copies + 1) WHERE book_id = ?")) {
                    ps.setInt(1, bookId);
                    ps.executeUpdate();
                }

                long daysLate = Math.max(0, ChronoUnit.DAYS.between(due, today));
                double fineAmt = daysLate * rate;
                if (daysLate > 0) upsertFine(c, recordId, userId, (int) daysLate, rate, fineAmt);

                String readyFor = promoteNextReservation(c, bookId, holdHours);
                logActivity(c, staff.getUserId(), "RETURN_APPROVED",
                        recCode + " | Approved by " + staff.getUniversityId() + " ('" + title + "'" +
                                (daysLate > 0 ? String.format(", fine %.2f %s", fineAmt, currency) : ", on time") + ")");
                c.commit(); // COMMIT TRANSACTION

                String msg = "Return APPROVED for '" + title + "' (" + recCode + ") by " + staff.getFullName() + ".";
                if (daysLate > 0) msg += String.format("\nOverdue by %d day(s). Final Fine: %.2f %s.", daysLate, fineAmt, currency);
                else msg += "\nReturned on time. No fine.";
                if (readyFor != null) msg += "\nNext reservation marked READY (held " + holdHours + "h) for: " + readyFor;
                return msg;
            } catch (Exception ex) {
                c.rollback(); // ROLLBACK on any error
                if (ex instanceof InvalidInputException ie) throw ie;
                if (ex instanceof SQLException se) throw se;
                throw new SQLException(ex);
            }
        }
    }

    /**
     * Rejects a student's RETURN_PENDING request (e.g. physical book was NOT handed in).
     * Reverts status to ACTIVE or OVERDUE based on due_date so loan & fines continue uninterrupted.
     */
    public static String rejectReturn(int recordId, User staff, String reason) throws SQLException, InvalidInputException {
        if (staff == null || !staff.canApproveReturns()) {
            throw new InvalidInputException("Permission Denied", "Only a Librarian or Administrator can reject return requests.");
        }
        String cleanReason = (reason == null || reason.isBlank()) ? "Physical book not received at library desk" : reason.trim();
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                String status, recCode, title;
                LocalDate due;
                String oldNotes;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT br.status, br.due_date, br.record_code, br.notes, b.title " +
                                "FROM borrow_records br JOIN books b ON br.book_id = b.book_id WHERE br.record_id = ? FOR UPDATE")) {
                    ps.setInt(1, recordId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Borrow record not found.");
                        status = rs.getString("status");
                        due = rs.getDate("due_date").toLocalDate();
                        recCode = rs.getString("record_code");
                        oldNotes = rs.getString("notes");
                        title = rs.getString("title");
                    }
                }
                if (!"RETURN_PENDING".equalsIgnoreCase(status)) {
                    throw new InvalidInputException("Only RETURN_PENDING records can be rejected.");
                }
                String restoredStatus = due.isBefore(LocalDate.now()) ? "OVERDUE" : "ACTIVE";
                String newNotes = (oldNotes == null || oldNotes.isBlank() ? "" : oldNotes + " | ") + "Return rejected: " + cleanReason;
                if (newNotes.length() > 250) newNotes = newNotes.substring(0, 250);
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE borrow_records SET status = ?, return_requested_at = NULL, notes = ? WHERE record_id = ?")) {
                    ps.setString(1, restoredStatus);
                    ps.setString(2, newNotes);
                    ps.setInt(3, recordId);
                    ps.executeUpdate();
                }
                logActivity(c, staff.getUserId(), "RETURN_REJECTED", recCode + " | Rejected '" + title + "' -> " + restoredStatus + " (" + cleanReason + ")");
                c.commit();
                return "Return request for '" + title + "' (" + recCode + ") REJECTED.\nStatus reverted to: " + restoredStatus;
            } catch (Exception ex) {
                c.rollback();
                if (ex instanceof InvalidInputException ie) throw ie;
                if (ex instanceof SQLException se) throw se;
                throw new SQLException(ex);
            }
        }
    }

    public static void deleteReturnedRecord(int recordId, User actor) throws SQLException, InvalidInputException {
        if (actor == null || !actor.canDeleteRecords()) {
            throw new InvalidInputException("Permission Denied", "Only Administrators can permanently delete borrow records.");
        }
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM borrow_records WHERE record_id = ? AND status = 'RETURNED'")) {
            ps.setInt(1, recordId);
            ps.executeUpdate();
        }
        logActivity(actor.getUserId(), "RECORD_DELETED", "Deleted returned borrow_record_id=" + recordId);
    }

    // -----------------------------------------------------------------
    // 6. RESERVATIONS & FINES
    // -----------------------------------------------------------------

    private static final String RES_SELECT =
            "SELECT r.*, u.university_id, u.full_name, b.book_code, b.title, b.available_copies, " +
                    "CASE WHEN r.status IN ('PENDING','READY') THEN (" +
                    "  SELECT COUNT(*) FROM reservations r2 " +
                    "  WHERE r2.book_id = r.book_id AND r2.status IN ('PENDING','READY') " +
                    "    AND (r2.reservation_date < r.reservation_date " +
                    "         OR (r2.reservation_date = r.reservation_date AND r2.reservation_id <= r.reservation_id))" +
                    ") ELSE 0 END AS queue_pos " +
                    "FROM reservations r JOIN users u ON r.user_id = u.user_id JOIN books b ON r.book_id = b.book_id ";

    public static List<Reservation> getReservations(String statusFilter, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(RES_SELECT).append("WHERE 1=1");
        List<String> params = new ArrayList<>();
        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append(" AND r.status = ?");
            params.add(statusFilter.toUpperCase());
        }
        if (search != null && !search.trim().isEmpty()) {
            String like = "%" + search.trim() + "%";
            sql.append(" AND (r.reservation_code LIKE ? OR u.university_id LIKE ? OR u.full_name LIKE ? OR b.title LIKE ?)");
            for (int i = 0; i < 4; i++) params.add(like);
        }
        sql.append(" ORDER BY FIELD(r.status, 'READY', 'PENDING', 'FULFILLED', 'EXPIRED', 'CANCELLED'), r.reservation_date ASC, r.reservation_id ASC");
        List<Reservation> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setString(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapReservation(rs));
            }
        }
        return list;
    }

    public static List<Reservation> getReservationsByUser(int userId) throws SQLException {
        String sql = RES_SELECT + "WHERE r.user_id = ? ORDER BY FIELD(r.status, 'READY', 'PENDING', 'FULFILLED', 'EXPIRED', 'CANCELLED'), r.reservation_date DESC, r.reservation_id DESC";
        List<Reservation> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapReservation(rs));
            }
        }
        return list;
    }

    private static Reservation mapReservation(ResultSet rs) throws SQLException {
        Reservation r = new Reservation();
        r.setReservationId(rs.getInt("reservation_id"));
        r.setReservationCode(rs.getString("reservation_code"));
        r.setUserId(rs.getInt("user_id"));
        r.setUniversityId(rs.getString("university_id"));
        r.setMemberName(rs.getString("full_name"));
        r.setBookId(rs.getInt("book_id"));
        r.setBookCode(rs.getString("book_code"));
        r.setBookTitle(rs.getString("title"));
        r.setAvailableCopies(rs.getInt("available_copies"));
        Timestamp ts = rs.getTimestamp("reservation_date");
        r.setReservationDate(ts != null ? ts.toLocalDateTime() : null);
        Timestamp exp = rs.getTimestamp("expires_at");
        r.setExpiresAt(exp != null ? exp.toLocalDateTime() : null);
        r.setQueuePosition(rs.getInt("queue_pos"));
        r.setStatus(Reservation.Status.valueOf(rs.getString("status")));
        return r;
    }

    /**
     * ATOMIC & CONCURRENCY-SAFE RESERVATION QUEUE (FIFO):
     * If two students click "Reserve" on the same book at the exact same time,
     * `SELECT ... FROM books WHERE book_id = ? FOR UPDATE` serializes them so:
     *   - The first transaction gets Queue Position #1 (unique code + earliest timestamp/ID)
     *   - The second transaction gets Queue Position #2 (no race condition, no duplicate code)
     * Also allows reserving when all available copies are already HELD READY for others in the queue!
     */
    public static String reserveBook(int userId, int bookId) throws SQLException, InvalidInputException {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false); // START TRANSACTION
            try {
                String title;
                int avail;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT title, available_copies FROM books WHERE book_id = ? FOR UPDATE")) {
                    ps.setInt(1, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new InvalidInputException("Book not found.");
                        title = rs.getString("title");
                        avail = rs.getInt("available_copies");
                    }
                }

                // Count copies currently held READY for students ahead in the queue
                int readyHolds = 0;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM reservations WHERE book_id = ? AND status = 'READY' FOR UPDATE")) {
                    ps.setInt(1, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) readyHolds = rs.getInt(1);
                    }
                }
                if (avail - readyHolds > 0) {
                    throw new InvalidInputException("'" + title + "' currently has an unreserved available copy! Please borrow it directly.");
                }

                // Cannot reserve a book you already have borrowed/pending return
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT 1 FROM borrow_records WHERE user_id = ? AND book_id = ? AND status IN ('ACTIVE', 'OVERDUE', 'RETURN_PENDING')")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) throw new InvalidInputException("You already have this book borrowed (or pending return approval).");
                    }
                }

                // Cannot place duplicate reservation for the same book
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT 1 FROM reservations WHERE user_id = ? AND book_id = ? AND status IN ('PENDING', 'READY') FOR UPDATE")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) throw new InvalidInputException("You already have an active reservation for this book.");
                    }
                }

                // Compute queue position strictly under the book row lock (FIFO: First-Come, First-Served)
                int aheadCount = 0;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM reservations WHERE book_id = ? AND status IN ('PENDING', 'READY')")) {
                    ps.setInt(1, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) aheadCount = rs.getInt(1);
                    }
                }
                int queuePos = aheadCount + 1;

                String code = generateNextCode(c, "reservations", "reservation_code", "RS", 4);
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO reservations (reservation_code, user_id, book_id, reservation_date, status, notified, expires_at) " +
                                "VALUES (?, ?, ?, NOW(), 'PENDING', 0, NULL)")) {
                    ps.setString(1, code);
                    ps.setInt(2, userId);
                    ps.setInt(3, bookId);
                    ps.executeUpdate();
                }

                logActivity(c, userId, "BOOK_RESERVED", code + " | user_id=" + userId + " reserved '" + title + "' at queue #" + queuePos);
                c.commit(); // COMMIT TRANSACTION

                return "Reserved '" + title + "' (" + code + ").\n" +
                        "Your Queue Position: #" + queuePos + " (First-Come, First-Served).\n" +
                        "When a copy is returned and approved by a Librarian/Admin, you will be marked READY " +
                        "and held for " + getReservationHoldHours() + " hour(s).";
            } catch (Exception ex) {
                c.rollback(); // ROLLBACK on any error
                if (ex instanceof InvalidInputException ie) throw ie;
                if (ex instanceof SQLException se) throw se;
                throw new SQLException(ex);
            }
        }
    }

    public static void updateReservationStatus(int resId, Reservation.Status status) throws SQLException {
        int holdHours = getReservationHoldHours();
        String sql = (status == Reservation.Status.READY)
                ? "UPDATE reservations SET status = 'READY', notified = 1, expires_at = DATE_ADD(NOW(), INTERVAL ? HOUR) WHERE reservation_id = ?"
                : "UPDATE reservations SET status = ?, expires_at = NULL WHERE reservation_id = ?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (status == Reservation.Status.READY) {
                ps.setInt(1, holdHours);
                ps.setInt(2, resId);
            } else {
                ps.setString(1, status.name());
                ps.setInt(2, resId);
            }
            ps.executeUpdate();
        }
    }

    public static void deleteReservation(int resId, User actor) throws SQLException, InvalidInputException {
        if (actor == null || !actor.canDeleteRecords()) {
            throw new InvalidInputException("Permission Denied", "Only Administrators can permanently delete reservations.");
        }
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM reservations WHERE reservation_id = ?")) {
            ps.setInt(1, resId);
            ps.executeUpdate();
        }
        logActivity(actor.getUserId(), "RESERVATION_DELETED", "Deleted reservation_id=" + resId);
    }

    public static List<Fine> getFines(String statusFilter, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT f.*, br.record_code, u.university_id, u.full_name, b.title " +
                        "FROM fines f JOIN borrow_records br ON f.record_id = br.record_id " +
                        "JOIN users u ON f.user_id = u.user_id JOIN books b ON br.book_id = b.book_id WHERE 1=1");
        List<String> params = new ArrayList<>();
        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append(" AND f.status = ?");
            params.add(statusFilter.toUpperCase());
        }
        if (search != null && !search.trim().isEmpty()) {
            String like = "%" + search.trim() + "%";
            sql.append(" AND (f.fine_code LIKE ? OR u.university_id LIKE ? OR u.full_name LIKE ? OR b.title LIKE ?)");
            for (int i = 0; i < 4; i++) params.add(like);
        }
        sql.append(" ORDER BY FIELD(f.status, 'UNPAID', 'PAID'), f.assessed_date DESC");
        List<Fine> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setString(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapFine(rs));
            }
        }
        return list;
    }

    public static List<Fine> getFinesByUser(int userId) throws SQLException {
        String sql = "SELECT f.*, br.record_code, u.university_id, u.full_name, b.title " +
                "FROM fines f JOIN borrow_records br ON f.record_id = br.record_id " +
                "JOIN users u ON f.user_id = u.user_id JOIN books b ON br.book_id = b.book_id " +
                "WHERE f.user_id = ? ORDER BY f.assessed_date DESC";
        List<Fine> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapFine(rs));
            }
        }
        return list;
    }

    private static Fine mapFine(ResultSet rs) throws SQLException {
        Fine f = new Fine();
        f.setFineId(rs.getInt("fine_id"));
        f.setFineCode(rs.getString("fine_code"));
        f.setRecordId(rs.getInt("record_id"));
        f.setRecordCode(rs.getString("record_code"));
        f.setUserId(rs.getInt("user_id"));
        f.setUniversityId(rs.getString("university_id"));
        f.setMemberName(rs.getString("full_name"));
        f.setBookTitle(rs.getString("title"));
        f.setDaysOverdue(rs.getInt("days_overdue"));
        f.setRatePerDay(rs.getDouble("rate_per_day"));
        f.setAmount(rs.getDouble("amount"));
        f.setStatus(Fine.Status.valueOf(rs.getString("status")));
        java.sql.Date ad = rs.getDate("assessed_date");
        java.sql.Date pd = rs.getDate("paid_date");
        f.setAssessedDate(ad != null ? ad.toLocalDate() : null);
        f.setPaidDate(pd != null ? pd.toLocalDate() : null);
        return f;
    }

    public static void markFinePaid(int fineId, User staff) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE fines SET status = 'PAID', paid_date = CURDATE() WHERE fine_id = ?")) {
            ps.setInt(1, fineId);
            ps.executeUpdate();
        }
        if (staff != null) logActivity(staff.getUserId(), "FINE_PAID", "Marked fine_id=" + fineId + " as PAID");
    }

    /**
     * Called by background OverdueChecker thread to:
     *   1. Auto-flag ACTIVE loans past due_date as OVERDUE
     *   2. Recalculate late fines for BOTH OVERDUE AND RETURN_PENDING loans not yet approved!
     *   3. Auto-expire unclaimed READY reservations and promote the next student in FIFO queue!
     */
    public static int refreshOverdueAndFines() throws SQLException {
        double rate = getFinePerDay();
        int holdHours = getReservationHoldHours();
        int flagged = 0;
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE borrow_records SET status = 'OVERDUE' WHERE status = 'ACTIVE' AND return_date IS NULL AND due_date < CURDATE()")) {
                    flagged = ps.executeUpdate();
                }
                // Keep calculating fines even if status = RETURN_PENDING until Librarian/Admin approves!
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT record_id, user_id, DATEDIFF(CURDATE(), due_date) AS days_late " +
                                "FROM borrow_records WHERE status IN ('OVERDUE', 'RETURN_PENDING') AND return_date IS NULL AND due_date < CURDATE()");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int d = rs.getInt("days_late");
                        if (d > 0) upsertFine(c, rs.getInt("record_id"), rs.getInt("user_id"), d, rate, d * rate);
                    }
                }
                expireReadyReservations(c, holdHours);
                c.commit();
                return flagged;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    // -----------------------------------------------------------------
    // 7. AUDIT LOG (Admin-Only Visibility)
    // -----------------------------------------------------------------

    public static void logActivity(Integer actorUserId, String action, String details) {
        try (Connection c = getConnection()) {
            logActivity(c, actorUserId, action, details);
        } catch (SQLException ignored) {}
    }

    private static void logActivity(Connection c, Integer actorUserId, String action, String details) {
        String sql = "INSERT INTO activity_log (user_id, action_type, details, created_at) VALUES (?, ?, ?, NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (actorUserId == null) ps.setNull(1, Types.INTEGER);
            else ps.setInt(1, actorUserId);
            ps.setString(2, action);
            ps.setString(3, details != null && details.length() > 500 ? details.substring(0, 500) : details);
            ps.executeUpdate();
        } catch (SQLException ignored) {
            // Gracefully ignore if user has not imported updated SQL yet
        }
    }

    public static List<ActivityLog> getActivityLogs(String search) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT a.log_id, COALESCE(CONCAT(u.university_id, ' - ', u.full_name), 'System') AS actor, " +
                        "COALESCE(u.role, 'SYSTEM') AS actor_role, a.action_type, a.details, a.created_at " +
                        "FROM activity_log a LEFT JOIN users u ON a.user_id = u.user_id WHERE 1=1");
        boolean hasSearch = search != null && !search.trim().isEmpty();
        if (hasSearch) {
            sql.append(" AND (a.action_type LIKE ? OR a.details LIKE ? OR u.full_name LIKE ? OR u.university_id LIKE ?)");
        }
        sql.append(" ORDER BY a.created_at DESC, a.log_id DESC LIMIT 200");
        List<ActivityLog> list = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            if (hasSearch) {
                String like = "%" + search.trim() + "%";
                for (int i = 1; i <= 4; i++) ps.setString(i, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    list.add(new ActivityLog(
                            rs.getInt("log_id"),
                            rs.getString("actor"),
                            rs.getString("actor_role"),
                            rs.getString("action_type"),
                            rs.getString("details"),
                            ts != null ? ts.toLocalDateTime().toString().replace('T', ' ') : ""
                    ));
                }
            }
        }
        return list;
    }

    // -----------------------------------------------------------------
    // 8. DASHBOARD KPIs & ALL 6 REPORTS
    // -----------------------------------------------------------------

    public static DashboardStats getDashboardStats() throws SQLException {
        int titles = queryInt("SELECT COUNT(*) FROM books");
        int totalCopies = queryInt("SELECT COALESCE(SUM(total_copies), 0) FROM books");
        int availCopies = queryInt("SELECT COALESCE(SUM(available_copies), 0) FROM books");
        int members = queryInt("SELECT COUNT(*) FROM users WHERE role = 'MEMBER'");
        int librarians = queryInt("SELECT COUNT(*) FROM users WHERE role = 'LIBRARIAN'");
        int activeBorrows = queryInt("SELECT COUNT(*) FROM borrow_records WHERE status IN ('ACTIVE', 'OVERDUE', 'RETURN_PENDING')");
        int overdue = queryInt("SELECT COUNT(*) FROM borrow_records WHERE status = 'OVERDUE'");
        int pendingReturns = queryInt("SELECT COUNT(*) FROM borrow_records WHERE status = 'RETURN_PENDING'");
        int reservations = queryInt("SELECT COUNT(*) FROM reservations WHERE status IN ('PENDING', 'READY')");
        double unpaid = queryDouble("SELECT COALESCE(SUM(amount), 0) FROM fines WHERE status = 'UNPAID'");
        return new DashboardStats(titles, totalCopies, availCopies, members, librarians, activeBorrows, overdue, pendingReturns, reservations, unpaid);
    }

    public static ReportData generateReport(String type) throws SQLException {
        return switch (type) {
            case "Borrowed Books" -> runReport("Currently Borrowed Books Report",
                    new String[]{"Record ID", "HU ID", "Student", "Book ID", "Title", "Borrow Date", "Due Date", "Status"},
                    "SELECT br.record_code, u.university_id, u.full_name, b.book_code, b.title, br.borrow_date, br.due_date, br.status " +
                            "FROM borrow_records br JOIN users u ON br.user_id=u.user_id JOIN books b ON br.book_id=b.book_id " +
                            "WHERE br.status IN ('ACTIVE','OVERDUE','RETURN_PENDING') ORDER BY br.due_date ASC");
            case "Returned Books" -> runReport("Returned Books Report",
                    new String[]{"Record ID", "HU ID", "Student", "Book ID", "Title", "Borrow Date", "Due Date", "Return Date", "Approved By", "Fine (ETB)"},
                    "SELECT br.record_code, u.university_id, u.full_name, b.book_code, b.title, br.borrow_date, br.due_date, br.return_date, COALESCE(ap.full_name,'Staff'), COALESCE(f.amount,0) " +
                            "FROM borrow_records br JOIN users u ON br.user_id=u.user_id JOIN books b ON br.book_id=b.book_id " +
                            "LEFT JOIN users ap ON br.approved_by=ap.user_id " +
                            "LEFT JOIN fines f ON br.record_id=f.record_id WHERE br.status='RETURNED' ORDER BY br.return_date DESC");
            case "Overdue Books" -> runReport("Overdue Books Report",
                    new String[]{"Record ID", "HU ID", "Student", "Phone", "Book ID", "Title", "Due Date", "Days Late", "Fine (ETB)"},
                    "SELECT br.record_code, u.university_id, u.full_name, u.phone, b.book_code, b.title, br.due_date, DATEDIFF(CURDATE(),br.due_date), COALESCE(f.amount,0) " +
                            "FROM borrow_records br JOIN users u ON br.user_id=u.user_id JOIN books b ON br.book_id=b.book_id " +
                            "LEFT JOIN fines f ON br.record_id=f.record_id WHERE br.status='OVERDUE' ORDER BY br.due_date ASC");
            case "Reservations" -> runReport("Reservations Report",
                    new String[]{"Res ID", "HU ID", "Student", "Book ID", "Title", "Reserved At", "Available", "Hold Until", "Status"},
                    "SELECT r.reservation_code, u.university_id, u.full_name, b.book_code, b.title, r.reservation_date, b.available_copies, COALESCE(CAST(r.expires_at AS CHAR),'-'), r.status " +
                            "FROM reservations r JOIN users u ON r.user_id=u.user_id JOIN books b ON r.book_id=b.book_id ORDER BY r.reservation_date DESC");
            case "Fines" -> runReport("Late-Return Fines Report",
                    new String[]{"Fine ID", "Record ID", "HU ID", "Student", "Book", "Days Late", "Rate", "Amount (ETB)", "Status", "Paid Date"},
                    "SELECT f.fine_code, br.record_code, u.university_id, u.full_name, b.title, f.days_overdue, f.rate_per_day, f.amount, f.status, COALESCE(CAST(f.paid_date AS CHAR),'-') " +
                            "FROM fines f JOIN borrow_records br ON f.record_id=br.record_id JOIN users u ON f.user_id=u.user_id JOIN books b ON br.book_id=b.book_id ORDER BY f.status ASC, f.assessed_date DESC");
            default -> runReport("Available Books Report",
                    new String[]{"Book ID", "Title", "Author", "Category", "Publisher", "Year", "ISBN", "Available", "Total"},
                    "SELECT book_code, title, author, category, publisher, pub_year, COALESCE(isbn,'-'), available_copies, total_copies " +
                            "FROM books WHERE available_copies > 0 ORDER BY category, title");
        };
    }

    private static ReportData runReport(String title, String[] cols, String sql) throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Object[] row = new Object[cols.length];
                for (int i = 0; i < cols.length; i++) {
                    Object v = rs.getObject(i + 1);
                    row[i] = v == null ? "-" : v.toString();
                }
                rows.add(row);
            }
        }
        return new ReportData(title, cols, rows, "Total records: " + rows.size());
    }

    // -----------------------------------------------------------------
    // INTERNAL SQL HELPERS
    // -----------------------------------------------------------------

    private static void upsertFine(Connection c, int recId, int userId, int days, double rate, double amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT fine_id, status FROM fines WHERE record_id = ?")) {
            ps.setInt(1, recId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if ("UNPAID".equalsIgnoreCase(rs.getString("status"))) {
                        try (PreparedStatement upd = c.prepareStatement(
                                "UPDATE fines SET days_overdue=?, rate_per_day=?, amount=?, assessed_date=CURDATE() WHERE fine_id=?")) {
                            upd.setInt(1, days);
                            upd.setDouble(2, rate);
                            upd.setDouble(3, amount);
                            upd.setInt(4, rs.getInt("fine_id"));
                            upd.executeUpdate();
                        }
                    }
                    return;
                }
            }
        }
        String code = generateNextCode(c, "fines", "fine_code", "FN", 4);
        try (PreparedStatement ins = c.prepareStatement(
                "INSERT INTO fines (fine_code, record_id, user_id, days_overdue, rate_per_day, amount, status, assessed_date) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'UNPAID', CURDATE())")) {
            ins.setString(1, code);
            ins.setInt(2, recId);
            ins.setInt(3, userId);
            ins.setInt(4, days);
            ins.setDouble(5, rate);
            ins.setDouble(6, amount);
            ins.executeUpdate();
        }
    }

    private static String promoteNextReservation(Connection c, int bookId, int holdHours) throws SQLException {
        // Strict FIFO ordering: oldest reservation_date, tie-broken by lowest auto-increment reservation_id
        String sql = "SELECT r.reservation_id, u.full_name FROM reservations r JOIN users u ON r.user_id = u.user_id " +
                "WHERE r.book_id = ? AND r.status = 'PENDING' " +
                "ORDER BY r.reservation_date ASC, r.reservation_id ASC LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    try (PreparedStatement upd = c.prepareStatement(
                            "UPDATE reservations SET status = 'READY', notified = 1, expires_at = DATE_ADD(NOW(), INTERVAL ? HOUR) WHERE reservation_id = ?")) {
                        upd.setInt(1, holdHours);
                        upd.setInt(2, rs.getInt("reservation_id"));
                        upd.executeUpdate();
                    }
                    return rs.getString("full_name");
                }
            }
        }
        return null;
    }

    private static void expireReadyReservations(Connection c, int holdHours) throws SQLException {
        List<Integer> bookIds = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT reservation_id, book_id FROM reservations WHERE status = 'READY' AND expires_at IS NOT NULL AND expires_at < NOW() FOR UPDATE");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int resId = rs.getInt("reservation_id");
                bookIds.add(rs.getInt("book_id"));
                try (PreparedStatement upd = c.prepareStatement("UPDATE reservations SET status = 'EXPIRED', expires_at = NULL WHERE reservation_id = ?")) {
                    upd.setInt(1, resId);
                    upd.executeUpdate();
                }
            }
        }
        for (int bookId : bookIds) {
            promoteNextReservation(c, bookId, holdHours);
        }
    }

    private static String generateNextCode(String table, String col, String prefix, int digits) throws SQLException {
        try (Connection c = getConnection()) { return generateNextCode(c, table, col, prefix, digits); }
    }

    private static String generateNextCode(Connection c, String table, String col, String prefix, int digits) throws SQLException {
        int max = 0;
        try (PreparedStatement ps = c.prepareStatement("SELECT " + col + " FROM " + table);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String num = rs.getString(1).replaceAll("[^0-9]", "");
                if (!num.isEmpty()) {
                    try { max = Math.max(max, Integer.parseInt(num)); } catch (NumberFormatException ignored) {}
                }
            }
        }
        return prefix + String.format("%0" + digits + "d", max + 1);
    }

    private static void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null || val.isBlank()) ps.setNull(idx, Types.VARCHAR);
        else ps.setString(idx, val.trim());
    }

    private static int queryInt(String sql) throws SQLException {
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static double queryDouble(String sql) throws SQLException {
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }
}
