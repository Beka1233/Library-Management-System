

/*
 * =====================================================================
 * FILE: Book.java
 * PURPOSE:
 *   Represents a library book record stored in MySQL.
 *   Extended from our original console OOP project by adding publisher,
 *   ISBN, description, and coverImage bytes (saved as LONGBLOB in MySQL).
 * CONCEPTS DEMONSTRATED:
 *   - OOP INHERITANCE (extends LibraryEntity)
 *   - OOP ENCAPSULATION (private fields accessed via getters/setters)
 *   - OOP POLYMORPHISM (overrides LibraryEntity abstract methods)
 * =====================================================================
 */
public class Book extends LibraryEntity {

    // OOP - ENCAPSULATION: Private fields protect book state
    private int bookId;
    private String bookCode;
    private String isbn;
    private String title;
    private String author;
    private String publisher;
    private String category;
    private int year;
    private int totalCopies;
    private int availableCopies;
    private String description;
    private byte[] coverImage;      // Stored in MySQL LONGBLOB column
    private String coverFilename;

    public Book() {}

    public Book(int bookId, String bookCode, String isbn, String title, String author,
                String publisher, String category, int year, int totalCopies, int availableCopies,
                String description, byte[] coverImage, String coverFilename) {
        this.bookId = bookId;
        this.bookCode = bookCode;
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.publisher = publisher;
        this.category = category;
        this.year = year;
        this.totalCopies = totalCopies;
        this.availableCopies = availableCopies;
        this.description = description;
        this.coverImage = coverImage;
        this.coverFilename = coverFilename;
    }

    // Convenience helper
    public boolean isAvailable() {
        return availableCopies > 0;
    }

    // Getters & Setters (ENCAPSULATION)
    public int getBookId() { return bookId; }
    public void setBookId(int bookId) { this.bookId = bookId; }
    public String getBookCode() { return bookCode; }
    public void setBookCode(String bookCode) { this.bookCode = bookCode; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String isbn) { this.isbn = isbn; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public int getTotalCopies() { return totalCopies; }
    public void setTotalCopies(int totalCopies) { this.totalCopies = totalCopies; }
    public int getAvailableCopies() { return availableCopies; }
    public void setAvailableCopies(int availableCopies) { this.availableCopies = availableCopies; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public byte[] getCoverImage() { return coverImage; }
    public void setCoverImage(byte[] coverImage) { this.coverImage = coverImage; }
    public String getCoverFilename() { return coverFilename; }
    public void setCoverFilename(String coverFilename) { this.coverFilename = coverFilename; }

    // OOP - POLYMORPHISM: Overriding abstract methods from LibraryEntity
    @Override
    public String getEntityCode() { return bookCode; }

    @Override
    public String getEntityType() { return "Book"; }

    @Override
    public String getDisplaySummary() {
        return bookCode + " - " + title + " by " + author + " (" + availableCopies + "/" + totalCopies + ")";
    }

    @Override
    public Object[] toTableRow() {
        return new Object[]{
                bookCode, title, author, category, publisher, year,
                isbn != null ? isbn : "",
                availableCopies + " / " + totalCopies,
                isAvailable() ? "AVAILABLE" : "UNAVAILABLE"
        };
    }
}
