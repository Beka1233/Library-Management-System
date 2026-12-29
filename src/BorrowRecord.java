import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;


/*
 * =====================================================================
 * FILE: BorrowRecord.java
 * PURPOSE:
 *   Tracks a single book borrowing transaction between a Student/Member
 *   and a Book, including the 2-step Return Approval Workflow:
 *     ACTIVE / OVERDUE -> RETURN_PENDING (student requested return)
 *                      -> RETURNED (Librarian/Admin approved physical book)
 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (extends LibraryEntity)
 *   - OOP ENCAPSULATION (private fields + getters/setters)
 *   - OOP POLYMORPHISM (overrides LibraryEntity abstract methods)
 * =====================================================================
 */
public class BorrowRecord extends LibraryEntity {

    public enum Status { ACTIVE, OVERDUE, RETURN_PENDING, RETURNED }

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // OOP - ENCAPSULATION: private fields
    private int recordId;
    private String recordCode;
    private int userId;
    private String universityId;
    private String memberName;
    private int bookId;
    private String bookCode;
    private String bookTitle;
    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private LocalDateTime returnRequestedAt;
    private Integer approvedBy;
    private String approvedByName;
    private LocalDateTime approvedAt;
    private Status status;
    private String notes;
    private double fineAmount;

    // Calculates how many days past the due date this loan is (0 if not overdue)
    public long getOverdueDays() {
        if (dueDate == null) return 0;
        LocalDate ref = (returnDate != null) ? returnDate : LocalDate.now();
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, ref));
    }

    // Getters & Setters (ENCAPSULATION)
    public int getRecordId() { return recordId; }
    public void setRecordId(int recordId) { this.recordId = recordId; }
    public String getRecordCode() { return recordCode; }
    public void setRecordCode(String recordCode) { this.recordCode = recordCode; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getUniversityId() { return universityId; }
    public void setUniversityId(String universityId) { this.universityId = universityId; }
    public String getMemberName() { return memberName; }
    public void setMemberName(String memberName) { this.memberName = memberName; }
    public int getBookId() { return bookId; }
    public void setBookId(int bookId) { this.bookId = bookId; }
    public String getBookCode() { return bookCode; }
    public void setBookCode(String bookCode) { this.bookCode = bookCode; }
    public String getBookTitle() { return bookTitle; }
    public void setBookTitle(String bookTitle) { this.bookTitle = bookTitle; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public void setBorrowDate(LocalDate borrowDate) { this.borrowDate = borrowDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
    public LocalDateTime getReturnRequestedAt() { return returnRequestedAt; }
    public void setReturnRequestedAt(LocalDateTime returnRequestedAt) { this.returnRequestedAt = returnRequestedAt; }
    public Integer getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Integer approvedBy) { this.approvedBy = approvedBy; }
    public String getApprovedByName() { return approvedByName; }
    public void setApprovedByName(String approvedByName) { this.approvedByName = approvedByName; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public double getFineAmount() { return fineAmount; }
    public void setFineAmount(double fineAmount) { this.fineAmount = fineAmount; }

    // OOP - POLYMORPHISM: Overriding abstract methods from LibraryEntity
    @Override
    public String getEntityCode() { return recordCode; }

    @Override
    public String getEntityType() { return "BorrowRecord"; }

    @Override
    public String getDisplaySummary() {
        return recordCode + " | " + universityId + " " + memberName + " -> " + bookTitle + " (" + status + ")";
    }

    @Override
    public Object[] toTableRow() {
        String approvalCol;
        if (status == Status.RETURNED) {
            approvalCol = approvedByName != null && !approvedByName.isBlank() ? approvedByName : "Staff";
        } else if (status == Status.RETURN_PENDING) {
            approvalCol = returnRequestedAt != null ? "Pending (" + returnRequestedAt.format(DT_FMT) + ")" : "Pending";
        } else {
            approvalCol = "-";
        }
        return new Object[]{
                recordCode,
                universityId + " - " + memberName,
                bookCode + " - " + bookTitle,
                borrowDate != null ? borrowDate.toString() : "",
                dueDate != null ? dueDate.toString() : "",
                returnDate != null ? returnDate.toString() : "-",
                status != null ? status.name() : "",
                approvalCol,
                getOverdueDays(),
                String.format("%.2f", fineAmount)
        };
    }
}

