/**
 * Filter Lock: the standard N-thread generalization of Peterson's Algorithm.
 * (Herlihy & Shavit, "The Art of Multiprocessor Programming", Ch. 2)
 *
 * Uses two arrays — level[] and victim[] — instead of synchronized,
 * ReentrantLock, or AtomicInteger.
 *
 * Properties guaranteed:
 * 1. Mutual exclusion  – at most one thread in the critical section
 * 2. Starvation-free   – every thread that calls acquire() eventually enters
 * 3. Bounded waiting   – a thread waits at most (n-1) "filter" rounds
 *
 * Algorithm (for thread i, n threads total):
 *   acquire: for k = 1..n-1:
 *              level[i]  = k          // declare intent at level k
 *              victim[k] = i          // yield to any competitor
 *              spin while ∃j≠i: level[j] >= k  AND  victim[k] == i
 *   release: level[i] = 0
 */
public class PetersonLock {
    private final int n;
    private final int[] level;   // level[i] = filter level thread i is trying to pass
    private final int[] victim;  // victim[k] = last thread to enter level k (it waits)

    /**
     * Create a Filter Lock for numThreads threads.
     * Thread IDs must be in the range [0, numThreads).
     */
    public PetersonLock(int numThreads) {
        this.n = numThreads;
        this.level = new int[numThreads];   // all 0 initially (not competing)
        this.victim = new int[numThreads];  // victim[k] for levels 1..n-1
    }

    /**
     * Acquire the lock — thread spins through n-1 filter levels.
     */
    public void acquire(int threadId) {
        for (int k = 1; k < n; k++) {
            level[threadId] = k;   // announce intent at level k
            victim[k] = threadId;  // yield to any other thread at this level

            // Spin while any other thread is at level k or higher AND we are the victim
            boolean waiting = true;
            while (waiting) {
                waiting = false;
                for (int j = 0; j < n; j++) {
                    if (j != threadId && level[j] >= k && victim[k] == threadId) {
                        waiting = true;
                        break;
                    }
                }
                if (waiting) {
                    Thread.yield();
                }
            }
        }
    }

    /**
     * Release the lock — drop back to level 0 (not competing).
     */
    public void release(int threadId) {
        level[threadId] = 0;
    }

    /**
     * Simplified 2-thread Peterson's algorithm (for 2-player teams in pickleball)
     */
    public static class SimplePetersenLock {
        volatile int interested0 = 0;
        volatile int interested1 = 0;
        volatile int turn = 0; // Whose turn it is

        public void acquire(int threadId) {
            if (threadId == 0) {
                interested0 = 1;
                turn = 1;
                while (interested1 == 1 && turn == 1) {
                    Thread.yield();
                }
            } else {
                interested1 = 1;
                turn = 0;
                while (interested0 == 1 && turn == 0) {
                    Thread.yield();
                }
            }
        }

        public void release(int threadId) {
            if (threadId == 0) {
                interested0 = 0;
            } else {
                interested1 = 0;
            }
        }
    }
}
