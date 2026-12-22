---
name: next-task
description: Pick the next unchecked task in docs/TASKS.md, plan it, wait for my OK, build it test-first, then teach it back.
disable-model-invocation: true
argument-hint: "[task id, optional]"
---

1. Read `docs/TASKS.md` and take the first unchecked task, or the one I name here: $ARGUMENTS
2. Read only the docs that task needs. For golden files, read `testdata/golden/README.md` and the first case of
   each related file (`jq '._about, .cases[0]' <file>`, or `node -e` without jq), never a whole file.
3. Give me the plan: what this task adds and why we need it, the files and classes to create or change, which
   golden files the tests load, how we'll know it's done (the task's "done when"), and questions where you're
   unsure. Wait for my OK.
4. After my OK: small steps, failing test first where golden files exist, `./mvnw -q test`, then a short diff
   summary (each file changed, one line each).
5. When "done when" is met: explain what we built, how it works and which rule it enforces. Ask me one check
   question and wait for my answer. Tick the box in `docs/TASKS.md`. Propose a one-line commit message and
   commit after my OK: that line only, no `Co-Authored-By` or Claude footer.
6. If the task touched the backend, tell me it's ready for me to push from my own terminal (Render deploys from
   main). Never push yourself. Once I say it's pushed, offer a deploy check: `/api/health`, a fresh eval token, one MCP call on
   the live URL. Then remind me: `/quiz-me`, then `/devlog`.
