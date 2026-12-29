/**
 * =====================================================================
 * FILE: LibraryEntity.java
 * PURPOSE:
 *   Abstract parent class extended from our original console OOP project.
 *   Every main domain object (User, Book, BorrowRecord, Reservation, Fine)
 *   inherits from LibraryEntity and MUST implement its abstract methods.
 * CONCEPTS DEMONSTRATED:
 *   - OOP ABSTRACTION (abstract class and abstract methods)
 *   - OOP POLYMORPHISM (subclasses override getDisplaySummary & toTableRow)
 * =====================================================================
 */
public abstract class LibraryEntity {

    // Abstract method returning the unique visible ID/code (e.g. "1201/17", "B001")
    public abstract String getEntityCode();

    // Abstract method returning the type label (e.g. "Admin", "Librarian", "Student", "Book")
    public abstract String getEntityType();

    // Abstract method returning a short readable summary for dialogs/messages
    public abstract String getDisplaySummary();

    // Abstract method converting this object into a row array for Swing JTable display
    public abstract Object[] toTableRow();
}

