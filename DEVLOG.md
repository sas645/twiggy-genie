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

### 2026-12-22 23:22 · T00 Skeleton and live URL
- **Changed:** `HealthController` answers whether the app is awake. `ReactPages` sends the React page for addresses such as
  `/login`, and leaves `/api`, `/mcp` and `/.well-known` to answer a real 404. `WebRoutesTest` checks both (8 tests). Plus
  the React start page and the `Dockerfile`. Live on Render's free plan in Singapore.
- **Broke:** in a local run without a React build, `/` answered 500.
- **Fixed by:** one more condition in `ReactPages`: if there's no built page to send, the answer is 404.
- **Measured:** Java starts in 15 s on Render (0.1 CPU, class cache on). The first deploy took 2 minutes.
- **AI helped with:** Claude wrote the code and the tests from `docs/TASKS.md` and filled in Render's form.
- **Without AI:** I created the GitHub repo and the Render account, and pushed.
- **Commit:** b960004

### 2026-12-23 20:10 · T01 to T05 Database, sign-in, first MCP tools, safety check, search
- **Changed:** `V1__init.sql` creates all tables and `CatalogLoader` fills them once. `AccountService` and `TokenService` do
  sign-up, login and tokens. `ToolRunner` runs every MCP tool with the user from the token. `DishSafety` checks diet and
  allergens. `CatalogService` does search and menus. `evals/mcp_smoke.py` checks the server from outside.
- **Broke:** broken JSON sent to `/mcp` came back with a Java stack trace. Changing only the city in a profile deleted the
  allergens. A search for "paneer dishes" found nothing. Logout didn't end a bearer key.
- **Fixed by:** a Jackson mixin that lets only the error out; missing profile fields stay as they were; filler words are
  removed before the plural is cut off (in the Python prototype too); logout reads the header as well.
- **Still open:** `Eta` (the travel time) isn't written yet, so search and menus don't work. Nothing of this is deployed.
- **AI helped with:** Claude wrote this code and its tests, and found the four bugs by trying the app and reviewing the code.
