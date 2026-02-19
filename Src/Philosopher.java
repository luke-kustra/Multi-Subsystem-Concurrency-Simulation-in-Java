/**
 * Represents a Philosopher thread in the dining system.
 * Philosophers cycle through: THINKING -> HUNGRY -> EATING -> QUEUED -> PLAYING
 */
public class Philosopher extends Thread {
    public enum State {
        THINKING, HUNGRY, EATING, QUEUED, PLAYING, SLEEPING
    }

    private final int id;
    private volatile State state;
    private volatile boolean running;
    private final DiningPhilosophers diningRoom;
    private final CFSScheduler scheduler;
    private long eatDuration;
    private long thinkDuration;
    private int matchesWon;
    private int matchesLost;
    private volatile long vruntime; // Virtual runtime for CFS

    public Philosopher(int id, DiningPhilosophers diningRoom, CFSScheduler scheduler) {
        this.id = id;
        this.diningRoom = diningRoom;
        this.scheduler = scheduler;
        this.state = State.THINKING;
        this.running = true;
        this.eatDuration = 800 + (int) (Math.random() * 400); // 800-1200ms
        this.thinkDuration = 300 + (int) (Math.random() * 400); // 300-700ms
        this.matchesWon = 0;
        this.matchesLost = 0;
        this.vruntime = 0;
        setName("Philosopher-" + id);
    }

    @Override
    public void run() {
        while (running) {
            try {
                // Phase 1: THINKING
                think();

                // Phase 2: HUNGRY -> EATING (Dining Philosophers)
                eatDinner();

                // Phase 3: QUEUED -> PLAYING (Pickleball)
                playPickleball();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void think() throws InterruptedException {
        synchronized (this) {
            state = State.THINKING;
            diningRoom.getTelemetry().emit("THINKING_START", id, new java.util.HashMap<>());
        }

        Thread.sleep(thinkDuration);

        synchronized (this) {
            state = State.HUNGRY;
            diningRoom.getTelemetry().emit("THINKING_END", id, new java.util.HashMap<>());
        }
    }

    private void eatDinner() throws InterruptedException {
        // Acquire chopsticks via the dining room monitor
        diningRoom.acquireChopsticks(id);

        synchronized (this) {
            state = State.EATING;
            diningRoom.getTelemetry().emit("EATING_START", id, new java.util.HashMap<>());
        }

        Thread.sleep(eatDuration);

        synchronized (this) {
            diningRoom.getTelemetry().emit("EATING_END", id, new java.util.HashMap<>());
        }

        // Release chopsticks
        diningRoom.releaseChopsticks(id);
    }

    private void playPickleball() throws InterruptedException {
        boolean keepPlaying = true;
        while (keepPlaying && running) {
            // Set state BEFORE enqueuing to avoid a race where the scheduler
            // calls scheduleMatch() before we reach the wait below
            synchronized (this) {
                state = State.QUEUED;
            }

            // Join the CFS scheduler queue
            scheduler.enqueue(this);

            // Wait until scheduled (state changes QUEUED -> PLAYING)
            synchronized (this) {
                while (state == State.QUEUED && running) {
                    this.wait();
                }
            }
            if (!running) return;

            // Wait until match ends (state changes PLAYING -> THINKING or QUEUED)
            synchronized (this) {
                while (state == State.PLAYING && running) {
                    this.wait();
                }
            }
            if (!running) return;

            // Winners: state == THINKING -> exit loop, return to dining
            // Losers:  state == QUEUED   -> loop again, re-queue without dining
            synchronized (this) {
                keepPlaying = (state == State.QUEUED);
            }
        }
    }

    public void scheduleMatch(PickleballCourt court) {
        synchronized (this) {
            state = State.PLAYING;
            notifyAll(); // wake philosopher thread waiting in playPickleball()
        }
    }

    public void notifyMatchEnd(boolean won) {
        synchronized (this) {
            // Winners return to dining (THINKING); losers re-queue (QUEUED)
            state = won ? State.THINKING : State.QUEUED;
            notifyAll();
        }
    }

    public int getPhilosopherId() {
        return id;
    }

    public State getPhilosopherState() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
    }

    public void recordWin(long matchDuration) {
        matchesWon++;
        vruntime += matchDuration;
    }

    public void recordLoss(long matchDuration) {
        matchesLost++;
        vruntime += matchDuration;
    }

    public void stopPhilosopher() {
        running = false;
        synchronized (this) {
            notifyAll(); // wake threads blocked in playPickleball() so they can exit
        }
    }

    public long getVruntime() {
        return vruntime;
    }

    public void setVruntime(long vruntime) {
        this.vruntime = vruntime;
    }

    public int getMatchesWon() {
        return matchesWon;
    }

    public int getMatchesLost() {
        return matchesLost;
    }

    @Override
    public String toString() {
        return String.format("Philosopher-%d [state=%s, vruntime=%d, wins=%d, losses=%d]",
                id, state == null ? "UNKNOWN" : state.toString(), vruntime, matchesWon, matchesLost);
    }
}
