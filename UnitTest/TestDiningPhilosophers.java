import java.io.IOException;

/**
 * Unit tests for DiningPhilosophers monitor solution.
 * Tests for:
 * - No deadlock (philosophers can always eventually eat)
 * - No starvation (each philosopher gets turns)
 * - Mutual exclusion (no two neighbors eating simultaneously)
 */
public class TestDiningPhilosophers {
    private DiningPhilosophers diningRoom;
    private Telemetry telemetry;

    public static void main(String[] args) throws IOException, InterruptedException {
        TestDiningPhilosophers test = new TestDiningPhilosophers();
        test.runAllTests();
    }

    public void setUp() throws IOException {
        telemetry = new Telemetry("logs/test_dining.jsonl");
        diningRoom = new DiningPhilosophers(5, telemetry);
    }

    public void tearDown() {
        telemetry.close();
    }

    public void runAllTests() throws IOException, InterruptedException {
        System.out.println("=== Testing Dining Philosophers ===\n");

        testNoDeadlock();
        testNoStarvation();
        testMutualExclusion();

        System.out.println("\n✓ All dining tests passed!\n");
    }

    /**
     * Test that philosophers can always acquire chopsticks (no deadlock).
     */
    public void testNoDeadlock() throws IOException, InterruptedException {
        System.out.println("Test 1: No Deadlock...");
        setUp();

        // Create 5 philosopher threads
        Thread[] threads = new Thread[5];
        int[] acquireCount = new int[5];

        for (int i = 0; i < 5; i++) {
            final int philosopherId = i;
            threads[i] = new Thread(() -> {
                try {
                    for (int j = 0; j < 3; j++) {
                        diningRoom.acquireChopsticks(philosopherId);
                        acquireCount[philosopherId]++;
                        Thread.sleep(50);
                        diningRoom.releaseChopsticks(philosopherId);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }

        // Wait for all to finish
        for (Thread t : threads) {
            t.join();
        }

        // Verify all philosophers acquired chopsticks
        for (int count : acquireCount) {
            assert count == 3 : "Philosopher didn't get all turns - possible deadlock!";
        }

        tearDown();
        System.out.println("  ✓ No deadlock detected\n");
    }

    /**
     * Test that no philosopher starves (all get feeding opportunities).
     */
    public void testNoStarvation() throws IOException, InterruptedException {
        System.out.println("Test 2: No Starvation...");
        setUp();

        final int iterations = 10;
        int[] feedingAttempts = new int[5];
        final boolean[] everyoneAte = new boolean[5];

        Thread[] threads = new Thread[5];
        for (int i = 0; i < 5; i++) {
            final int philosopherId = i;
            threads[i] = new Thread(() -> {
                try {
                    for (int j = 0; j < iterations; j++) {
                        diningRoom.acquireChopsticks(philosopherId);
                        feedingAttempts[philosopherId]++;
                        everyoneAte[philosopherId] = true;
                        Thread.sleep(10);
                        diningRoom.releaseChopsticks(philosopherId);
                        Thread.sleep(5);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }

        // Wait for completion
        for (Thread t : threads) {
            t.join();
        }

        // Verify everyone ate
        for (boolean ate : everyoneAte) {
            assert ate : "At least one philosopher never ate - starvation!";
        }

        System.out.println("  Feeding distribution: " + java.util.Arrays.toString(feedingAttempts));
        tearDown();
        System.out.println("  ✓ No starvation detected\n");
    }

    /**
     * Test mutual exclusion - no two adjacent philosophers eating simultaneously.
     */
    public void testMutualExclusion() throws IOException, InterruptedException {
        System.out.println("Test 3: Mutual Exclusion...");
        setUp();

        final int n = 5;
        Thread[] threads = new Thread[n];
        final boolean[] conflict = new boolean[] { false };

        for (int i = 0; i < n; i++) {
            final int philosopherId = i;
            threads[i] = new Thread(() -> {
                try {
                    for (int j = 0; j < 5; j++) {
                        diningRoom.acquireChopsticks(philosopherId);

                        // Check mutual exclusion
                        int[] state = diningRoom.getState();
                        int left = (philosopherId - 1 + n) % n;
                        int right = (philosopherId + 1) % n;

                        if (state[left] == 2 || state[right] == 2) {
                            conflict[0] = true;
                        }

                        Thread.sleep(30);
                        diningRoom.releaseChopsticks(philosopherId);
                        Thread.sleep(5);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }

        // Wait for all to complete
        for (Thread t : threads) {
            t.join();
        }

        assert !conflict[0] : "Mutual exclusion violated - two neighbors eating together!";

        tearDown();
        System.out.println("  ✓ Mutual exclusion satisfied\n");
    }
}
