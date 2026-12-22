---
name: where-are-we
description: Start-of-session check. Report in plain sentences where the project stands, from TASKS.md, DEVLOG.md and git.
disable-model-invocation: true
---

Read only these, nothing else:
1. `docs/TASKS.md`: which tasks are ticked and which is next.
2. The last two entries of `DEVLOG.md`, including any "Stopped at" note.
3. The output of `date`, `git status --short` and `git log --oneline -8`.
4. The output of `python .claude/skills/where-are-we/hours.py`: hours left until the deadline, and hours of work in
   the unticked tasks. Use its numbers as they are; don't work them out in your head.

Then tell me in plain sentences: what's done, anything uncommitted, the next task and what it's for, the hours
left until Sat 26 Dec 16:00 IST, and whether we're ahead of or behind the schedule in the headings of
`docs/TASKS.md`. If there is uncommitted work, say what to do with it first. Otherwise end with: "Run /next-task".
