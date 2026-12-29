
import javax.swing.*;

/*

 * FILE: Main.java
 * PURPOSE:
 *   Entry point of the Haramaya University Library Management System.
 *   Sets the Swing Look & Feel and launches LoginWindow safely on
 *   the Swing Event Dispatch Thread (EDT).
 * CONCEPTS DEMONSTRATED:
 *   - MULTITHREADING (SwingUtilities.invokeLater runs GUI on EDT)

 */
public class Main {
    public static void main(String[] args) {
        UIStyle.applyLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            LoginWindow loginWindow = new LoginWindow();
            loginWindow.setVisible(true);
        });
    }
}

