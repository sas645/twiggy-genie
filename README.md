# Twiggy Genie

Order food from any AI assistant over MCP, safely. Built for India AI Open, Round 2 (AI Engineer · Build).

**Live app:** https://<your-app>.onrender.com · **MCP endpoint:** https://<your-app>.onrender.com/mcp

## What it is (3 lines for the submission form)

- Twiggy Commerce API, a remote MCP server and Genie (a web chat agent) in one Spring Boot app.
- Every safety rule (allergens, diet, closed restaurants, ₹2,000 second confirmation, confirmation ids) is
  enforced in code under the MCP tools, so any client gets the same protection.
- Genie reaches the tools through the same MCP endpoint and only places an order on the user's own "yes".

## Test logins

- **Automated tests / MCP clients:** get a token from `POST /api/eval/token` (below); no sign-up needed.
- **Web app (Genie):** demo account `<demo email>` / `<demo password>`: a throwaway test account on the live
  site, vegetarian, peanut allergy, Bengaluru, budget ₹500. Or sign up with any email.

## Get a test token

```bash
curl -X POST https://<your-app>.onrender.com/api/eval/token \
  -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
# → {"token":"tw_..."}  use it as: Authorization: Bearer tw_...
```

Signed-in users can also create a personal token on the Settings page.

## Connect an MCP client

- **MCP Inspector:** `npx @modelcontextprotocol/inspector` → Streamable HTTP → URL above → Bearer token.
- **Claude:** Settings → Connectors → Add custom connector → URL above → Request headers →
  `Authorization: Bearer <token>`.
- **Claude Code:** `claude mcp add --transport http twiggy https://<your-app>.onrender.com/mcp --header "Authorization: Bearer <token>"`
- **Cursor:** `{"mcpServers":{"twiggy":{"url":"https://<your-app>.onrender.com/mcp","headers":{"Authorization":"Bearer <token>"}}}}`

## Tools

`search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`, `preview_order`, `place_order`, `track_order`,
`cancel_order`, plus `update_cart_item`, `clear_cart`, `suggest_alternatives`, `get_profile`.
Contract: `docs/MCP_TOOLS.md`.

## Eval results

<!-- paste the table from evals/results/<latest>.md -->

| Metric | Value |
|---|---|
| Task success (40 intents) | |
| Constraint violations | |
| Avg tool calls per task | |
| Latency p50 / p95 per turn | |
| Cost | |

Reproduce: `python evals/run_evals.py --base-url https://<your-app>.onrender.com`. History: `EVAL_LOG.md`.

## Feature status

<!-- fill in honestly from the live link: ✅ works live · 🟡 partial · ❌ not done -->

| Item | Status | Notes |
|---|---|---|
| M1 Auth and profile | | |
| M2 Commerce API (filters, ETA, lifecycle, closed rules) | | |
| M3 MCP server (8 tools, per-user auth, confirmation id) | | |
| M4 Genie (multi-turn, one clarifying question, yes before ordering) | | |
| M5 Guardrails in code (allergen, diet, ₹2,000, injections) | | |
| M6 Evals (40 intents) | | |
| G1 Streaming + tool-call trace | | |
| G2 Preference memory | | |
| G3 Live tracking in chat | | |
| Bonus: Hinglish / voice / time of day / group orders | | |

## AI usage log

- **Planning (21–22 Dec):** Claude (chat) analysed the dataset and drafted the plan in `docs/`, the Python
  reference rules in `tools/reference-rules/` and the golden test files in `testdata/golden/`.
- **Build (22–24 Dec):** Claude Code (Sonnet, Opus for the hardest tasks) wrote code from plans I approved
  step by step; I reviewed each change and answered a check question after every task. Per-task detail,
  including what broke and what I changed myself: `DEVLOG.md`.
- **In the product:** Genie runs on Gemini (Flash-Lite, free tier).

## Setup (run locally)

Copy `.env.example` to `.env` and fill it in, then `./mvnw spring-boot:run` and `cd frontend && npm run dev`.
Tests: `./mvnw test` (includes every golden case in `testdata/golden/`).

## Architecture

See `ARCHITECTURE.md`.
