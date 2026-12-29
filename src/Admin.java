
import java.time.LocalDate;

/*
 * =====================================================================
 * FILE: Admin.java
 * PURPOSE:
 *   Represents the System Administrator role (highest privilege).
 *   ONLY Admin can create/edit/deactivate/delete Librarian accounts
 *   and change library rules stored in MySQL `system_settings`.
 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (Admin extends User)
 *   - OOP POLYMORPHISM (overrides permission methods with full access)
 * =====================================================================
 */
public class Admin extends User {

    public Admin(int userId, String universityId, String passwordHash,
                 String fullName, String email, String phone, String address,
                 String buildingName, String dormNumber, String securityAnswerHash,
                 LocalDate registrationDate, boolean active) {
        // Calls parent constructor with Role.ADMIN
        super(userId, universityId, passwordHash, Role.ADMIN,
                fullName, email, phone, address, buildingName, dormNumber,
                securityAnswerHash, registrationDate, active);
    }

    // OOP - POLYMORPHISM: Admin has full system governance & oversight privileges
    @Override
    public String[] getPermissions() {
        return new String[]{
                "MANAGE_LIBRARIANS", "SYSTEM_SETTINGS", "DELETE_RECORDS", "VIEW_AUDIT_LOG",
                "MANAGE_BOOKS", "MANAGE_MEMBERS", "MANAGE_BORROWS", "APPROVE_RETURNS",
                "MANAGE_RESERVATIONS", "MANAGE_FINES", "VIEW_REPORTS"
        };
    }

    @Override
    public String[] getRoleResponsibilities() {
        return new String[]{
                "Create, edit, activate/deactivate, and delete Librarian accounts",
                "Configure global library policies in MySQL (max books, loan days, fine rate, hold hours)",
                "Permanently delete books, student accounts, returned loan records, or reservations",
                "Monitor the System Audit Log (who approved/rejected returns, changed settings, etc.)",
                "Supervise & perform all Librarian tasks as backup (approve/reject returns, manage fines & reports)"
        };
    }

    @Override public boolean canManageLibrarians()     { return true; }
    @Override public boolean canManageSystemSettings() { return true; }
    @Override public boolean canDeleteRecords()        { return true; }
    @Override public boolean canViewAuditLog()         { return true; }
    @Override public boolean canManageLibraryData()    { return true; }
    @Override public boolean canApproveReturns()       { return true; }

    @Override
    public String getEntityType() { return "Admin"; }
}
