import javax.swing.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/*
 * =====================================================================
 * FILE: OverdueChecker.java
 * PURPOSE:
 *   Runs a background daemon thread that automatically checks MySQL for
 *   overdue borrow records, updates their status to OVERDUE, recalculates
 *   late-return fines using the rate stored in `system_settings`, and
 *   updates the status bar on the Swing Event Dispatch Thread (EDT).
 * CONCEPTS DEMONSTRATED:
 *   - MULTITHREADING (ScheduledExecutorService + daemon Thread)
 *   - SWING THREAD SAFETY (SwingUtilities.invokeLater)
 * =====================================================================
 */
public class OverdueChecker {

    private final ScheduledExecutorService scheduler;
    private final Consumer<String> onStatusUpdate;

    public OverdueChecker(Consumer<String> onStatusUpdate) {
        this.onStatusUpdate = onStatusUpdate;
        // MULTITHREADING: Create a daemon thread so it never blocks app exit
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "HU-OverdueChecker-Thread");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        int interval = DatabaseManager.getOverdueCheckSeconds();
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int newlyFlagged = DatabaseManager.refreshOverdueAndFines();
                String msg = newlyFlagged > 0
                        ? "Overdue checker: flagged " + newlyFlagged + " overdue loan(s)."
                        : "Overdue checker: all loans & fines up to date.";
                // Update Swing UI safely on the Event Dispatch Thread
                SwingUtilities.invokeLater(() -> onStatusUpdate.accept(msg));
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> onStatusUpdate.accept("Overdue checker paused: " + ex.getMessage()));
            }
        }, 2, interval, TimeUnit.SECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
    }
}
