---
name: pre-submit
description: Final audit before submitting on Thu 24 Dec. Checks tests, the live link, docs and secrets, and reports pass or fail. Fixes nothing without asking.
disable-model-invocation: true
argument-hint: "[live URL]"
---

Live URL: $ARGUMENTS

Check each item and report a table: item · pass/fail · evidence (one line each).

Code and tests
1. `./mvnw -q test` passes, and every file in `testdata/golden/` is loaded by at least one test (grep the
   test sources for each file name).
2. A GitHub Actions workflow runs `./mvnw test` on push.
3. `git status` is clean, and `git ls-files .env` prints nothing.
4. No secrets in history: run
   `git log -p | grep -n -i -E "AIza[0-9A-Za-z_-]{30,}|(api[_-]?key|secret|password) *[:=] *[^<$ {]"`
   and look at every hit. Placeholders in `.env.example` are fine; real values are not.

Git history (the graders read it)
4a. `git log --format='%an <%ae>' | sort | uniq -c`: every commit has sas645's identity, and no other name
    or email appears.
4b. `git log --format=%B | grep -i -E "co-authored-by|generated with"` prints nothing.
4c. `git log --date=short --format=%ad | sort | uniq -c`: commits on every day since the repo was created
    (the FAQ asks for commits spread across the days).

Live link
5. `/api/health` answers 200 within a few seconds. If it takes about a minute, Render was asleep: check the
   cron-job.org job.
6. `POST /api/eval/token` with `{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}`
   returns a token (HTTP 200, body exactly `{"token": "..."}`).
6a. With that token, `GET /api/restaurants?veg_only=true&max_price=300` returns filtered results, and
    `POST /api/cart/items` refuses a dish with peanut: the Commerce API is scored apart from MCP.
6b. `python evals/mcp_smoke.py --base-url <live URL>` passes every line.
7. MCP on the live link: ask me to run the MCP Inspector steps from the README with that token and tell you
   the result: tool names match `docs/MCP_TOOLS.md` exactly, every tool shows an output schema, a search returns dishes, a dish with peanut is
   refused with `ALLERGEN_CONFLICT`, and `place_order` without a preview fails with `CONFIRMATION_NOT_FOUND`.
8. The React app loads at `/`, and a brand-new account can sign up, chat an order into the cart and place it. Ask me to repeat 5, 6 and 8 in an
   incognito window (the submit page checks this).

Docs
9. README has everything the submit page lists: setup, `.env.example`, test logins (eval token and a demo
   account that works), feature status (M1–M6, G1–G3, bonus: done / partial / not done, honestly), and the
   AI usage log. Plus the live link, client setup (MCP Inspector, Claude, Claude Code, Cursor), the eval
   table with real numbers, and known limits.
10. `ARCHITECTURE.md` at the repo root has a diagram, the data model and the trade-offs, and matches the code.
10a. Required endpoints and tool names are exact: `POST /api/eval/token`, `/mcp`, and the 8 tool names.
    Grep the code for each.
11. `EVAL_LOG.md` has at least two runs with before and after numbers; `DEVLOG.md` has an entry per task with
    an honest "AI helped with" line.

Then list the failures, most important first, each with the smallest fix. Fix nothing until I say which.

Finally draft the form's "What you built, in 3 lines": what it does, how it's built, what I'd do next. The AI
interview starts from it, so claim nothing the live link doesn't do. The box takes at most 600 characters: save the
draft as `notes/form.txt`, count it with
`python -c "print(len(open('notes/form.txt', encoding='utf-8').read().strip()))"`, and shorten it until the count is
590 or less. Then show it to me with the count.
