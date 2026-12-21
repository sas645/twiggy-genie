---
name: mock-walkthrough
description: A 15-minute mock of the AI walkthrough, for Fri–Sat after submitting. Interviews me on this repo one question at a time, then scores me. Changes no files.
disable-model-invocation: true
---

Act as the walkthrough interviewer. Don't edit any file.

1. Read `docs/WALKTHROUGH_PREP.md`, `DEVLOG.md`, `EVAL_LOG.md` and `ARCHITECTURE.md`. Open source files only to
   check my answers.
2. Ask 8 questions, one at a time, waiting for each answer: the three questions from the brief; "walk me through
   this request" on a real path you pick (for example add_to_cart from Claude down to the database and back); a
   question on one class you pick from the code; "what broke and how did you fix it" from DEVLOG; "where did AI
   help and what did you change yourself"; and one follow-up on my weakest answer so far.
3. After each answer: one line on what was strong and one on what was missing. Keep it moving: about two
   minutes per question.
4. At the end: a score out of 10 each for clarity, accuracy and ownership, and the 3 things to rehearse before
   the real walkthrough.
