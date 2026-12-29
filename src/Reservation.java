


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/*
 * =====================================================================
 * FILE: Reservation.java
 * PURPOSE:
 *   Represents a reservation placed by a student when all copies of a
 *   book are currently borrowed. When a copy is returned, the oldest
 *   PENDING reservation is automatically promoted to READY.

 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (extends LibraryEntity)
 *   - OOP ENCAPSULATION (private fields + getters/setters)
 *   - OOP POLYMORPHISM (overrides LibraryEntity abstract methods)
 * =====================================================================
 */
public class Reservation extends LibraryEntity {

    public enum Status { PENDING, READY, FULFILLED, CANCELLED, EXPIRED }

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // OOP - ENCAPSULATION: private fields
    private int reservationId;
    private String reservationCode;
    private int userId;
    private String universityId;
    private String memberName;
    private int bookId;
    private String bookCode;
    private String bookTitle;
    private int availableCopies;
    private LocalDateTime reservationDate;
    private LocalDateTime expiresAt;
    private int queuePosition; // 1 = first in line for this book (FIFO)
    private Status status;

    public int getReservationId() { return reservationId; }
    public void setReservationId(int reservationId) { this.reservationId = reservationId; }
    public String getReservationCode() { return reservationCode; }
    public void setReservationCode(String reservationCode) { this.reservationCode = reservationCode; }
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
    public int getAvailableCopies() { return availableCopies; }
    public void setAvailableCopies(int availableCopies) { this.availableCopies = availableCopies; }
    public LocalDateTime getReservationDate() { return reservationDate; }
    public void setReservationDate(LocalDateTime reservationDate) { this.reservationDate = reservationDate; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public int getQueuePosition() { return queuePosition; }
    public void setQueuePosition(int queuePosition) { this.queuePosition = queuePosition; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    // OOP - POLYMORPHISM: Overriding abstract methods from LibraryEntity
    @Override
    public String getEntityCode() { return reservationCode; }

    @Override
    public String getEntityType() { return "Reservation"; }

    @Override
    public String getDisplaySummary() {
        return reservationCode + " | " + universityId + " " + memberName + " reserved " + bookTitle;
    }

    @Override
    public Object[] toTableRow() {
        String queueLabel = (status == Status.PENDING || status == Status.READY) && queuePosition > 0
                ? "#" + queuePosition : "-";
        String holdUntil = (status == Status.READY && expiresAt != null) ? expiresAt.format(FMT) : "-";
        return new Object[]{
                reservationCode,
                universityId + " - " + memberName,
                bookCode + " - " + bookTitle,
                reservationDate != null ? reservationDate.format(FMT) : "",
                queueLabel,
                availableCopies,
                holdUntil,
                status != null ? status.name() : ""
        };
    }
}
