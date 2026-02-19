# AI Development Prompts - Dining Philosophers Pickleball Challenge

This document contains example AI prompts that were used during development of this project, demonstrating the kinds of requests a developer might make for assistance.

---

## Prompt 1: Deadlock Prevention Algorithm

```
I need to implement the Dining Philosophers problem using a monitor pattern 
in Java. I want to prevent deadlock where all philosophers are holding one 
chopstick and waiting for the other. Can you explain how condition variables 
work and show me a pattern that only allows a philosopher to pick up both 
chopsticks if both are available AND neither neighbor is eating?
```

**Context:** This led to the development of `DiningPhilosophers.java` with the monitor-based solution using `ReentrantLock` and `Condition[]` arrays.

---

## Prompt 2: Virtual Runtime Scheduling Logic

```
I need to implement a simplified Completely Fair Scheduler (CFS) for a 
pickleball league. The idea is that each player has a `vruntime` (virtual 
runtime) that starts at 0 and increases as they play matches. The scheduler 
should always pick the 4 players with the lowest vruntime to form the next 
match. Can you help me organize this using a PriorityQueue and explain why 
this ensures fairness?
```

**Context:** This led to the implementation of `CFSScheduler.java` with vruntime-based queue ordering.

---

## Prompt 3: Peterson's Algorithm Without Synchronized

```
I can't use synchronized blocks, locks, or atomic variables for score updates 
in pickleball matches. I need to implement Peterson's Algorithm for mutual 
exclusion using only volatile variables and Thread.yield(). There are 4 
threads (2 teams) trying to update the score concurrently. Should I implement 
the basic 2-thread Peterson's algorithm or would a tournament tree work better 
for N threads?
```

**Context:** This led to the creation of `PetersonLock.java` with both `SimplePetersenLock` (2-thread) and the tournament tree approach for N threads.

---

## Prompt 4: Telemetry JSON Logging Architecture

```
I need to emit events to a JSONL file (one JSON object per line) for 
visualization. The events include: THINKING_START, EATING_START, EATING_END, 
QUEUE_UPDATE, MATCH_START, SCORE_UPDATE, and MATCH_END. Each event needs 
timestamps, philosopher IDs, match data, etc. Can you design a Telemetry 
class that safely writes to a file from multiple threads and provides a 
method to emit events with arbitrary data maps? Please explain the
structure without implementing code.
```

**Context:** This led to the creation of `Telemetry.java` with thread-safe JSON serialization and file I/O.

---

## Prompt 5: Philosopher State Machine Design

```
A philosopher goes through multiple states: THINKING -> HUNGRY -> EATING -> 
QUEUED -> PLAYING -> back to THINKING (or back to QUEUED if they lose). I need 
to model this as a state machine in a Thread subclass. What fields should I 
track (matching results, vruntime, etc.)? How do I coordinate state 
transitions across different subsystems (dining, scheduler, courts)?
Please explain the structure without implementing code.
```

**Context:** This led to the design of `Philosopher.java` with state enums and coordination logic.

---

## Prompt 6: Concurrent Match Simulation

```
I have two pickleball courts running in parallel. Each court has a match with 
4 philosophers (team of 2 vs 2). The match should simulate rally points 
incrementally until one team reaches 11 points. All score updates must be 
protected by Peterson's lock (not synchronized). When a match ends, winners 
go back to eating, losers go back to the queue. How should I structure the 
PickleballCourt thread and coordinate team scoring?
```

**Context:** This led to the implementation of `PickleballCourt.java` with Peterson's lock-based score updates.

---

## Prompt 7: Min-vRuntime Fairness Issue

```
I'm concerned about fairness in my CFS implementation. Can you explain how to 
track the global minimum vruntime and use it to normalize newly-awakened 
philosophers so they don't get unfair priority? Please explain the
structure without implementing code.
```

**Context:** This informed the `min_vruntime` field in `CFSScheduler.java` for fairness normalization.

---

## Prompt 8: Sore Loser Prevention

```
Right now, if a philosopher loses 10 matches in a row, they stay in the queue 
and never get to eat. I want to implement a rule: if a player loses more than
5 times in a row, force them to go back to the dining room and eat before allowing 
them to queue again. How would I implement this tracking and state enforcement?
Please explain the structure without implementing code.
```

**Context:** This informed the analysis section's answer about mandatory dining breaks for frequent losers.

---

## Prompt 9: Thread Safety in Event Logging

```
Multiple philosophers are emitting telemetry events simultaneously (dining, 
queuing, match starts/updates, etc.). If I use FileWriter directly without 
synchronization, events might will corrupt the JSONL file. What's 
the best way to ensure thread-safe writes to a file in Java? Should I use a 
synchronized block, a lock, or a queue? Please explain the
structure without implementing code.
```

**Context:** This led to the synchronized block approach in `Telemetry.emit()`.

---

## Prompt 10: Skill-Based Scheduling Fairness

```
In my simulation, high-skill players (who always win) accumulate vruntime 
differently than low-skill players (who always lose and return to queue). 
This means high-skill players dominate court access. What scheduling 
techniques could I use to make the system fair across skill levels? Should I 
weight vruntime by skill? Or pair similar-skill players together? How do 
real game matchmaking systems handle this? Please explain the
structure without implementing code.
```

**Context:** This informed the analysis section's answer about skill coefficients and dynamic weighting.

---

## Prompt 11: Tournament Tree Peterson's Lock for N Threads

```
The basic Peterson's algorithm works for 2 threads. I need it for 5+ 
philosophers playing concurrently. I've heard of a "tournament tree" approach 
where threads compete in a binary tree of 2-thread Peterson locks. The winning 
thread at each level advances up the tree until one thread holds the lock. 
Can you explain how this works and help me implement it for an arbitrary 
number of threads? Please explain the structure without implementing code.
```

**Context:** This led to the tournament tree implementation in `PetersonLock.java`.

---

## Prompt 12: Main System Coordinator

```
I have three independent subsystems (Dining Philosophers monitor, CFS 
Scheduler, Pickleball Courts). Now I need a main SimulationSystem class that 
creates N philosopher threads and coordinates them through all three phases. 
How should I structure this? Should philosophers be autonomous (implement 
their own state machine in run()), or should the coordinator push them through 
states? What's the cleanest way to manage the lifecycle? Please explain the
structure without implementing code.
```

**Context:** This led to the design of `SimulationSystem.java` with philosopher autonomy and lifecycle management.

---

## Prompt 13: Code Cleaniness
```
Please reformat the code to look clean and readable. Can you add comments at each step of the logic?
```

**Context:** This made my code reformatted to look readable to the professor which easy to steps to follow along with my process.

---

## Prompt 14: AI prompts summary creation
```
Please summarize and document our conversation into a .md file 
```

**Context:** Creation of the AI_PROMPTS.md which summarizes the help I received from AI.