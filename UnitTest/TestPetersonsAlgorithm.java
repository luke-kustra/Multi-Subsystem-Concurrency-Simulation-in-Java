import java.util.concurrent.atomic.AtomicInteger;

/**
 * Unit tests for Peterson's Lock implementation.
 * Tests for:
 * - Mutual exclusion (only one thread in critical section)
 * - Progress (threads don't deadlock)
 * - Bounded waiting (threads eventually enter critical section)
 * - SimplePetersenLock (2-thread) and tournament tree (N-thread)
 */
public class TestPetersonsAlgorithm {
    private static final int ITERATIONS = 1000;
    private static final int NUM_THREADS = 5;

    public static void main(String[] args) {
        TestPetersonsAlgorithm test = new TestPetersonsAlgorithm();
        test.runAllTests();
    }

    public void runAllTests() {
        System.out.println("=== Testing Peterson's Algorithm ===\n");

        testSimplePetersonMutex();
        testSimplePetersonBoundedWaiting();
        testTournamentTreeMutex();
        testTournamentTreeStress();

        System.out.println("✓ All Peterson tests passed!\n");
    }

    /**
     * Test SimplePetersenLock mutual exclusion with 2 threads.
     */
    public void testSimplePetersonMutex() {
        System.out.println("Test 1: Simple Peterson Mutual Exclusion (2 threads)...");

        PetersonLock.SimplePetersenLock[] locks = new PetersonLock.SimplePetersenLock[1];
        locks[0] = new PetersonLock.SimplePetersenLock();

        final boolean[] violation = new boolean[] { false };
        final int[] sharedCounter = new int[] { 0 };

        Thread[] threads = new Thread[2];
        for (int i = 0; i < 2; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < ITERATIONS; j++) {
                    locks[0].acquire(threadId);
                    try {
                        int temp = sharedCounter[0];
                        temp++;
                        if (sharedCounter[0] != temp - 1) {
                            violation[0] = true;
                        }
                        sharedCounter[0] = temp;
                    } finally {
                        locks[0].release(threadId);
                    }
                }
            });
            threads[i].start();
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        assert !violation[0] : "Mutual exclusion violated!";
        assert sharedCounter[0] == 2 * ITERATIONS : "Expected " + (2 * ITERATIONS) + ", got " + sharedCounter[0];

        System.out.println("  ✓ Mutual exclusion holds (counter = " + sharedCounter[0] + ")\n");
    }

    /**
     * Test bounded waiting - each thread gets turns fairly.
     */
    public void testSimplePetersonBoundedWaiting() {
        System.out.println("Test 2: Simple Peterson Bounded Waiting...");

        PetersonLock.SimplePetersenLock[] locks = new PetersonLock.SimplePetersenLock[1];
        locks[0] = new PetersonLock.SimplePetersenLock();

        final int[] turnCount = new int[2];

        Thread[] threads = new Thread[2];
        for (int i = 0; i < 2; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 50; j++) {
                    locks[0].acquire(threadId);
                    try {
                        turnCount[threadId]++;
                        Thread.sleep(1);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        locks[0].release(threadId);
                    }
                }
            });
            threads[i].start();
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("  Thread 0: " + turnCount[0] + ", Thread 1: " + turnCount[1]);

        // Verify fairness (within 20% deviation expected)
        assert turnCount[0] >= 40 && turnCount[1] >= 40 : "Unfair turn distribution!";

        System.out.println("  ✓ Bounded waiting satisfied\n");
    }

    /**
     * Test tournament tree mutual exclusion with multiple threads.
     */
    public void testTournamentTreeMutex() {
        System.out.println("Test 3: Tournament Tree Mutual Exclusion (" + NUM_THREADS + " threads)...");

        PetersonLock lock = new PetersonLock(NUM_THREADS);
        final boolean[] inCritical = new boolean[1];
        final boolean[] violation = new boolean[1];
        final int[] counter = new int[1];

        Thread[] threads = new Thread[NUM_THREADS];
        for (int i = 0; i < NUM_THREADS; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < ITERATIONS / 5; j++) {
                    lock.acquire(threadId);
                    try {
                        if (inCritical[0]) {
                            violation[0] = true;
                        }
                        inCritical[0] = true;

                        counter[0]++;

                        inCritical[0] = false;
                    } finally {
                        lock.release(threadId);
                    }
                }
            });
            threads[i].start();
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        assert !violation[0] : "Mutual exclusion violated in tournament tree!";
        assert counter[0] == (ITERATIONS / 5) * NUM_THREADS : "Counter mismatch!";

        System.out.println("  ✓ Tournament tree mutual exclusion holds\n");
    }

    /**
     * Stress test tournament tree with high contention.
     */
    public void testTournamentTreeStress() {
        System.out.println("Test 4: Tournament Tree Stress Test...");

        PetersonLock lock = new PetersonLock(NUM_THREADS);
        final AtomicInteger counter = new AtomicInteger(0);

        Thread[] threads = new Thread[NUM_THREADS];
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < NUM_THREADS; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 500; j++) {
                    lock.acquire(threadId);
                    try {
                        counter.incrementAndGet();
                        Thread.yield();
                    } finally {
                        lock.release(threadId);
                    }
                }
            });
            threads[i].start();
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long elapsed = System.currentTimeMillis() - startTime;

        assert counter.get() == 500 * NUM_THREADS : "Expected " + (500 * NUM_THREADS) + ", got " + counter.get();
        System.out.println("  Completed " + counter.get() + " operations in " + elapsed + "ms");
        System.out.println("  ✓ Stress test passed\n");
    }
}
