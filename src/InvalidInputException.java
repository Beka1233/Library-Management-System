
/**
 * =====================================================================
 * FILE: InvalidInputException.java
 * PURPOSE:
 *   Custom checked exception used whenever a user enters invalid data
 *   such as a wrong Haramaya University ID format (must be like 1201/17),
 *   a non-Haramaya email (e.g. gmail.com), numbers in an author/person name,
 *   empty building/dorm fields, or invalid book copies/year.
 * CONCEPTS DEMONSTRATED:
 *   - EXCEPTION HANDLING (custom Exception subclass)
 *   - INHERITANCE (extends java.lang.Exception)
 * =====================================================================
 */
public class InvalidInputException extends Exception {

    // Stores which form field caused the error (optional helper for UI messages)
    private final String fieldName;

    public InvalidInputException(String message) {
        super(message);
        this.fieldName = "";
    }

    public InvalidInputException(String fieldName, String message) {
        super(message);
        this.fieldName = fieldName;
    }

    public String getFieldName() {
        return fieldName;
    }
}
