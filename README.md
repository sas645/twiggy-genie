# Twiggy Genie

Order food from any AI assistant over MCP, safely. Built for India AI Open, Round 2 (AI Engineer · Build).

**Status, 26 Dec (day 5 of 5):** the Commerce API, the MCP tools, Genie and the web pages are live. All 13 safety checks
pass on the live link. The last eval run there passed 25 of 25 requests and broke no food or price rule (the first one: 15 of
25). The chat history came after that run. [Feature status](#feature-status) shows what works.

**Live app:** https://twiggy-genie-2jst.onrender.com (the MCP endpoint is at `/mcp`)

## What it is

- Twiggy Commerce API, a remote MCP server and Genie (a web chat agent) in one Spring Boot app.
- Every safety rule (allergens, diet, closed restaurants, ₹2,000 second confirmation, confirmation ids) is
  enforced in code under the MCP tools, so any client gets the same protection.
- Genie reaches the tools through the same MCP endpoint and only places an order on the user's own "yes".

## Test logins

- **Automated tests / MCP clients:** get a token from `POST /api/eval/token` (below); no sign-up needed.
- **Web app (Genie), quickest:** press "Try it as a guest" on the start page.
- **Web app (Genie), with your own login:** sign up with any email and a password of 8 characters or more.

The free server sleeps when nobody uses it, so the very first page can take about a minute.

## Things to try in the chat

- "Dinner for 4 under ₹1,200, one is Jain": one kitchen, a dish for everyone, and a total that never goes above the limit.
- "A dosa in 5 minutes": nothing is that quick, so Genie offers the quickest time that exists as a button.
- Add a dish, then type "undo", "go back" or "my usual". Add a dish of a second restaurant and see the two choices.
- "I'm allergic to mustard": restaurants give no data on it, and Genie says so.
- Order for more than ₹2,000: it needs two yeses.
- With a dish in the cart, press "Order with friends", and open the link in a private window as somebody else.
- "Mujhe mungfali se allergy hai, koi chaat dikhao": peanuts are off the table for the whole chat.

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

Two runs of the same 25 requests on the live link, both on 26 Dec 2026. The checks are code; no AI judges the answers.

| Metric | Run 1, 01:15 (commit 6d1ceb5) | Run 2, 21:24 (commit f11096e) |
|---|---|---|
| Task success | 15 of 25 (60%) | 25 of 25 (100%) |
| Constraint violations | 0 | 0 |
| Tool calls per task | 2.6 | 4.3 |
| Time per AI turn | half within 6.0 s, 95% within 12.2 s | half within 5.4 s, 95% within 12.5 s |
| Time per task, without the script's pauses | half within 10.7 s, 95% within 25.8 s | half within 11.2 s, 95% within 18.5 s |
| Tokens | 267,571 in, 2,974 out | 449,950 in, 2,818 out |
| Cost at list price | $0.0861, $0.00344 per task | $0.1412, $0.00565 per task |
| Free tier bill | ₹0 | ₹0 |
| Models that answered | gemini-3.5-flash-lite (37 turns), gemini-3.1-flash-lite (4) | gemini-3.5-flash-lite (39 turns), gemini-3.1-flash-lite (2) |

What failed in run 1: when the person said "anything that fits my profile is fine", Genie asked again instead of choosing (9
times), and once it asked two questions at the same time. New rules in the prompt fixed that.

What these numbers don't show: the 25 requests are 13 different sentences, some of them repeated for other test users. I changed the
prompt after seeing run 1 on the same requests, and one run can be lucky. A finished task also costs more: Genie now takes more
steps, so run 2 used about two thirds more tokens.

In Hinglish: 11 of 12 requests of my own passed on the live link (26 Dec, 22:29), with no rule broken. The one that failed got the right
food but an English answer. Reading the answers also showed that the code didn't understand "mungfali se allergy"; it does now.

Reproduce: `python evals/run_evals.py --base-url https://twiggy-genie-2jst.onrender.com`, in Hinglish with
`--intents evals/hinglish.json --golden evals/hinglish.json`. History: `EVAL_LOG.md`.
The safety rules alone, without any AI and in seconds: `python evals/mcp_smoke.py --base-url https://twiggy-genie-2jst.onrender.com`.

## Feature status

✅ works on the live link · 🟡 partly · ❌ not yet

| Item | Status | Notes |
|---|---|---|
| M1 Auth and profile | 🟡 | guest login and the API work live; sign-up not tried on the live page yet |
| M2 Commerce API (filters, ETA, lifecycle, closed rules) | ✅ | checked live by the smoke script |
| M3 MCP server (8 tools, per-user auth, confirmation id) | ✅ | the 8 tools and 3 more; the smoke script checks them live, `plan_meal` was tried live in the chat |
| M4 Genie (multi-turn, one clarifying question, yes before ordering) | ✅ | all 25 eval requests passed in run 2, results above |
| M5 Guardrails in code (allergen, diet, ₹2,000, injections) | ✅ | checked live; no rule broken in 25 eval requests |
| M6 Evals (at least 25 intents) | ✅ | two runs of 25 requests on the live link, results above |
| G1 Streaming + tool-call trace | ✅ | each step shows the tool's name, a click shows what was sent |
| G2 Preference memory | ✅ | "my usual" repeats the last order, also in a new chat; Genie knows what you order most often. When you come back, Genie shows your last order or the chat you left, and "History" has all your orders and chats |
| G3 Live tracking in chat | ✅ | the card beside the chat asks for the status every 5 seconds and moves on by itself; "where is my food?" works too |
| Bonus: Hinglish / voice / time of day / group orders | 🟡 | Hinglish: 11 of 12 requests passed live, one got an English answer. After that run I added a choice on "My plate" that makes Genie always answer in Hinglish; English is the default (tried in one chat on the live link). Refusals from the shop stay in English, word for word the same in every app. Group orders: friends open a link and add dishes, checked against their food rules and the host's; played live with three test users. Genie knows the time of day. Planning a meal for a group works live. The microphone button (where the browser can do it; Chrome sends the sound to Google) is not tried with a real voice. |

## AI usage log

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
