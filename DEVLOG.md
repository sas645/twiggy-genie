# Dev log

One entry per task or fix. The walkthrough asks what broke, how you fixed it, and where AI helped: answer it
here as you go.

## Template

```markdown
### YYYY-MM-DD HH:MM · T0X <task name>
- **Changed:** <files / classes, one line each>
- **Broke:** <what went wrong, or "nothing">
- **Fixed by:** <the fix and why it works>
- **AI helped with:** <what Claude Code wrote or suggested; what you changed by hand>
- **Without AI:** <what you wrote, decided or checked yourself>
- **Commit:** <hash>
```

---

### 2026-12-21 · Planning (before any code)
- **Changed:** plan, domain rules, golden test files, CLAUDE.md
- **Broke:** the prototype's search matched words across the dish name and restaurant name, so "Butter Chicken"
  at a restaurant called "Biryani …" counted as chicken biryani in Delhi, where none exists.
- **Fixed by:** query words must all match within the dish name or within the cuisine; `restaurant_name` is a
  separate filter; `search.json` locks it in.
- **AI helped with:** Claude analysed the dataset, wrote the Python rules prototype and generated the golden files.

### 2026-12-22 · Plan review (before any app code)
- **Changed:** the screens (your cart as a steel plate), 10 MCP tools instead of 12, three free Gemini models instead of
  a second provider, a cancel window in the order simulator, and a schedule with commits on all five days.
- **Broke:** in a throwaway test app, held to a tenth of a processor core, the start took 121 s. When a Gemini model was
  busy, Google's library kept retrying it for 15–18 s. A refusal from an MCP tool arrived twice in one answer.
- **Fixed by:** a class cache recorded while the Docker image is built (60 s); a Gemini client that tries once, so the
  next model can answer; refusals thrown with an empty cause, because the MCP library adds the cause's message to the text.
- **AI helped with:** Claude reviewed the plan against the brief, built the test app and drew the screens. A second Claude
  chat reviewed the plan again and noticed that it had commits on only three of the five days.
- **Without AI:** I turned down two screen designs because they looked generic.
- **Commit:** 58d713e and the one after it
