---
name: stuck
description: Structured debugging for a failing test, build or deploy. Diagnose first; change no code until I pick a fix.
disable-model-invocation: true
argument-hint: "[error text or failing test name]"
---

The problem: $ARGUMENTS

1. Reproduce it with the smallest command (one test class, one curl, one build step). Show only the lines that
   matter.
2. Explain the error in plain words: what went wrong and where.
3. Give up to 3 likely causes, most likely first, each with a one-line check that confirms or rules it out.
   Run the cheap checks.
4. If a Spring Boot 4.2, Spring AI 2.1 or MCP API is involved, read the official docs page before proposing a
   fix, and name the page.
5. Propose the smallest fix and say what it could break. Wait for my OK before editing.
6. After the fix: rerun the failing test and the related golden tests, then fill the "Broke" and "Fixed by"
   lines for this task in `DEVLOG.md`.
Never make a failure go away by weakening, skipping or deleting a test, or by editing a golden file.
