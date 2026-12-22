---
name: progress-check
description: Checkpoint review for Tue night, Wed 18:00, Wed night and Thu 14:00. Compares progress with the schedule and says what to cut. Changes nothing.
disable-model-invocation: true
argument-hint: "[live URL, optional]"
---

1. Run `date` and `python .claude/skills/where-are-we/hours.py`. Read `docs/TASKS.md` (ticks, checkpoint notes, cut
   list; its headings are the schedule).
2. Run `./mvnw -q test` and report only pass and fail counts.
3. If I gave a live URL ($ARGUMENTS), curl `/api/health` and report the status and response time.
4. Tell me in plain sentences: whether we're on track or behind, which parts the hidden tests touch that aren't
   live yet, and what to cut now from the cut list, in its order. The hidden-test surface (T07–T09) always comes
   before Genie polish. The hours we're behind are the running total next to the last task the script lists that
   should be done by now (none listed: on track). Read that number off; don't add it up yourself.
5. Edit nothing. Wait for my decision.
