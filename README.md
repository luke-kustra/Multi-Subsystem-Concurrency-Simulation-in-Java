# Concurrent OS Primitives Simulator
### Dining Philosophers · CFS Scheduler · Peterson's Lock

A multithreaded Java simulation that implements three classic operating systems concepts from scratch — no high-level concurrency libraries. Each philosopher thread cycles through eating (monitor-synchronized), then playing pickleball (CFS-scheduled), with match scoring protected by Peterson's algorithm.

---

## What It Does

Eight philosopher threads run concurrently, each looping through three phases:

```
THINKING → HUNGRY → EATING → QUEUED → PLAYING → (repeat)
```

1. **Thinking** — sleeps for a random duration (300–700 ms)
2. **Eating** — acquires shared chopsticks via a monitor, eats (800–1200 ms), releases
3. **Pickleball** — joins a fair scheduler queue; when assigned to a court, plays a match against another team of two; winners return to dining, losers re-queue immediately

Two `PickleballCourt` threads run in parallel. Every match, two `MatchSimulator` threads race to score points for their team using Peterson's lock — no `synchronized`, no `AtomicInteger`.

All events (state transitions, queue snapshots, scores) are streamed to a JSONL telemetry file for live visualization replay.

---

## Project Structure

```
430 Midterm/
├── Src/
│   ├── SimulationSystem.java   # Main entry point; wires all subsystems together
│   ├── Philosopher.java        # Thread lifecycle & state machine
│   ├── DiningPhilosophers.java # Monitor solution (ReentrantLock + Condition[])
│   ├── CFSScheduler.java       # Priority queue sorted by vruntime
│   ├── PickleballCourt.java    # Match runner + Peterson's lock for scoring
│   ├── PetersonLock.java       # Filter Lock (N-thread) + SimplePetersenLock (2-thread)
│   └── Telemetry.java          # JSONL event logger
├── UnitTest/
│   ├── TestDiningPhilosophers.java   # Deadlock, starvation, mutual exclusion
│   ├── TestCFSScheduler.java         # Enqueue/dequeue, vruntime ordering, concurrency
│   └── TestPetersonsAlgorithm.java   # Mutex correctness, bounded waiting, stress test
└── Doc/
    ├── ANALYSIS.md     # Written analysis: Sore Loser, Skill Coefficients, Rip Van Winkle
    └── AI_PROMPTS.md   # AI prompts used during development
```

---

## Subsystem Details

### 1. Dining Philosophers — Monitor Pattern

**File:** [Src/DiningPhilosophers.java](Src/DiningPhilosophers.java)

The classic dining philosophers problem: 5 philosophers seated at a round table share chopsticks with their neighbors. A philosopher needs both neighbors' chopsticks to eat.

**Solution:** A monitor with one `ReentrantLock` and a `Condition` variable per philosopher.

- A philosopher transitions to `HUNGRY`, then checks `canEat()` — both neighbors must be non-eating
- If blocked, it `await()`s on its own condition variable
- When a philosopher finishes eating, it explicitly checks both neighbors and `signal()`s any that can now eat

This eliminates deadlock (no circular waiting — a philosopher only eats when both chopsticks are confirmed free) and starvation (condition variables ensure bounded waiting).

```java
// Philosopher waits on its own condition until neighbors are done
while (state[philosopherId] != EATING) {
    if (canEat(philosopherId)) {
        state[philosopherId] = EATING;
    } else {
        conditions[philosopherId].await();
    }
}
```

---

### 2. CFS Scheduler — Virtual Runtime Fair Queuing

**File:** [Src/CFSScheduler.java](Src/CFSScheduler.java)

Modeled after Linux's Completely Fair Scheduler. Philosophers waiting to play pickleball are held in a `PriorityQueue` sorted by `vruntime` (accumulated play time). The philosopher who has played the least always goes next.

**Key behaviors:**

- `enqueue()` normalizes a new arrival's `vruntime` to `min_vruntime` (prevents the "Rip Van Winkle" problem — a philosopher who thought for a long time doesn't re-enter with `vruntime=0` and unfairly monopolize courts)
- After each enqueue, `schedulePendingMatches()` checks all courts and fills any idle court with the 4 lowest-vruntime philosophers
- Both winners and losers increment `vruntime` after a match, keeping competition fair over time
- Telemetry emits a `QUEUE_UPDATE` event (array of `{id, vruntime}` objects) after every change

```java
// Rip Van Winkle fix: floor new arrivals at the current minimum
if (philosopher.getVruntime() < minVruntime) {
    philosopher.setVruntime(minVruntime);
}
queue.offer(philosopher);
```

---

### 3. Pickleball Courts — Peterson's Algorithm

**File:** [Src/PickleballCourt.java](Src/PickleballCourt.java) | [Src/PetersonLock.java](Src/PetersonLock.java)

Each court runs as its own thread. When a match is scheduled, two `MatchSimulator` threads race concurrently — each representing one team, incrementing that team's score. Score updates use `SimplePetersenLock`, the classic 2-thread Peterson's algorithm implemented with plain `volatile int` fields (no OS primitives).

`PetersonLock` also implements the **Filter Lock** — the standard N-thread generalization (Herlihy & Shavit, *The Art of Multiprocessor Programming*, Ch. 2). It uses `level[]` and `victim[]` arrays; a thread spins through `n-1` filter levels, yielding to any competitor at the same level.

A match ends when either team reaches 11 points. Winners return to dining (`state = THINKING`); losers loop back into the scheduler queue (`state = QUEUED`).

```java
// Filter Lock acquire (N threads)
for (int k = 1; k < n; k++) {
    level[threadId] = k;
    victim[k] = threadId;
    while (∃j≠i: level[j] >= k && victim[k] == threadId) {
        Thread.yield();
    }
}
```

---

### 4. Philosopher State Machine

**File:** [Src/Philosopher.java](Src/Philosopher.java)

Each `Philosopher` is a `Thread`. The core concurrency challenge is coordinating state transitions across three independent subsystems.

**Critical race fix in `playPickleball()`:** State is set to `QUEUED` *before* calling `scheduler.enqueue()`. This prevents a window where the scheduler dequeues the philosopher and calls `scheduleMatch()` before the philosopher thread reaches its `wait()` — which would cause it to wait forever on a notification it already missed.

```java
// Set state BEFORE enqueuing — closes the race window
synchronized (this) { state = State.QUEUED; }
scheduler.enqueue(this);

// Now safe to wait: if scheduleMatch() already fired, state != QUEUED, loop skips
synchronized (this) {
    while (state == State.QUEUED && running) { this.wait(); }
}
```

**Shutdown:** `stopPhilosopher()` sets `running = false` and calls `notifyAll()` to unblock any philosopher waiting in `playPickleball()`, preventing a JVM hang on shutdown.

---

### 5. Telemetry

**File:** [Src/Telemetry.java](Src/Telemetry.java)

Thread-safe JSONL event logger. Every state transition, queue change, score update, and match result is written as a JSON object with a millisecond timestamp offset from simulation start. Events include:

| Event | Emitted by |
|---|---|
| `SYSTEM_INIT` | SimulationSystem |
| `THINKING_START` / `THINKING_END` | Philosopher |
| `EATING_START` / `EATING_END` | Philosopher |
| `QUEUE_UPDATE` | CFSScheduler |
| `MATCH_START` / `MATCH_END` | PickleballCourt |
| `SCORE_UPDATE` | PickleballCourt |

Output files are written to `logs/` (created automatically if missing).

---

## Technical Challenges & Solutions

| Challenge | Root Cause | Fix |
|---|---|---|
| Philosophers waited forever | `scheduleMatch()` never called `notifyAll()` on philosopher thread | Added `notifyAll()` to `Philosopher.scheduleMatch()` and called it on all 4 philosophers in `PickleballCourt.scheduleMatch()` |
| Winners never returned to dining | `finishMatch()` recorded the win but never changed philosopher state | Added `notifyMatchEnd(true/false)` — winners get `THINKING`, losers get `QUEUED` |
| JVM hang on shutdown | `stopPhilosopher()` set `running=false` but blocked threads never woke | Added `synchronized(this) { notifyAll(); }` to `stopPhilosopher()` and `running` checks in all wait loops |
| Schedule notification race | Scheduler could fire `scheduleMatch()` between `enqueue()` and `wait()` | Set `state = QUEUED` *before* `enqueue()` so the wait-loop condition is already false if notification came early |
| `int[]` serialized as pointer | `new int[]{}` fell through to `.toString()` in Telemetry, producing `[I@3d8c7eba` | Replaced with `Arrays.asList()` so Telemetry's list serializer is used |
| `min_vruntime` never applied | Field existed but the normalization block was missing from `enqueue()` | Added floor-check on entry: `if (vruntime < minVruntime) setVruntime(minVruntime)` |
| N-thread PetersonLock broken | Used per-thread `turn[]` array instead of a shared `victim[]` array | Replaced with correct Filter Lock algorithm from Herlihy & Shavit Ch. 2 |
| `matchFinished()` race | Non-volatile score fields read without a lock | Made `team1Score` and `team2Score` `volatile` |
| Test assertions wrong | Tests used real courts, so scheduler drained 4 philosophers immediately | Unit tests use `new ArrayList<>()` for courts to prevent automatic match scheduling |

---

## How to Run

### Prerequisites

- Java 11+ (`java` and `javac` on your PATH)
- Run from the project root (`430 Midterm/`)

### Compile

All source files need to be compiled together since they cross-reference each other:

```bash
# From the project root
javac -d out Src/*.java UnitTest/*.java
```

### Run the Full Simulation (30 seconds)

```bash
java -cp out SimulationSystem
```

Output:
- Console prints per-thread state transitions and match results
- `logs/telemetry.jsonl` receives all events for visualization replay

### Run Unit Tests

Each test class has its own `main`. Enable assertions with `-ea`:

```bash
# Dining Philosophers: deadlock, starvation, mutual exclusion
java -ea -cp out TestDiningPhilosophers

# CFS Scheduler: enqueue/dequeue, vruntime ordering, concurrent enqueue
java -ea -cp out TestCFSScheduler

# Peterson's Lock: mutex correctness, bounded waiting, stress test
java -ea -cp out TestPetersonsAlgorithm
```

Expected output (all passing):
```
=== Testing Dining Philosophers ===
  ✓ No deadlock detected
  ✓ No starvation detected
  ✓ Mutual exclusion satisfied
✓ All dining tests passed!

=== Testing CFS Scheduler ===
  ✓ Enqueue/dequeue operations work correctly
  ✓ Philosophers are ordered by vruntime
  ✓ Vruntime tracking works
  ✓ Fair scheduling maintained
✓ All scheduler tests passed!

=== Testing Peterson's Algorithm ===
  ✓ Mutual exclusion holds (counter = 2000)
  ✓ Bounded waiting satisfied
  ✓ Tournament tree mutual exclusion holds
  ✓ Stress test passed
✓ All Peterson tests passed!
```

### Inspect Telemetry

The `logs/telemetry.jsonl` file contains one JSON event per line:

```jsonl
{"delay": 0, "eventType": "SYSTEM_INIT", "data": {"n": 8}}
{"delay": 312, "eventType": "THINKING_END", "philosopherId": 3, "data": {}}
{"delay": 315, "eventType": "EATING_START", "philosopherId": 3, "data": {}}
{"delay": 847, "eventType": "QUEUE_UPDATE", "data": [{"id": 3, "vruntime": 0}, ...]}
{"delay": 850, "eventType": "MATCH_START", "courtId": 0, "data": {"team1": [3, 1], "team2": [7, 5]}}
{"delay": 2103, "eventType": "SCORE_UPDATE", "courtId": 0, "data": {"team1Score": 6, "team2Score": 4}}
{"delay": 4891, "eventType": "MATCH_END", "courtId": 0, "data": {"winners": [3, 1], "losers": [7, 5], "score": "11-8"}}
```

This file can be fed into a visualization tool for timeline replay of the full simulation.

---

## Design Decisions

**Why `wait()`/`notifyAll()` instead of `Semaphore` or `CountDownLatch`?**
The assignment requires demonstrating monitor-based synchronization. Using `wait()`/`notifyAll()` directly on philosopher objects makes the state machine explicit and avoids hiding the synchronization logic inside library abstractions.

**Why is `PetersonLock` a spin lock?**
Peterson's algorithm is a busy-wait algorithm by design — it demonstrates software mutual exclusion without any OS support. `Thread.yield()` reduces wasted CPU cycles while preserving the pure software guarantee.

**Why do losers re-queue instead of returning to dining?**
This models a "sore loser" rule: losing teams immediately re-enter competition. The CFS scheduler ensures that even chronic losers eventually get priority as their `vruntime` accumulates — they won't play forever, but they will get back in line fairly.
