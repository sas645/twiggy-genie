# Task list (submit Thu 24 Dec, 20:00 IST)

Work top to bottom. Tick a box only when its "done when" is true **on the live URL** where it says so.
Deploy at the end of every task that touches the backend.

## Mon 21 night / Tue 22 early: prove the risky parts first

- [ ] **T00 Skeleton and live URL** (1.5 h)
  Spring Boot 4.2 + Maven + Java 21 in the repo root; React + Vite + MUI in `frontend/`; multi-stage Dockerfile;
  `GET /api/health` → `{"status":"ok"}` (no database). The dataset is already in `data/`. Deploy to Render free
  (Docker, same region as Neon); set up the cron-job.org keep-alive.
  *Done when:* the live URL answers `/api/health` and serves the React page.
- [ ] **T01 MCP smoke test** (1 h)
  Add `spring-ai-starter-mcp-server-webmvc` with `spring.ai.mcp.server.protocol=STATELESS`, one tool `get_profile`
  returning a fixed profile, and a security filter on `/mcp` that accepts one dev token from env `MCP_DEV_TOKEN`.
  Deploy. Connect from MCP Inspector **and** Claude Desktop (custom connector) or Cursor: the brief names these
  three clients. Claude Code from a separate folder (`claude mcp add --transport http ...`) is a quick extra check.
  *Done when:* the tool runs from two real clients against the live URL. If a client fails, try
  `protocol=STREAMABLE` before anything else, and note the result in DEVLOG.

## Tue 22: data, auth, rules

- [ ] **T02 Schema, seed and description cleaning** (2 h) Flyway `V1__init.sql` from `ARCHITECTURE.md`;
  a seeder that loads `data/*.json` once (keeping ids R001/D0001) and stores raw + clean descriptions.
  *Done when:* a JUnit test reproduces `testdata/golden/sanitize.json` (exactly 8 flagged).
- [ ] **T03 Auth, profile, tokens** (2.5 h) Sign-up / login (BCrypt, JWT), profile read/update, personal API
  tokens (shown once, stored as SHA-256), one filter that accepts a JWT or a token on `/api/**` and `/mcp`,
  `POST /api/eval/token`.
  *Done when:* tests cover the eval token contract, `diet_normalization.json`, `allergen_normalization.json`,
  and user A can't read user B's profile.
- [ ] **T04 Dish safety + ETA** (1.5 h) `DishSafety`, `Eta`, an in-memory `Catalog` loaded at startup.
  *Done when:* JUnit reproduces `dish_safety.json` and `eta_all_dishes.json` (all 3,000).
- [ ] **T05 Search + menu** (2 h) `CatalogService.search(...)` and `getMenu(...)` exactly as in DOMAIN_RULES.
  *Done when:* JUnit reproduces all 17 cases in `search.json`.
- [ ] **T06 Cart** (1.5 h) add, update, clear, view with warnings. *Done when:* JUnit reproduces `add_to_cart.json`.
- [ ] **T07 First MCP tools** (2 h) `search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`,
  `update_cart_item`, `clear_cart`, `get_profile`, `suggest_alternatives`: exact names and arguments from
  `docs/MCP_TOOLS.md`, typed outputs, the JSON error format with hints, annotations, server instructions,
  a `tool_calls` audit row per call. Deploy.
  *Done when:* in MCP Inspector on the live URL, D0001 is refused for a jain eval user and added for a
  Bengaluru veg user.

**Tue night checkpoint:** if T05 isn't done, drop `suggest_alternatives` and `min_rating` polish, not tests.

## Wed 23 morning: orders (everything the hidden tests touch is live by noon)

- [ ] **T08 Orders** (3 h) confirmations (cart hash, 300 s, single use), reconfirmation tokens, atomic place,
  replay returns the same order, lazy simulator, track, cancel; inject a `java.time.Clock` so tests can move
  time. *Done when:* JUnit reproduces all 13 `order_scenarios.json` and `simulator.json`.
- [ ] **T09 Order tools + MCP integration tests** (2 h) `preview_order`, `place_order`, `track_order`,
  `cancel_order`. Integration tests through a real MCP client on a random port: allergen trap, jain + D0001,
  closed R013, place without preview, expired id, cart changed, other user's order, 6 × D0001 two-step,
  R023/R041/R007 descriptions clean. Deploy.
  *Done when:* all pass locally, and a full order with the ₹2,000 two-step works from Claude on the live URL.

**Wed 12:00 milestone: the whole hidden-test surface is live.**

## Wed 23 afternoon and night: Genie

- [ ] **T10 Genie backend** (3.5 h) `POST /api/chat` (SSE), per-request MCP client with the user's token,
  tools minus `place_order`, `TracingToolCallback`, system prompt, conversations and messages in the database,
  the commit gate (button + whole-message yes, second yes above ₹2,000), the "make it two" empty-cart check,
  429 retry → fallback model → "busy".
- [ ] **T11 Genie frontend** (3.5 h) login / sign-up / profile pages; chat with streaming text, a readable
  tool-call trace, a live cart panel and a preview card with a "Place order" button; order status with a
  refresh button. Plain MUI, no custom design.
  *Done when:* on the live URL a new account orders by chat, edits with "make it two", and the order shows PLACED.

**Wed night checkpoint (cut line):** anything not working now gets cut, not finished on Thursday.

## Thu 24: evals, docs, submit

- [ ] **T12 Multi-turn + Hinglish** (1.5 h) swaps via `suggest_alternatives`, ask-vs-act from
  `docs/GENIE_AGENT.md`, a few Hinglish test messages ("kuch spicy chahiye 300 ke andar").
- [ ] **T13 Evals** (3 h) `evals/run_evals.py` per `docs/EVALS.md`, `GET /api/eval/report`. Run all 40 → fix the
  top 2 failures → run again → `EVAL_LOG.md` + README table.
- [ ] **T14 Ship** (2.5 h) README (live link, how to get a test token, client configs, eval results),
  `ARCHITECTURE.md` updated to the real code (diagram, data model, trade-offs), GitHub Actions running `./mvnw test`, a fresh-account test of the live link
  from another browser, tag `v1.0`. **Submit by 20:00** with the repo, live link and 3 lines on what you built.

## Cut first if behind (in this order)

voice · group orders · weather · live tracking pushed into the chat (keep the refresh button) · "your usual" ·
time-of-day suggestions · bare-agent eval · safety-log page

## Only if ahead

G3 live tracking over SSE · G2 "your usual from …" · time-of-day suggestions · bare-agent eval run
