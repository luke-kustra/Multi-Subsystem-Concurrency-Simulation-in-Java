import java.util.*;

/**
 * Represents a Pickleball Court running a match between two teams.
 * Teams consist of 2 philosophers each.
 * 
 * Uses Peterson's Algorithm (not synchronized) for score updates to ensure
 * thread-safe concurrent score modifications.
 * 
 * Match ends when a team reaches 11 points.
 */
public class PickleballCourt extends Thread {
    private final int courtId;
    private final Telemetry telemetry;

    // Match state
    private volatile Philosopher[] team1 = new Philosopher[2];
    private volatile Philosopher[] team2 = new Philosopher[2];

    // Score (protected by Peterson's lock for writes; volatile for read visibility)
    private volatile int team1Score = 0;
    private volatile int team2Score = 0;
    private final PetersonLock.SimplePetersenLock scoreLock;

    private volatile boolean playing = false;
    private volatile boolean running = true;

    public PickleballCourt(int courtId, Telemetry telemetry) {
        this.courtId = courtId;
        this.telemetry = telemetry;
        this.scoreLock = new PetersonLock.SimplePetersenLock();
        setName("Court-" + courtId);
    }

    @Override
    public void run() {
        while (running) {
            // Wait for match to be scheduled
            synchronized (this) {
                while (!playing && running) {
                    try {
                        this.wait(100); // Poll for new matches
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }

            if (playing && team1[0] != null && team2[0] != null) {
                playMatch();
            }
        }
    }

    /**
     * Schedule a match on this court with 4 philosophers (2 per team).
     */
    public synchronized void scheduleMatch(Philosopher p1, Philosopher p2, Philosopher p3, Philosopher p4) {
        team1[0] = p1;
        team1[1] = p2;
        team2[0] = p3;
        team2[1] = p4;

        playing = true;
        team1Score = 0;
        team2Score = 0;

        // Notify all 4 philosophers they have been scheduled (fixes deadlock)
        p1.scheduleMatch(this);
        p2.scheduleMatch(this);
        p3.scheduleMatch(this);
        p4.scheduleMatch(this);

        Map<String, Object> matchData = new LinkedHashMap<>();
        // Use Arrays.asList so Telemetry serializes as a JSON array, not int[].toString()
        matchData.put("team1", Arrays.asList(p1.getPhilosopherId(), p2.getPhilosopherId()));
        matchData.put("team2", Arrays.asList(p3.getPhilosopherId(), p4.getPhilosopherId()));

        telemetry.emit("MATCH_START", courtId, matchData);

        notifyAll();
    }

    /**
     * Simulate the pickleball match with concurrent score updates.
     */
    private void playMatch() {
        System.out.println("Court " + courtId + ": Match started");

        // Create match simulator threads
        MatchSimulator sim1 = new MatchSimulator(0, team1[0], team1[1], this);
        MatchSimulator sim2 = new MatchSimulator(1, team2[0], team2[1], this);

        Thread t1 = new Thread(sim1);
        Thread t2 = new Thread(sim2);

        t1.start();
        t2.start();

        // Wait for match to finish
        try {
            t1.join();
            t2.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Determine winners
        finishMatch();
    }

    /**
     * Update score using Peterson's algorithm for mutual exclusion.
     */
    public void updateScore(int teamId, int points) {
        // Use Peterson lock to ensure exclusive access
        scoreLock.acquire(teamId);
        try {
            if (teamId == 0) {
                team1Score += points;
            } else {
                team2Score += points;
            }

            Map<String, Object> scoreData = new LinkedHashMap<>();
            scoreData.put("team1Score", team1Score);
            scoreData.put("team2Score", team2Score);

            telemetry.emit("SCORE_UPDATE", courtId, scoreData);
        } finally {
            scoreLock.release(teamId);
        }
    }

    /**
     * Check if match is finished (one team reached 11).
     */
    public boolean matchFinished() {
        return team1Score >= 11 || team2Score >= 11;
    }

    /**
     * Finish the match and send winners back to eating.
     */
    private synchronized void finishMatch() {
        playing = false;

        Philosopher[] winTeam = (team1Score > team2Score) ? team1 : team2;
        Philosopher[] loseTeam = (team1Score > team2Score) ? team2 : team1;

        List<Integer> winners = new ArrayList<>();
        List<Integer> losers = new ArrayList<>();
        for (Philosopher p : winTeam) { winners.add(p.getPhilosopherId()); }
        for (Philosopher p : loseTeam) { losers.add(p.getPhilosopherId()); }

        Map<String, Object> endData = new LinkedHashMap<>();
        endData.put("winners", winners);
        endData.put("losers", losers);
        endData.put("score", team1Score + "-" + team2Score);

        telemetry.emit("MATCH_END", courtId, endData);

        System.out.println("Court " + courtId + ": Match finished - Team1: " + team1Score +
                " vs Team2: " + team2Score);

        // Update vruntime then wake each philosopher.
        // Winners return to dining (notifyMatchEnd(true) -> state=THINKING).
        // Losers re-queue themselves via playPickleball() loop (notifyMatchEnd(false) -> state=QUEUED).
        for (Philosopher p : winTeam) {
            p.recordWin(1000);
            p.notifyMatchEnd(true);
        }
        for (Philosopher p : loseTeam) {
            p.recordLoss(1000);
            p.notifyMatchEnd(false);
        }
    }

    public boolean isPlaying() {
        return playing;
    }

    public int getCourtId() {
        return courtId;
    }

    public void stopCourt() {
        running = false;
    }

    /**
     * Inner class to simulate match play with concurrent scoring threads.
     */
    private static class MatchSimulator implements Runnable {
        private final int teamId;
        private final PickleballCourt court;

        MatchSimulator(int teamId, Philosopher p1, Philosopher p2, PickleballCourt court) {
            this.teamId = teamId;
            this.court = court;
        }

        @Override
        public void run() {
            // Simulate rallies until match is over
            while (!court.matchFinished()) {
                try {
                    // Simulate a rally (150-300ms)
                    Thread.sleep(150 + (int) (Math.random() * 150));

                    // Random points: 0, 1, or 2
                    int pointsScored = 0;
                    if (Math.random() < 0.6) {
                        pointsScored = 1;
                    } else if (Math.random() < 0.9) {
                        pointsScored = 0;
                    } else {
                        pointsScored = 2;
                    }

                    if (pointsScored > 0) {
                        court.updateScore(teamId, pointsScored);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
