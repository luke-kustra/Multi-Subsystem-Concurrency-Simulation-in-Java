import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Monitor-based solution to the Dining Philosophers problem.
 * Uses Condition variables to prevent deadlock and starvation.
 * 
 * Key strategy: Only allow a philosopher to pick up chopsticks if both are free
 * and neither neighbor is eating. Uses signaling to wake philosophers.
 */
public class DiningPhilosophers {
    private final int n; // Number of philosophers
    private final int[] state; // State of each philosopher (0=thinking, 1=hungry, 2=eating)
    private final Condition[] conditions; // Condition variables for each philosopher
    private final ReentrantLock lock;
    private final Telemetry telemetry;

    public enum PhilosopherState {
        THINKING(0), HUNGRY(1), EATING(2);

        public final int value;

        PhilosopherState(int value) {
            this.value = value;
        }
    }

    public DiningPhilosophers(int n, Telemetry telemetry) {
        this.n = n;
        this.telemetry = telemetry;
        this.state = new int[n];
        this.conditions = new Condition[n];
        this.lock = new ReentrantLock();

        for (int i = 0; i < n; i++) {
            state[i] = PhilosopherState.THINKING.value;
            conditions[i] = lock.newCondition();
        }
    }

    /**
     * Acquire chopsticks - philosopher becomes HUNGRY and tries to acquire both
     * chopsticks.
     * Will block if either neighbor is eating.
     */
    public void acquireChopsticks(int philosopherId) throws InterruptedException {
        lock.lock();
        try {
            state[philosopherId] = PhilosopherState.HUNGRY.value;

            // Keep trying until we can eat
            while (state[philosopherId] != PhilosopherState.EATING.value) {
                if (canEat(philosopherId)) {
                    state[philosopherId] = PhilosopherState.EATING.value;
                } else {
                    // Must wait until neighbors finish
                    conditions[philosopherId].await();
                }
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Release chopsticks - philosopher returns to THINKING and may wake waiting
     * neighbor(s).
     */
    public void releaseChopsticks(int philosopherId) {
        lock.lock();
        try {
            state[philosopherId] = PhilosopherState.THINKING.value;

            // Check if left neighbor can now eat
            int leftNeighbor = (philosopherId - 1 + n) % n;
            if (state[leftNeighbor] == PhilosopherState.HUNGRY.value && canEat(leftNeighbor)) {
                state[leftNeighbor] = PhilosopherState.EATING.value;
                conditions[leftNeighbor].signal();
            }

            // Check if right neighbor can now eat
            int rightNeighbor = (philosopherId + 1) % n;
            if (state[rightNeighbor] == PhilosopherState.HUNGRY.value && canEat(rightNeighbor)) {
                state[rightNeighbor] = PhilosopherState.EATING.value;
                conditions[rightNeighbor].signal();
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Check if a philosopher can eat:
     * - Both chopsticks must be available (neighbors not eating)
     * - Left neighbor is not eating
     * - Right neighbor is not eating
     */
    private boolean canEat(int philosopherId) {
        int leftNeighbor = (philosopherId - 1 + n) % n;
        int rightNeighbor = (philosopherId + 1) % n;

        return state[leftNeighbor] != PhilosopherState.EATING.value &&
                state[rightNeighbor] != PhilosopherState.EATING.value;
    }

    public int[] getState() {
        lock.lock();
        try {
            int[] copy = new int[n];
            System.arraycopy(state, 0, copy, 0, n);
            return copy;
        } finally {
            lock.unlock();
        }
    }

    public String getStateString() {
        lock.lock();
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) {
                if (state[i] == PhilosopherState.THINKING.value) {
                    sb.append("T");
                } else if (state[i] == PhilosopherState.HUNGRY.value) {
                    sb.append("H");
                } else if (state[i] == PhilosopherState.EATING.value) {
                    sb.append("E");
                }
            }
            return sb.toString();
        } finally {
            lock.unlock();
        }
    }

    public Telemetry getTelemetry() {
        return telemetry;
    }

    public int getCount() {
        return n;
    }
}
