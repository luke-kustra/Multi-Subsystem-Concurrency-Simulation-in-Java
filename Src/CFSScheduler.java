import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Completely Fair Scheduler (CFS) implementation.
 * Maintains a queue of philosophers sorted by virtual runtime (vruntime).
 * 
 * Key features:
 * - Philosophers are queued by lowest vruntime
 * - When a court is free, the 4 philosophers with lowest vruntime are scheduled
 * - vruntime increases as philosophers play
 * - Ensures fairness across all players
 */
public class CFSScheduler {
    private final PriorityQueue<Philosopher> queue; // Sorted by vruntime
    private final ReentrantLock lock;
    private final Telemetry telemetry;
    private final List<PickleballCourt> courts;
    private long minVruntime; // Global minimum vruntime for fairness

    public CFSScheduler(Telemetry telemetry, List<PickleballCourt> courts) {
        this.queue = new PriorityQueue<>((a, b) -> Long.compare(a.getVruntime(), b.getVruntime()));
        this.lock = new ReentrantLock();
        this.telemetry = telemetry;
        this.courts = courts;
        this.minVruntime = 0;
    }

    /**
     * Add a philosopher to the scheduler queue after they finish eating.
     */
    public void enqueue(Philosopher philosopher) {
        lock.lock();
        try {
            // Apply min_vruntime so a philosopher waking after a long sleep (Rip Van Winkle)
            // doesn't get unfair priority by starting from vruntime=0
            if (philosopher.getVruntime() < minVruntime) {
                philosopher.setVruntime(minVruntime);
            }

            queue.offer(philosopher);

            // Update global minimum to the lowest vruntime now in the queue
            Philosopher min = queue.peek();
            if (min != null) {
                minVruntime = min.getVruntime();
            }

            emitQueueUpdate();

            // Try to schedule matches if courts are available
            schedulePendingMatches();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Remove and return a philosopher from the queue (by lowest vruntime).
     */
    private Philosopher dequeue() {
        Philosopher p = queue.poll();
        if (p != null) {
            emitQueueUpdate();
        }
        return p;
    }

    /**
     * Schedule pending matches on available courts.
     * Matches require 4 philosophers (2 teams of 2).
     */
    private void schedulePendingMatches() {
        // Try to fill each available court
        for (PickleballCourt court : courts) {
            if (!court.isPlaying() && queue.size() >= 4) {
                // Get 4 philosophers with lowest vruntime
                List<Philosopher> team = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    Philosopher p = dequeue();
                    if (p != null) {
                        team.add(p);
                    }
                }

                if (team.size() == 4) {
                    // Schedule the match
                    court.scheduleMatch(team.get(0), team.get(1), team.get(2), team.get(3));
                } else {
                    // Put them back if we couldn't get a full match
                    for (Philosopher p : team) {
                        if (p != null) {
                            queue.offer(p);
                        }
                    }
                }
            }
        }
    }

    /**
     * Emit current queue state as JSON for telemetry.
     */
    private void emitQueueUpdate() {
        List<Map<String, Object>> queueState = new ArrayList<>();

        // Create a copy to avoid concurrent modification
        List<Philosopher> queueCopy = new ArrayList<>(queue);
        for (Philosopher p : queueCopy) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", p.getPhilosopherId());
            entry.put("vruntime", p.getVruntime());
            queueState.add(entry);
        }

        // Emit the list directly so the JSON is: "data": [{...}, ...]
        // (spec format, not wrapped in a "queue" key)
        telemetry.emit("QUEUE_UPDATE", queueState);
    }

    public int getQueueSize() {
        lock.lock();
        try {
            return queue.size();
        } finally {
            lock.unlock();
        }
    }

    public Philosopher peekNextPhilosopher() {
        lock.lock();
        try {
            return queue.peek();
        } finally {
            lock.unlock();
        }
    }

    public long getMinVruntime() {
        return minVruntime;
    }

    public void setMinVruntime(long min) {
        this.minVruntime = min;
    }

    public List<Philosopher> getQueueSnapshot() {
        lock.lock();
        try {
            return new ArrayList<>(queue);
        } finally {
            lock.unlock();
        }
    }
}
