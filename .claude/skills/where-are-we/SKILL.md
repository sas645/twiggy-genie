---
name: where-are-we
description: Start-of-session check. Report where the project stands from TASKS.md, DEVLOG.md and git, in a few lines.
disable-model-invocation: true
---

Read only these, nothing else:
1. `docs/TASKS.md`: which tasks are ticked and which is next.
2. The last two entries of `DEVLOG.md`, including any "Stopped at" note.
3. The output of `date`, `git status --short` and `git log --oneline -8`.

Reply in at most 6 lines: what's done, anything uncommitted, the next task, hours left until Thu 24 Dec
20:00 IST, and whether we're ahead of or behind the schedule table in `docs/00_START_HERE.md`. If there is
uncommitted work, say what to do with it first. Otherwise end with: "Run /next-task".
