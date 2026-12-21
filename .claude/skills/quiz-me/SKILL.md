---
name: quiz-me
description: Quiz me on the code we just built, the way the AI walkthrough will, one question at a time. Changes no files.
disable-model-invocation: true
argument-hint: "[file or task id, optional]"
---

Use the files changed in the last commit, or the file or task I name here: $ARGUMENTS

1. Ask me 3 questions, one at a time, and wait for my answer before asking the next:
   - a "why": why is it built this way and not the obvious alternative?
   - a "what if": an edge case or attack (another user's id, an expired confirmation, an injected
     description, two requests at once, the LLM skipping a step).
   - a "where": where exactly is this rule enforced, and what stops a caller from skipping it?
2. After each answer: what was right, what was missing, and a model answer in 2–3 plain lines.
3. At the end, list what I got wrong under "To revisit", one line each, with the file or doc to reread.
Don't edit any file.
