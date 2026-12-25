# Twiggy Genie

Order food from any AI assistant over MCP, safely. Built for India AI Open, Round 2 (AI Engineer · Build).

**Status, 25 Dec (day 4 of 5):** all parts are written: the Commerce API, the ten MCP tools, Genie and the web pages. The live
link still runs the skeleton of 22 Dec. Two things are missing before the rest can go live: the travel time formula (search,
menus, carts and orders answer with an error until it's in) and the first run against the real Gemini.
[Feature status](#feature-status) shows what works on the link.

**Live app:** https://twiggy-genie-2jst.onrender.com (the MCP endpoint will be at `/mcp`)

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

## Get a test token

```bash
curl -X POST https://twiggy-genie-2jst.onrender.com/api/eval/token \
  -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
# → {"token":"tw_..."}  use it as: Authorization: Bearer tw_...
```

Signed-in users can also make a personal key on their profile page ("Your plate"), with the text to paste into each app.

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
`cancel_order`, plus `update_cart_item` ("swap the paneer" needs it) and `get_profile`.
Contract: `docs/MCP_TOOLS.md`.

## Eval results

No run against the real AI yet, so there are no numbers here. The script itself is tried out: against a stand-in that gives
fixed answers it runs all 40 intents, and it notices runs that I broke on purpose.
<!-- paste the table from evals/results/<latest>.md -->

| Metric | Value |
|---|---|
| Task success (of N intents, at least 25) | |
| Constraint violations | |
| Avg tool calls per task | |
| Latency p50 / p95 per turn | |
| Cost | |

Reproduce: `python evals/run_evals.py --base-url https://twiggy-genie-2jst.onrender.com`. History: `EVAL_LOG.md`.
The safety rules alone, without any AI and in seconds: `python evals/mcp_smoke.py --base-url https://twiggy-genie-2jst.onrender.com`.

## Feature status

✅ works on the live link · 🟡 partly · ❌ not yet

| Item | Status | Notes |
|---|---|---|
| M1 Auth and profile | ❌ | API and pages written and tested, not deployed yet |
| M2 Commerce API (filters, ETA, lifecycle, closed rules) | ❌ | written, not deployed yet; waits for the travel time formula |
| M3 MCP server (8 tools, per-user auth, confirmation id) | ❌ | all 10 tools written, not deployed yet; most wait for the travel time formula |
| M4 Genie (multi-turn, one clarifying question, yes before ordering) | ❌ | written and tested with a stand-in for Gemini; not deployed yet |
| M5 Guardrails in code (allergen, diet, ₹2,000, injections) | ❌ | written under the tools and in Genie, not deployed yet |
| M6 Evals (at least 25 intents) | ❌ | the script is ready, no real run yet |
| G1 Streaming + tool-call trace | ❌ | written: each step shows the tool's name, a click shows what was sent; not deployed yet |
| G2 Preference memory | ❌ | not built |
| G3 Live tracking in chat | ❌ | written: the card beside the chat follows the order; not deployed yet |
| Bonus: Hinglish / voice / time of day / group orders | ❌ | Genie's prompt covers Hinglish and the time of day, not tried with the real AI yet; no voice, no group orders |

## AI usage log

<!-- Draft. T14: rewrite from DEVLOG.md so it says what really happened: models used, what Claude wrote, what I
     changed, and that Claude also reviewed the plan, quizzed me and ran practice interviews. -->

- **Planning (21–22 Dec):** Claude (chat) analysed the dataset and drafted the plan in `docs/`, the Python
  reference rules in `tools/reference-rules/` and the golden test files in `testdata/golden/`.
- **Build (22–26 Dec):** Claude Code wrote the Java code, the React pages, the tests, the eval scripts and these documents.
  On 25 Dec I asked it to finish the remaining tasks in one go. Per-task detail, including what broke: `DEVLOG.md`.
- **Screens and pictures (22 Dec):** the look was designed with Claude. The steel plate, the cloth and the 46 dish pictures are
  3D renders made by a Python script Claude wrote, with the free renderer Mitsuba 3. They aren't photos of real food.
- **Where I didn't use AI:** the "Without AI" lines in `DEVLOG.md`. I'll collect them here before I submit.
- **In the product:** Genie runs on free Gemini models, three of them tried in order. On the free tier
  Google may use prompts to improve its products, so please don't type private details.

## Setup (run locally)

You need Java 21 or newer and Node 24. Copy `.env.example` to `.env` and fill it in. Run `./mvnw spring-boot:run` in one
terminal and `cd frontend && npm install && npm run dev` in a second one, then open http://localhost:5173.
To try the server without a database of your own, run `./mvnw spring-boot:test-run`: it uses an empty one in memory.
Tests: `./mvnw test` (includes every golden case in `testdata/golden/`).

## Architecture

See `ARCHITECTURE.md`.
