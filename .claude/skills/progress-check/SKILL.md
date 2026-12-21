---
name: progress-check
description: Checkpoint review for Tue night, Wed 12:00 and Wed night. Compares progress with the schedule and says what to cut. Changes nothing.
disable-model-invocation: true
argument-hint: "[live URL, optional]"
---

1. Run `date`. Read `docs/TASKS.md` (ticks, checkpoint notes, cut list) and the schedule table in
   `docs/00_START_HERE.md`.
2. Run `./mvnw -q test` and report only pass and fail counts.
3. If I gave a live URL ($ARGUMENTS), curl `/api/health` and report the status and response time.
4. Reply in at most 10 lines: on track or behind (by how many hours), which parts the hidden tests touch that
   aren't live yet, and what to cut now from the cut list, in its order. The hidden-test surface (T07–T09)
   always comes before Genie polish.
5. Edit nothing. Wait for my decision.
