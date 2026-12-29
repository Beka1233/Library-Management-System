
import java.time.LocalDate;

/**
 * =====================================================================
 * FILE: Member.java
 * PURPOSE:
 *   Represents a Haramaya University Student member.
 *   Extended directly from our original console OOP project Member class.
 *   Students can browse/search books, borrow available copies, reserve
 *   unavailable copies, view their loans/fines, and edit their profile.
 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (Member extends User)
 *   - OOP POLYMORPHISM (overrides permission methods with student-only access)
 * =====================================================================
 */
public class Member extends User {

    public Member(int userId, String universityId, String passwordHash,
                  String fullName, String email, String phone, String address,
                  String buildingName, String dormNumber, String securityAnswerHash,
                  LocalDate registrationDate, boolean active) {
        // Calls parent constructor with Role.MEMBER
        super(userId, universityId, passwordHash, Role.MEMBER,
                fullName, email, phone, address, buildingName, dormNumber,
                securityAnswerHash, registrationDate, active);
    }

    // OOP - POLYMORPHISM: Students can only access student-facing catalog and personal records
    @Override
    public String[] getPermissions() {
        return new String[]{"VIEW_CATALOG", "BORROW_BOOKS", "REQUEST_RETURN", "RESERVE_BOOKS", "VIEW_OWN_RECORDS", "MANAGE_PROFILE"};
    }

    @Override
    public String[] getRoleResponsibilities() {
        return new String[]{
                "Browse & search the library catalog and preview book covers",
                "Borrow available books within the active loan limit set by Admin",
                "Submit return requests (Librarian/Admin must approve receipt of the physical book)",
                "Reserve unavailable books to join the First-Come, First-Served queue",
                "Track due dates, overdue days, reservation queue position, and unpaid fines",
                "Update personal contact info, Building & Dorm recovery details, and password"
        };
    }

    @Override public boolean canManageLibrarians()     { return false; }
    @Override public boolean canManageSystemSettings() { return false; }
    @Override public boolean canDeleteRecords()        { return false; }
    @Override public boolean canViewAuditLog()         { return false; }
    @Override public boolean canManageLibraryData()    { return false; }
    @Override public boolean canApproveReturns()       { return false; }

    @Override
    public String getEntityType() { return "Student"; }
}
