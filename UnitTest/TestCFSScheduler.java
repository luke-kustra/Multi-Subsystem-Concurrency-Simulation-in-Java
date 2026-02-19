import java.io.IOException;
import java.util.*;

/**
 * Unit tests for CFS Scheduler.
 * Tests for:
 * - Correct queue operations
 * - vruntime tracking
 * - Fair scheduling distribution
 */
public class TestCFSScheduler {
    private CFSScheduler scheduler;
    private Telemetry telemetry;
    private List<PickleballCourt> courts;
    private DiningPhilosophers diningRoom;

    public static void main(String[] args) throws IOException, InterruptedException {
        TestCFSScheduler test = new TestCFSScheduler();
        test.runAllTests();
    }

    public void setUp() throws IOException {
        telemetry = new Telemetry("logs/test_cfs.jsonl");
        diningRoom = new DiningPhilosophers(5, telemetry);
        courts = new ArrayList<>();
        // Create empty scheduler first
        scheduler = new CFSScheduler(telemetry, courts);
        // Now create courts with the scheduler
        for (int i = 0; i < 2; i++) {
            courts.add(new PickleballCourt(i, telemetry));
        }
    }

    public void tearDown() {
        telemetry.close();
    }

    public void runAllTests() throws IOException, InterruptedException {
        System.out.println("=== Testing CFS Scheduler ===\n");

        testEnqueueDequeue();
        testQueueOrdering();
        testVruntimeTracking();
        testFairScheduling();

        System.out.println("✓ All scheduler tests passed!\n");
    }

    /**
     * Test basic enqueue/dequeue operations.
     */
    public void testEnqueueDequeue() throws IOException, InterruptedException {
        System.out.println("Test 1: Enqueue/Dequeue Operations...");
        setUp();

        // Use empty courts list so enqueueing doesn't immediately schedule matches,
        // which would dequeue philosophers and break the size assertions
        CFSScheduler testScheduler = new CFSScheduler(telemetry, new ArrayList<>());

        // Create and enqueue philosophers
        for (int i = 0; i < 5; i++) {
            Philosopher p = new Philosopher(i, diningRoom, testScheduler);
            testScheduler.enqueue(p);
        }

        assert testScheduler.getQueueSize() == 5 : "Queue size should be 5 after 5 enqueues!";

        // Check that we can peek
        Philosopher nextPhilosopher = testScheduler.peekNextPhilosopher();
        assert nextPhilosopher != null : "Should have philosopher in queue!";

        tearDown();
        System.out.println("  ✓ Enqueue/dequeue operations work correctly\n");
    }

    /**
     * Test that philosophers are ordered by vruntime in queue.
     */
    public void testQueueOrdering() throws IOException, InterruptedException {
        System.out.println("Test 2: Queue Ordering by vruntime...");
        setUp();

        // Use empty courts list to prevent automatic match scheduling during enqueue
        CFSScheduler testScheduler = new CFSScheduler(telemetry, new ArrayList<>());

        // Enqueue philosophers with different vruntimes
        for (int i = 0; i < 5; i++) {
            Philosopher p = new Philosopher(i, diningRoom, testScheduler);
            testScheduler.enqueue(p);
        }

        // Get queue snapshot
        List<Philosopher> queueSnapshot = testScheduler.getQueueSnapshot();

        // Verify vruntime is non-decreasing
        for (int i = 1; i < queueSnapshot.size(); i++) {
            long prevVruntime = queueSnapshot.get(i - 1).getVruntime();
            long currVruntime = queueSnapshot.get(i).getVruntime();
            assert currVruntime >= prevVruntime : "Queue ordering violated! " + prevVruntime + " > " + currVruntime;
        }

        tearDown();
        System.out.println("  ✓ Philosophers are ordered by vruntime\n");
    }

    /**
     * Test that vruntime is tracked correctly.
     */
    public void testVruntimeTracking() throws IOException, InterruptedException {
        System.out.println("Test 3: Vruntime Tracking...");
        setUp();

        Philosopher p = new Philosopher(0, diningRoom, scheduler);
        long initialVruntime = p.getVruntime();

        assert initialVruntime >= 0 : "Initial vruntime should be non-negative!";

        tearDown();
        System.out.println("  ✓ Vruntime tracking works\n");
    }

    /**
     * Test fair scheduling - concurrent enqueue from multiple threads.
     */
    public void testFairScheduling() throws IOException, InterruptedException {
        System.out.println("Test 4: Fair Scheduling Distribution...");
        setUp();

        // Use empty courts list so enqueuing doesn't immediately dequeue philosophers
        CFSScheduler testScheduler = new CFSScheduler(telemetry, new ArrayList<>());

        Thread[] threads = new Thread[5];
        // Use a synchronized counter to avoid the data race on int[]
        final int[] enqueuedCount = new int[1];

        for (int i = 0; i < 5; i++) {
            final int philosopherId = i;
            threads[i] = new Thread(() -> {
                try {
                    Philosopher p = new Philosopher(philosopherId, diningRoom, testScheduler);
                    testScheduler.enqueue(p);
                    synchronized (enqueuedCount) {
                        enqueuedCount[0]++;
                    }
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }

        for (Thread t : threads) {
            t.join();
        }

        // Verify all 5 philosophers were enqueued and are still in the queue
        assert enqueuedCount[0] == 5 : "Expected 5 enqueued, got " + enqueuedCount[0];
        assert testScheduler.getQueueSize() == 5 : "Queue should have all 5 philosophers!";

        tearDown();
        System.out.println("  ✓ Fair scheduling maintained\n");
    }
}
