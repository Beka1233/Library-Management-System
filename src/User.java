
import java.time.LocalDate;

/*
 * =====================================================================
 * FILE: User.java
 * PURPOSE:
 *   Abstract base class representing ANY user account in the system:
 *   ADMIN, LIBRARIAN, or MEMBER (Haramaya University Student).
 *   Stores shared fields such as University ID (e.g. 1201/17), email,
 *   building name, dorm number, password hash, and active status.
 * CONCEPTS DEMONSTRATED:
 *   - OOP ABSTRACTION (abstract class extending LibraryEntity)
 *   - OOP INHERITANCE (parent of Admin, Librarian, and Member)
 *   - OOP ENCAPSULATION (all fields are private with getters and setters)
 *   - OOP POLYMORPHISM (abstract role methods overridden by each subclass)
 * =====================================================================
 */
public abstract class User extends LibraryEntity {

    // Three distinct Role-Based Access Control (RBAC) roles stored in MySQL
    public enum Role { ADMIN, LIBRARIAN, MEMBER }

    // OOP - ENCAPSULATION: All fields are private so outside classes use getters/setters
    private int userId;
    private String universityId;       // Length 7 with '/', e.g. "1201/17"
    private String passwordHash;       // Salted SHA-256 of the login password (used for Sign In)
    private Role role;
    private String fullName;
    private String email;              // Must be @haramaya.edu.et or @*.haramaya.edu.et
    private String phone;              // Ethiopian format: 09XXXXXXXX (10 digits)
    private String address;
    private String buildingName;       // Security recovery field 1 (must include letters)
    private String dormNumber;         // Security recovery field 2 (digits only)
    private String securityAnswerHash; // Salted SHA-256 of "building|dorm" (used ONLY for Forgot Password)
    private LocalDate registrationDate;
    private boolean active;

    // Constructor called by subclasses (Admin, Librarian, Member) via super(...)
    protected User(int userId, String universityId, String passwordHash, Role role,
                   String fullName, String email, String phone, String address,
                   String buildingName, String dormNumber, String securityAnswerHash,
                   LocalDate registrationDate, boolean active) {
        this.userId = userId;
        this.universityId = universityId;
        this.passwordHash = passwordHash;
        this.role = role;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.buildingName = buildingName;
        this.dormNumber = dormNumber;
        this.securityAnswerHash = securityAnswerHash;
        this.registrationDate = registrationDate;
        this.active = active;
    }

    // OOP - POLYMORPHISM: Each subclass defines its own distinct permissions and role checks
    public abstract String[] getPermissions();
    public abstract String[] getRoleResponsibilities();
    public abstract boolean canManageLibrarians();
    public abstract boolean canManageSystemSettings();
    public abstract boolean canDeleteRecords();
    public abstract boolean canViewAuditLog();
    public abstract boolean canManageLibraryData();
    public abstract boolean canApproveReturns();

    // Helper checks for UI Role-Based Access Control
    public boolean isAdmin()     { return role == Role.ADMIN; }
    public boolean isLibrarian() { return role == Role.LIBRARIAN; }
    public boolean isMember()    { return role == Role.MEMBER; }

    // Getters & Setters (ENCAPSULATION)
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getUniversityId() { return universityId; }
    public void setUniversityId(String universityId) { this.universityId = universityId; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public String getDormNumber() { return dormNumber; }
    public void setDormNumber(String dormNumber) { this.dormNumber = dormNumber; }
    public String getSecurityAnswerHash() { return securityAnswerHash; }
    public void setSecurityAnswerHash(String securityAnswerHash) { this.securityAnswerHash = securityAnswerHash; }
    public LocalDate getRegistrationDate() { return registrationDate; }
    public void setRegistrationDate(LocalDate registrationDate) { this.registrationDate = registrationDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    // OOP - POLYMORPHISM: Overriding abstract methods from LibraryEntity
    @Override
    public String getEntityCode() {
        return universityId;
    }

    @Override
    public String getDisplaySummary() {
        return universityId + " - " + fullName + " (" + getEntityType() + ")";
    }

    @Override
    public Object[] toTableRow() {
        return new Object[]{
                universityId,
                fullName,
                email,
                phone,
                buildingName + " / Dorm " + dormNumber,
                registrationDate != null ? registrationDate.toString() : "",
                active ? "ACTIVE" : "INACTIVE"
        };
    }
}
