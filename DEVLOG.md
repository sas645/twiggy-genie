# Dev log

One entry per task or fix. The walkthrough asks what broke, how you fixed it, and where AI helped: answer it
here as you go.

## Template

### YYYY-MM-DD HH:MM · T0X <task name>
- **Changed:** <files / classes, one line each>
- **Broke:** <what went wrong, or "nothing">
- **Fixed by:** <the fix and why it works>
- **AI helped with:** <what Claude Code wrote or suggested; what you changed by hand>
- **Commit:** <hash>

---

### 2026-12-21 · Planning (before any code)
- **Changed:** plan, domain rules, golden test files, CLAUDE.md
- **Broke:** the prototype's search matched words across the dish name and restaurant name, so "Butter Chicken"
  at a restaurant called "Biryani …" counted as chicken biryani in Delhi, where none exists.
- **Fixed by:** query words must all match within the dish name or within the cuisine; `restaurant_name` is a
  separate filter; `search.json` locks it in.
- **AI helped with:** Claude analysed the dataset, wrote the Python rules prototype and generated the golden files.
