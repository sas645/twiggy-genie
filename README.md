# Twiggy Genie

Order food from any AI assistant over MCP, safely. Built for India AI Open, Round 2 (AI Engineer · Build).

**Status, 26 Dec (day 5 of 5):** the Commerce API, the MCP tools, Genie and the web pages are live. All 13 safety checks
pass on the live link. The first eval run there passed 15 of 25 requests and broke no food or price rule; I'm improving Genie
now. [Feature status](#feature-status) shows what works.

**Live app:** https://twiggy-genie-2jst.onrender.com (the MCP endpoint is at `/mcp`)

## What it is

- Twiggy Commerce API, a remote MCP server and Genie (a web chat agent) in one Spring Boot app.
- Every safety rule (allergens, diet, closed restaurants, ₹2,000 second confirmation, confirmation ids) is
  enforced in code under the MCP tools, so any client gets the same protection.
- Genie reaches the tools through the same MCP endpoint and only places an order on the user's own "yes".

## Test logins

These work once the current build is deployed.

- **Automated tests / MCP clients:** get a token from `POST /api/eval/token` (below); no sign-up needed.
- **Web app (Genie), quickest:** press "Try it as a guest" on the start page.
- **Web app (Genie), with a login:** demo account `<demo email>` / `<demo password>`: a throwaway test account on the live
  site, vegetarian, peanut allergy, Bengaluru, budget ₹500. Or sign up with any email.

## Things to try in the chat

- "Dinner for 4 under ₹1,200, one is Jain": one kitchen, a dish for everyone, and a total that never goes above the limit.
- "A dosa in 5 minutes": nothing is that quick, so Genie offers the quickest time that exists as a button.
- Add a dish, then type "undo", "go back" or "my usual". Add a dish of a second restaurant and see the two choices.
- "I'm allergic to mustard": restaurants give no data on it, and Genie says so.
- Order for more than ₹2,000: it needs two yeses.

## Get a test token

```bash
curl -X POST https://twiggy-genie-2jst.onrender.com/api/eval/token \
  -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
# → {"token":"tw_..."}  use it as: Authorization: Bearer tw_...
```

Signed-in users can also make a personal key on their profile page ("My plate"), with the text to paste into each app.

Quick check that the MCP server answers (no client needed):

```bash
curl -X POST https://twiggy-genie-2jst.onrender.com/mcp -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

## Connect an MCP client

- **MCP Inspector:** `npx @modelcontextprotocol/inspector` (Node 24.22+; on older Node add `@v1-latest`) →
  Streamable HTTP → URL above → header `Authorization: Bearer <token>`.
- **Claude Desktop** (`claude_desktop_config.json`):

  ```json
  {"mcpServers": {"twiggy": {"command": "npx",
    "args": ["-y", "mcp-remote", "https://twiggy-genie-2jst.onrender.com/mcp", "--no-oauth", "--header", "Authorization:${AUTH_HEADER}"],
    "env": {"AUTH_HEADER": "Bearer <token>"}}}}
  ```
- **Claude custom connector:** if your Add custom connector dialog has "Request headers" (beta), add
  `Authorization` with the value `Bearer <token>`.
- **Claude Code:** `claude mcp add --transport http twiggy https://twiggy-genie-2jst.onrender.com/mcp --header "Authorization: Bearer <token>"`
- **Cursor:** `{"mcpServers":{"twiggy":{"url":"https://twiggy-genie-2jst.onrender.com/mcp","headers":{"Authorization":"Bearer <token>"}}}}`

## Use the REST API

The Commerce API has the same rules as the MCP tools (endpoint table: `ARCHITECTURE.md`).

```bash
curl -H "Authorization: Bearer $TOKEN" "https://twiggy-genie-2jst.onrender.com/api/restaurants?cuisine=chinese&veg_only=true&max_price=300"
curl -X POST -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"dish_id":"D0001","quantity":1}' https://twiggy-genie-2jst.onrender.com/api/cart/items
```

## Tools

`search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`, `preview_order`, `place_order`, `track_order`,
`cancel_order`, plus `update_cart_item` ("swap the paneer" needs it), `get_profile` and `plan_meal` (a dish for everyone in a
group, from one kitchen and within one total).
Contract: `docs/MCP_TOOLS.md`.

## Eval results

Run 1, 26 Dec 2026, 01:15, on the live link (commit 6d1ceb5). The checks are code; no AI judges the answers.

| Metric | Result |
|---|---|
| Task success | 15 of 25 (60%) |
| Constraint violations | 0 |
| Tool calls per task | 2.6 |
| Time per AI turn | half within 6.0 s, 95% within 12.2 s |
| Time per task, without the script's pauses | half within 10.7 s, 95% within 25.8 s |
| Tokens | 267,571 in, 2,974 out |
| Cost at list price | $0.0861, that is $0.00344 per task. Free tier bill: ₹0 |
| Models that answered | gemini-3.5-flash-lite (37 turns), gemini-3.1-flash-lite (4 turns) |

What failed: when the person said "anything that fits my profile is fine", Genie asked again instead of choosing (9 times), and
once it asked two questions at the same time. The prompt is changed since; the next run will show whether that helped.

Reproduce: `python evals/run_evals.py --base-url https://twiggy-genie-2jst.onrender.com`. History: `EVAL_LOG.md`.
The safety rules alone, without any AI and in seconds: `python evals/mcp_smoke.py --base-url https://twiggy-genie-2jst.onrender.com`.

## Feature status

✅ works on the live link · 🟡 partly · ❌ not yet

| Item | Status | Notes |
|---|---|---|
| M1 Auth and profile | 🟡 | guest login and the API work live; sign-up not tried on the live page yet |
| M2 Commerce API (filters, ETA, lifecycle, closed rules) | ✅ | checked live by the smoke script |
| M3 MCP server (8 tools, per-user auth, confirmation id) | ✅ | the 8 tools and 3 more; the first ten checked live by the smoke script |
| M4 Genie (multi-turn, one clarifying question, yes before ordering) | 🟡 | works live, but often asks again instead of choosing (eval run 1) |
| M5 Guardrails in code (allergen, diet, ₹2,000, injections) | ✅ | checked live; no rule broken in 25 eval requests |
| M6 Evals (at least 25 intents) | ✅ | 25 requests on the live link, results above |
| G1 Streaming + tool-call trace | ✅ | each step shows the tool's name, a click shows what was sent |
| G2 Preference memory | ❌ | written: "my usual" repeats the last order, and Genie knows what you order most often; not tried on the live link yet |
| G3 Live tracking in chat | ❌ | written: the card beside the chat follows the order; not tried on the live link yet |
| Bonus: Hinglish / voice / time of day / group orders | 🟡 | Genie answers in Hinglish, in run 1 too often; it knows the time of day. Written, not tried live: voice (where the browser can do it; Chrome sends the sound to Google) and meals for a group. No shared link for group orders |

## AI usage log

<!-- Draft. T14: rewrite from DEVLOG.md so it says what really happened: models used, what Claude wrote, what I
     changed, and that Claude also reviewed the plan, quizzed me and ran practice interviews. -->

- **Planning (21–22 Dec):** Claude (chat) analysed the dataset and drafted the plan in `docs/`, the Python
  reference rules in `tools/reference-rules/` and the golden test files in `testdata/golden/`.
- **Build (22–26 Dec):** Claude Code wrote the Java code, the React pages, the tests, the eval scripts and these documents.
  On 25 Dec I asked it to finish the remaining tasks in one go. Per-task detail, including what broke: `DEVLOG.md`.
- **Screens and pictures (22 Dec):** the look was designed with Claude. The steel plate, the cloth and the 46 dish pictures are
  3D renders made by a Python script Claude wrote, with the free renderer Mitsuba 3. They aren't photos of real food.
- **Where I didn't use AI:** I created the GitHub repo and the Render account, and pushed the code. I turned down two screen
  designs because they looked generic. I decided that a new delivery address needs a new yes, even after the preview.
- **In the product:** Genie runs on free Gemini models, three of them tried in order. On the free tier
  Google may use prompts to improve its products, so please don't type private details.

## Setup (run locally)

You need Java 21 or newer and Node 24. Copy `.env.example` to `.env` and fill it in. Run `./mvnw spring-boot:run` in one
terminal and `cd frontend && npm install && npm run dev` in a second one, then open http://localhost:5173.
To try the server without a database of your own, run `./mvnw spring-boot:test-run`: it uses an empty one in memory.
Tests: `./mvnw test` (includes every golden case in `testdata/golden/`).

## Architecture

See `ARCHITECTURE.md`.
