# Dining Philosophers Pickleball Challenge - Analysis

## Question 1: The "Sore Loser" Loop

**Question:** Losers return immediately to the queue. If a player loses 10x in a row, they never Eat. How would you force a "Dinner Break"?

**Answer:**

To prevent the Sore Loser scenario, track consecutive losses for each philosopher. If a player loses more than a threshold number of times (e.g., 3-5 losses), they must return to the dining room and successfully eat before re-queuing. Implement this by adding a `consecutiveLosses` field to the Philosopher class and checking it after each match. When the threshold is exceeded, the philosopher transitions to the EATING state instead of QUEUED, and the counter resets after eating. This ensures fairness by preventing permanent starvation due to bad luck while periodic dinner breaks also maintain resource balancing at the dining table.

---

## Question 2: Skill Coefficients

**Question:** If High-Skill players always Win, they cycle to Dining often. Do Low-Skill players (who always Queue) end up monopolizing the courts?

**Answer:**

High-Skill players paradoxically dominate, not Low-Skill players. High-Skill players spend less time in queue because they win and return quickly to eating, earning lower average vruntime. Low-Skill players lose constantly but still accumulate vruntime from playing, so they stay in queue longer. This means high-skill players always appear at the front of the queue with lowest vruntime. To fix this, implement dynamic vruntime weighting based on skill level, pair similar-skilled players together, or enforce minimum dining frequency independent of wins. Tracking global `min_vruntime` also helps boost recently-awakened players temporarily.

---

## Question 3: "Rip Van Winkle"

**Question:** A player sleeps (Thinks) for 1 hour. They return with `vruntime=0`. Do they dominate the court until they catch up? (Hint: `min_vruntime`)

**Answer:**

Without `min_vruntime`, a player who thinks for one hour returns with vruntime=0 while others have high vruntime, letting them monopolize courts unfairly. The solution is to track the minimum vruntime across all philosophers and assign newly-awakened players to this baseline instead of absolute zero. This anchors them to the current system state rather than granting unfair advantage. The implementation in CFSScheduler checks if a philosopher is waking from sleep and sets their vruntime to `current_min_vruntime`. This ensures all queue members compete fairly regardless of sleep history.

---