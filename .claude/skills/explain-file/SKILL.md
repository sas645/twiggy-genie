---
name: explain-file
description: Explain a source file the way an interviewer would probe it, then quiz me on it, to prepare for the code walkthrough.
disable-model-invocation: true
argument-hint: "[file path]"
---

For the file I name ($ARGUMENTS), or the main file we just changed:

1. In 5 lines: what the file is for and where it sits in the request flow (`ARCHITECTURE.md`).
2. Walk through it block by block in plain words: what each method does and why it's written that way.
   Point out any line that is clever, surprising or unused, and suggest a simpler version if one exists.
3. Ask me 3 questions an interviewer might ask about this file, one at a time, and tell me what a strong
   answer would include after I reply.
