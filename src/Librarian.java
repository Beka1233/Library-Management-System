import java.time.LocalDate;
/*
 * =====================================================================
 * FILE: Librarian.java
 * PURPOSE:
 *   Represents the Librarian role (distinct from Admin).
 *   A Librarian manages books, student members, borrowing/returning,
 *   reservations, late fines, and reports — but CANNOT manage Librarian
 *   accounts or modify global system settings.

 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (Librarian extends User)
 *   - OOP POLYMORPHISM (overrides permission methods differently from Admin)
 * =====================================================================
 */
public class Librarian extends User {

    public Librarian(int userId, String universityId, String passwordHash,
                     String fullName, String email, String phone, String address,
                     String buildingName, String dormNumber, String securityAnswerHash,
                     LocalDate registrationDate, boolean active) {
        // Calls parent constructor with Role.LIBRARIAN
        super(userId, universityId, passwordHash, Role.LIBRARIAN,
                fullName, email, phone, address, buildingName, dormNumber,
                securityAnswerHash, registrationDate, active);
    }

    // OOP - POLYMORPHISM: Librarian handles daily circulation & catalog operations (NO delete/settings/staff/audit)
    @Override
    public String[] getPermissions() {
        return new String[]{
                "MANAGE_BOOKS", "MANAGE_MEMBERS", "MANAGE_BORROWS",
                "APPROVE_RETURNS", "MANAGE_RESERVATIONS", "MANAGE_FINES", "VIEW_REPORTS"
        };
    }

    @Override
    public String[] getRoleResponsibilities() {
        return new String[]{
                "Add & update library books and cover images (cannot permanently delete books)",
                "Register & edit student accounts and deactivate inactive ones (cannot delete accounts)",
                "Issue books to students at the desk and view full borrowing history",
                "Inspect physical books to APPROVE or REJECT student return requests",
                "Manage the reservation queue (FIFO order), mark READY, fulfill loans, or cancel",
                "Recalculate overdue fines, mark fines PAID, and generate/print/export all 6 reports",
                "RESTRICTED: Cannot manage Librarians, edit System Settings, permanently delete records, or view Audit Log"
        };
    }

    @Override public boolean canManageLibrarians()     { return false; }
    @Override public boolean canManageSystemSettings() { return false; }
    @Override public boolean canDeleteRecords()        { return false; }
    @Override public boolean canViewAuditLog()         { return false; }
    @Override public boolean canManageLibraryData()    { return true; }
    @Override public boolean canApproveReturns()       { return true; }

    @Override
    public String getEntityType() { return "Librarian"; }
}
