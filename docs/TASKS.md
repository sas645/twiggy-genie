# Task list (submit Thu 24 Dec, 20:00 IST)

Work top to bottom. Tick a box only when its "done when" is true **on the live URL** where it says so.
Deploy at the end of every task that touches the backend.

**The hours are yours, not Claude's:** reading the plan, reviewing the code until you can explain it, deploying,
testing. They add up to 29.25. From Tue 16:00 to Thu 20:00 there are about 27 after sleep and meals, so the plan is
about two hours too big: use the cut list at the bottom from Wednesday night on. The official close is Sat 26 Dec,
23:59, so there is a safe fallback: **Fri 25 Dec, 14:00**. Decide at the Thursday 14:00 gate.
After T02, compare real hours with planned hours.

**Half of the score is the walkthrough.** After every task, say in three sentences what it does, how it works and
why it's built that way. Save them under the task's name in `notes/WALKTHROUGH_PREP.md`.

## Which Claude skill for which part

| Part | Skill |
|---|---|
| Every task | `/next-task` to start it, then `/quiz-me` and `/devlog` |
| Starting the app and trying it like a user | `/run` (T00, T01, T10, T11) |
| The screens | `frontend-design`, with the finished design open (T11) |
| Code quality | `/code-review medium` at the end of each day, `/simplify` once in T14 |
| Security | `/security-review` after T09 and again in T14 |
| Errors | `/stuck` |
| Learning the code | `/explain-file` every night, `/mock-walkthrough` before Submit |

## Tue 22: prove the risky parts, then data and accounts

- [ ] **T00 Skeleton and live URL** (1.25 h)
  Spring Boot 4.2 + Maven + Java 21 in the repo root; React + Vite + MUI in `frontend/`; the Dockerfile from
  `docs/HOSTING_FREE.md`; `GET /api/health` → `{"status":"ok"}` (no database). Add `.gitattributes` with
  `mvnw text eol=lf`: with Windows line endings the script fails inside Docker. The route that serves React for unknown
  paths must skip `/api/**`, `/mcp` and `/.well-known/**`: MCP clients probe those and need a real 404 or 405, not our
  HTML page. Deploy to Render free (Docker, same region as Neon, health check path `/api/health`, ignored paths
  `docs/**` and `*.md`); set up the cron-job.org keep-alive.
  *Done when:* the live URL answers `/api/health` and serves the React page, and the start-up time from Render's log is
  in DEVLOG. Every redeploy and wake-up costs that time. Over 90 s: plan B in `docs/HOSTING_FREE.md`.
- [ ] **T01 MCP and Gemini smoke test** (0.5 h) The settings and code are already proven (`docs/MCP_TOOLS.md`).
  Add `spring-ai-starter-mcp-server-webmvc`, one tool `get_profile` returning a fixed profile, the `Accept` filter, and a
  security filter on `/mcp` that accepts one dev token from env `MCP_DEV_TOKEN`. Start `evals/mcp_smoke.py` with its first
  five checks (`docs/EVALS.md`). Deploy. Then one throwaway test with the real Gemini key.
  *Done when:*
  - `mcp_smoke.py` passes against the live URL: 401 without a token, `GET /mcp` → 405,
    `/.well-known/oauth-protected-resource` → 404, both schemas listed, a refusal arrives as `isError: true`;
  - the tool runs on the live URL from two real clients: MCP Inspector, plus Claude Desktop (through `mcp-remote`),
    Claude Code or Cursor;
  - each of the three Gemini models calls one tool and answers, and its limits from AI Studio are in `docs/HOSTING_FREE.md`.
    `gemini-3.8-flash` is free too: if its daily limit is higher than the third model's, use it instead.

  If a client fails, try `protocol=STREAMABLE` before anything else, and note the result in DEVLOG.
- [ ] **T02 Schema, seed and description cleaning** (2 h) Flyway `V1__init.sql` from `ARCHITECTURE.md`
  (those column types are tried on H2); a seeder that loads `data/*.json` once (keeping ids R001/D0001) and stores raw +
  clean descriptions. *Done when:* a JUnit test reproduces `testdata/golden/sanitize.json` (exactly 8 flagged).
- [ ] **T03 Auth, profile, tokens** (2 h) Sign-up / login (BCrypt, 8–72 characters). **One token type for everything:** a
  random 32-byte opaque token from sign-up, login, `POST /api/eval/token` and the "Connect apps" page, stored only as
  SHA-256 with an expiry (logout deletes it); no JWT. The browser gets it as an `HttpOnly`, `Secure`, `SameSite=Strict`
  cookie, everyone else sends `Authorization: Bearer`; `/mcp` reads the header only. The same error for a wrong email
  and a wrong password; 10 wrong tries per email in 15 minutes. "Try it as a guest" uses the eval user's code. Profile
  read/update: text address, one of the 6 cities (coordinates = city centre), diet, allergens, budget.
  `POST /api/eval/token` answers HTTP 200 with exactly `{"token": "..."}` and ignores fields it doesn't know.
  *Done when:* tests cover the eval token contract, `diet_normalization.json`, `allergen_normalization.json`,
  and user A can't read user B's profile.

**Tue night checkpoint:** T00–T03 done.

## Wed 23: everything the hidden tests touch

- [ ] **T04 Dish safety + ETA** (1.5 h) `DishSafety`, `Eta`, an in-memory `Catalog`. Load it in an `ApplicationRunner`, not
  in a constructor (the Docker build starts the app once without a database), and let `/api/health` answer 503 until
  it's loaded. *Done when:* JUnit reproduces `dish_safety.json` and `eta_all_dishes.json` (all 3,000).
- [ ] **T05 Search + menu** (2 h) `CatalogService.search(...)` and `getMenu(...)` exactly as in DOMAIN_RULES, plus
  their REST endpoints (table in `ARCHITECTURE.md`): thin controllers with no rules inside.
  *Done when:* JUnit reproduces all 17 cases in `search.json`, and `GET /api/restaurants` filters on the live URL.
- [ ] **T06 Cart** (1.5 h) add, update, clear, view with warnings: service plus REST.
  *Done when:* JUnit reproduces `add_to_cart.json`.
- [ ] **T07 First MCP tools** (2 h) `search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`,
  `update_cart_item`, `clear_cart`, `get_profile`, `suggest_alternatives`: names, arguments, descriptions, annotations and
  answer rules from `docs/MCP_TOOLS.md`, plus a `tool_calls` audit row per call. Deploy.
  *Done when:* in MCP Inspector on the live URL, D0001 is refused for a jain eval user and added for a
  Bengaluru veg user.

**Wed 18:00 gate:** T04–T07 done. If not, start the cut list now, never the tests.

- [ ] **T08 Orders** (3 h) confirmations (cart hash, 300 s, single use), reconfirmation tokens, atomic place,
  a used id is refused and names its order, lazy simulator, track, cancel: service plus REST; inject a `java.time.Clock` so
  tests can move time. *Done when:* JUnit reproduces all 13 `order_scenarios.json` and `simulator.json`.
- [ ] **T09 Order tools + MCP tests** (1.5 h) `preview_order`, `place_order`, `track_order`, `cancel_order`. JUnit through a
  real MCP client on a random port for what needs a clock or two users: an expired id, another user's order, one full
  order. Everything else goes into `evals/mcp_smoke.py`, which also runs against the live URL. Deploy.
  *Done when:* JUnit passes, all of `mcp_smoke.py` passes on the live URL, and a full order with the ₹2,000 two-step works
  from a real client there.

**Wed night gate: the whole hidden-test surface is live.** T10 waits until this is true.

## Thu 24: Genie, evals, docs, submit

- [ ] **T10 Genie backend** (2.5 h) The client, the wrapper and streaming are already proven (`docs/GENIE_AGENT.md`).
  `POST /api/chat` (SSE); button actions and the commit gate in code; one MCP client per turn with the user's token and
  without `place_order`; `GenieTool`; system prompt; conversations and messages in the database; the "make it two"
  empty-cart check; at most 8 tool calls per turn. On 429: the next model at once → "Genie is busy". A daily cap per user
  and in total, so a public link can't use up the free quota before 31 Jan.
  *Done when:* with `curl` on the live URL, one message searches and fills the cart, and a "yes" after the preview
  places the order.
- [ ] **T11 Genie frontend** (3 h) copy the finished design (link in `notes/PROMPTS.md`; look rules in `CLAUDE.md`; the
  46 dish pictures are ready in `notes/plates/`):
  login / sign-up / guest, profile, chat with visible tool calls and dish pictures, the live cart on your plate, the order
  card, orders, connect apps. Cart and orders load from the REST API when the page opens; while an order is active the page
  asks for its status every 5 seconds.
  *Done when:* on the live URL a new account orders by chat, edits with "make it two", and the order shows PLACED.
- [ ] **T12 Multi-turn, limits, Hinglish** (1 h) swaps via `suggest_alternatives`, ask-vs-act from
  `docs/GENIE_AGENT.md`, `SaidLimits` (money, allergens and diet typed in the message), a few Hinglish test messages
  ("kuch spicy chahiye 300 ke andar").
  *Done when:* "order something spicy under ₹300 that arrives in 30 minutes, no peanuts, I'm vegetarian" works on the
  live URL for a new account with an empty profile.
- [ ] **T13 Evals** (2 h) `evals/run_evals.py` per `docs/EVALS.md`, `GET /api/eval/report`. A run takes
  20–25 minutes: use the wait for T14. Google resets the quota at midnight Pacific, **13:30 IST**: do one run before
  that and one after. Run 25 intents (the brief's minimum; `--all` for 40 if quota allows) → fix the top 2 failures →
  run again → `EVAL_LOG.md` + README table.

**Thu 14:00 gate:** open the live link in an incognito window and go through M1–M6. A mandatory item that doesn't
work live scores nothing, so from here fix only those. If one of M1–M6 can't work by 18:00, submit on Friday at 14:00
instead: links lock once you submit, and the rules page accepts submissions until Sat 26 Dec, 23:59.

- [ ] **T14 Ship** (2.5 h) README (live link, test logins, how to get a test token, client configs, REST examples, setup,
  feature status, eval results, an AI usage log that says what really happened), `ARCHITECTURE.md` updated to the real
  code (diagram, data model, trade-offs), GitHub Actions running `./mvnw test`, `/security-review`, a fresh-account test
  of the live link from another browser, `/pre-submit`, tag `v1.0`.
- [ ] **T15 Rehearse, then submit** (1 h) `/mock-walkthrough` *before* pressing Submit: it's one attempt, and it may
  open right away. **Submit by 20:00** with the repo, live link and 3 lines on what you built.

## Cut first if behind (in this order)

1. The guest button, and anything on the Orders and Connect pages beyond "it works"
2. Phone layout beyond "it works on a phone"
3. Diet and allergens typed in the message (keep money: the profile has no such limit. In every sample intent the diet
   and allergens are in the profile as well)
4. The second eval run: re-run only the intents that failed
5. GitHub Actions

Never cut: the golden tests, the guardrails, M1–M6, README, `ARCHITECTURE.md`, the rehearsal.

## Only if ahead (cheapest first)

1. G3 live tracking: the page already polls the order, so add a chat line when its status changes
2. Compare the Gemini models on the same 5 intents and put the best one first in `GEMINI_MODELS`
3. Voice input with the browser's built-in speech recognition (Chrome)
4. G2 "your usual from …"
5. Bare-agent eval run
6. "Use my location" (the rule, with its 40 km check, is already in DOMAIN_RULES)
