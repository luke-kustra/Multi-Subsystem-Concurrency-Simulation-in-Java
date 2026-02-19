import java.io.IOException;
import java.util.*;

/**
 * Main system coordinator that brings together all three subsystems:
 * 1. Dining Philosophers (Monitor-based coordination)
 * 2. CFS Scheduler (Fair scheduling by vruntime)
 * 3. Pickleball Courts (Peterson's algorithm for scoring)
 */
public class SimulationSystem {
    private final int numPhilosophers;
    private final Telemetry telemetry;
    private final DiningPhilosophers diningRoom;
    private final CFSScheduler scheduler;
    private final List<PickleballCourt> courts;
    private final List<Philosopher> philosophers;

    public SimulationSystem(int numPhilosophers, String telemetryFile) throws IOException {
        this.numPhilosophers = numPhilosophers;
        this.philosophers = new ArrayList<>();
        this.telemetry = new Telemetry(telemetryFile);
        this.diningRoom = new DiningPhilosophers(numPhilosophers, telemetry);
        this.courts = new ArrayList<>();
        this.scheduler = new CFSScheduler(telemetry, courts);

        // Create 2 pickleball courts
        for (int i = 0; i < 2; i++) {
            courts.add(new PickleballCourt(i, telemetry));
        }

        // Create philosopher threads
        for (int i = 0; i < numPhilosophers; i++) {
            Philosopher p = new Philosopher(i, diningRoom, scheduler);
            philosophers.add(p);
        }
    }

    /**
     * Start the simulation.
     */
    public void start() {
        // Emit system init event
        Map<String, Object> initData = new LinkedHashMap<>();
        initData.put("n", numPhilosophers);
        telemetry.emit("SYSTEM_INIT", initData);

        System.out.println("=== Starting Simulation with " + numPhilosophers + " Philosophers ===");

        // Start court threads
        for (PickleballCourt court : courts) {
            court.start();
        }

        // Start philosopher threads
        for (Philosopher p : philosophers) {
            p.start();
        }

        System.out.println("All threads started. Simulation is running...");
    }

    /**
     * Wait for simulation to complete or for a specified duration.
     */
    public void waitForCompletion(long durationMs) {
        try {
            Thread.sleep(durationMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Stop the simulation gracefully.
     */
    public void stop() {
        System.out.println("\n=== Stopping Simulation ===");

        // Stop all philosophers
        for (Philosopher p : philosophers) {
            p.stopPhilosopher();
        }

        // Stop all courts
        for (PickleballCourt court : courts) {
            court.stopCourt();
        }

        // Wait for threads to finish
        try {
            Thread.sleep(500);

            for (Philosopher p : philosophers) {
                if (p.isAlive()) {
                    p.join(1000);
                }
            }

            for (PickleballCourt court : courts) {
                if (court.isAlive()) {
                    court.join(1000);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Print statistics
        printStatistics();

        // Close telemetry
        telemetry.close();
    }

    /**
     * Print final statistics of the simulation.
     */
    private void printStatistics() {
        System.out.println("\n=== Simulation Statistics ===");
        System.out.println("Philosophers: " + numPhilosophers);

        for (Philosopher p : philosophers) {
            System.out.println(p.toString());
        }

        System.out.println("\nQueue size at end: " + scheduler.getQueueSize());
        System.out.println("Total telemetry events: " + telemetry.getEventCount());
    }

    public void printQueueStatus() {
        System.out.println("Current queue (sorted by vruntime):");
        List<Philosopher> queue = scheduler.getQueueSnapshot();
        if (queue.isEmpty()) {
            System.out.println("  [empty]");
        } else {
            for (Philosopher p : queue) {
                System.out.println("  P" + p.getPhilosopherId() + ": vruntime=" + p.getVruntime());
            }
        }
    }

    public void printDiningStatus() {
        System.out.println("Dining room state: " + diningRoom.getStateString());
    }

    /**
     * Main entry point for simulation.
     */
    public static void main(String[] args) throws IOException {
        // Create simulation with 8 philosophers
        int numPhilosophers = 8;
        String telemetryFile = "logs/telemetry.jsonl";

        SimulationSystem system = new SimulationSystem(numPhilosophers, telemetryFile);

        // Start simulation
        system.start();

        // Run for 30 seconds
        system.waitForCompletion(30000);

        // Stop and cleanup
        system.stop();
    }
}
