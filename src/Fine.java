
import java.time.LocalDate;

/*
 * =====================================================================
 * FILE: Fine.java
 * PURPOSE:
 *   Represents a late-return fine automatically calculated when a
 *   borrowed book is past its due date. Fine rate is read from the
 *   MySQL `system_settings` table (default 10.00 ETB/day).
 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (extends LibraryEntity)
 *   - OOP ENCAPSULATION (private fields + getters/setters)
 *   - OOP POLYMORPHISM (overrides LibraryEntity abstract methods)
 * =====================================================================
 */
public class Fine extends LibraryEntity {

    public enum Status { UNPAID, PAID }

    // OOP - ENCAPSULATION: private fields
    private int fineId;
    private String fineCode;
    private int recordId;
    private String recordCode;
    private int userId;
    private String universityId;
    private String memberName;
    private String bookTitle;
    private int daysOverdue;
    private double ratePerDay;
    private double amount;
    private Status status;
    private LocalDate assessedDate;
    private LocalDate paidDate;

    public int getFineId() { return fineId; }
    public void setFineId(int fineId) { this.fineId = fineId; }
    public String getFineCode() { return fineCode; }
    public void setFineCode(String fineCode) { this.fineCode = fineCode; }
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
    public String getBookTitle() { return bookTitle; }
    public void setBookTitle(String bookTitle) { this.bookTitle = bookTitle; }
    public int getDaysOverdue() { return daysOverdue; }
    public void setDaysOverdue(int daysOverdue) { this.daysOverdue = daysOverdue; }
    public double getRatePerDay() { return ratePerDay; }
    public void setRatePerDay(double ratePerDay) { this.ratePerDay = ratePerDay; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDate getAssessedDate() { return assessedDate; }
    public void setAssessedDate(LocalDate assessedDate) { this.assessedDate = assessedDate; }
    public LocalDate getPaidDate() { return paidDate; }
    public void setPaidDate(LocalDate paidDate) { this.paidDate = paidDate; }

    // OOP - POLYMORPHISM: Overriding abstract methods from LibraryEntity
    @Override
    public String getEntityCode() { return fineCode; }

    @Override
    public String getEntityType() { return "Fine"; }

    @Override
    public String getDisplaySummary() {
        return fineCode + " | " + universityId + " " + memberName + " - " + String.format("%.2f ETB (%s)", amount, status);
    }

    @Override
    public Object[] toTableRow() {
        return new Object[]{
                fineCode,
                recordCode,
                universityId + " - " + memberName,
                bookTitle != null ? bookTitle : "",
                daysOverdue,
                String.format("%.2f", ratePerDay),
                String.format("%.2f", amount),
                status != null ? status.name() : "",
                assessedDate != null ? assessedDate.toString() : "",
                paidDate != null ? paidDate.toString() : "-"
        };
    }
}
