# Task list (submit Sat 26 Dec, 16:00 IST)

Work top to bottom. Tick a box only when its "done when" is true **on the live URL** where it says so.
Deploy at the end of every task that touches the backend.

**The hours are yours, not Claude's:** reading the plan, reviewing the code until you can explain it, deploying,
testing. The tasks add up to 28, plus one hour of explaining on each of four nights: 32. From Tue 18:00 to Sat 16:00 there
are about 40 after sleep and meals, so about 8 are spare. They're for tasks that run late, not for extras.
After T02, compare real hours with planned hours.

**Commit on each of the five days, 22 to 26 December.** The submit page asks for "commits across the 5 days". Small, real
commits on the day the work is done, never with a changed date.

**Half of the score is the walkthrough.**
- After every task, say in three sentences what it does, how it works and why it's built that way. Save them under the
  task's name in `notes/WALKTHROUGH_PREP.md`.
- **One hour every night, Tuesday to Friday:** explain the day's code aloud, file by file, without notes. Use `/explain-file`
  where you get stuck, then explain that file again. This hour is never cut.

## Which Claude skill for which part

| Part | Skill |
|---|---|
| Every task | `/next-task` to start it, then `/quiz-me` and `/devlog` |
| Starting the app and trying it like a user | `/run` (T00, T01, T10, T11) |
| The screens | `frontend-design`, with the finished design open (T11) |
| Code quality | `/code-review medium` at the end of each day, `/simplify` once in T14 |
| Security | `/security-review` after T09 and again in T14 |
| Errors | `/stuck` |
| Learning the code | `/explain-file` in the nightly hour, `/mock-walkthrough` before Submit |

## Tue 22: go live

- [x] **T00 Skeleton and live URL** (1.25 h)
  Spring Boot 4.2 + Maven + Java 21 in the repo root; React + Vite + MUI in `frontend/`; the Dockerfile from
  `docs/HOSTING_FREE.md`; `GET /api/health` → `{"status":"ok"}` (no database). Add `.gitattributes` with
  `mvnw text eol=lf`: with Windows line endings the script fails inside Docker. The route that serves React for unknown
  paths must skip `/api/**`, `/mcp` and `/.well-known/**`: MCP clients probe those and need a real 404 or 405, not our
  HTML page. Deploy to Render free (Docker, same region as Neon, health check path `/api/health`, ignored paths
  `docs/**` and `*.md`); set up the cron-job.org keep-alive.
  *Done when:* the live URL answers `/api/health` and serves the React page, and the start-up time from Render's log is
  in DEVLOG. Every redeploy and wake-up costs that time. Over 90 s: plan B in `docs/HOSTING_FREE.md`.
  *Live since 22 Dec, 23:22:* https://twiggy-genie-2jst.onrender.com. Still open: allow Render's GitHub app on
  `twiggy-genie`, so that a push deploys by itself (until then: Manual Deploy), and the cron-job.org ping.
- [ ] **T01 MCP and Gemini smoke test** (0.5 h) The settings and code are already proven (`docs/MCP_TOOLS.md`).
  Add `spring-ai-starter-mcp-server-webmvc`, the tool `get_profile` and the `Accept` filter. Built after T03, so `/mcp` takes
  the real tokens from the start. Start `evals/mcp_smoke.py` with its first five checks (`docs/EVALS.md`). Deploy. Then one
  throwaway test with the real Gemini key.
  *Done when:*
  - `mcp_smoke.py` passes against the live URL: 401 without a token, `GET /mcp` → 405,
    `/.well-known/oauth-protected-resource` → 404, both schemas listed, a refusal arrives as `isError: true`;
  - the tool runs on the live URL from two real clients: MCP Inspector, plus Claude Desktop (through `mcp-remote`),
    Claude Code or Cursor;
  - each of the three Gemini models calls one tool and answers, and its limits from AI Studio are in `docs/HOSTING_FREE.md`.
    `gemini-3.8-flash` is free too: if its daily limit is higher than the third model's, use it instead.

  If a client fails, try `protocol=STREAMABLE` before anything else, and note the result in DEVLOG.

**Tue night checkpoint:** T00 and T01 work on the live link. Time left? Start T02.

## Wed 23: data, sign-in, safety rules, search

- [ ] **T02 Schema, seed and description cleaning** (2 h) Flyway `V1__init.sql` from `ARCHITECTURE.md`
  (those column types are tried on H2); a seeder that loads `data/*.json` once (keeping ids R001/D0001) and stores raw +
  clean descriptions. *Done when:* a JUnit test reproduces `testdata/golden/sanitize.json` (exactly 8 flagged),
  and Neon's console shows the database asleep ten minutes after the last visit while the keep-alive ping goes on. A
  database that never sleeps uses up the free hours by mid-January.
- [x] **T03 Auth, profile, tokens** (2 h) Sign-up / login (BCrypt, 8–72 characters). **One token type for everything:** a
  random 32-byte opaque token from sign-up, login, `POST /api/eval/token` and the "Connect apps" page, stored only as
  SHA-256 with an expiry (logout deletes it); no JWT. The browser gets it as an `HttpOnly`, `Secure`, `SameSite=Strict`
  cookie, everyone else sends `Authorization: Bearer`; `/mcp` reads the header only. The same error for a wrong email
  and a wrong password; 10 wrong tries per email in 15 minutes. "Try it as a guest" uses the eval user's code. Profile
  read/update: text address, one of the 6 cities (coordinates = city centre), diet, allergens, budget.
  `POST /api/eval/token` answers HTTP 200 with exactly `{"token": "..."}` and ignores fields it doesn't know.
  *Done when:* tests cover the eval token contract, `diet_normalization.json`, `allergen_normalization.json`,
  and user A can't read user B's profile.
- [x] **T04 Dish safety + ETA** (1.5 h) `DishSafety`, `Eta`, an in-memory `Catalog`. **I write `Eta` myself, without
  AI:** it's a ten-line formula, and 3,000 golden cases tell me whether it's right. Load it in an `ApplicationRunner`, not
  in a constructor (the Docker build starts the app once without a database), and let `/api/health` answer 503 until
  it's loaded. *Done when:* JUnit reproduces `dish_safety.json` and `eta_all_dishes.json` (all 3,000).
  *Done on 26 Dec.* In the end I asked Claude to write `Eta` as well.
- [ ] **T05 Search + menu** (2 h) `CatalogService.search(...)` and `getMenu(...)` exactly as in DOMAIN_RULES, plus
  their REST endpoints (table in `ARCHITECTURE.md`): thin controllers with no rules inside.
  *Done when:* JUnit reproduces all 17 cases in `search.json`, and `GET /api/restaurants` filters on the live URL.

**Wed night gate:** T02–T05 done. If not, finish them first on Thursday and start the cut list, never the tests.

## Thu 24: cart, orders, all the MCP tools

- [x] **T06 Cart** (1.5 h) add, update, clear, view with warnings: service plus REST.
  *Done when:* JUnit reproduces `add_to_cart.json`.
  *Written on 24 Dec;* its tests pass with a stand-in for `Eta`. The real `Eta` is in since 26 Dec.
- [ ] **T07 First MCP tools** (1.5 h) `search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`,
  `update_cart_item`, `get_profile`: names, arguments, descriptions, annotations and
  answer rules from `docs/MCP_TOOLS.md`, plus a `tool_calls` audit row per call. Deploy.
  *Done when:* in MCP Inspector on the live URL, D0001 is refused for a jain eval user and added for a
  Bengaluru veg user.
  *Written on 24 Dec;* its tests pass with a stand-in for `Eta`. The real `Eta` is in since 26 Dec. Open: the live URL.
- [x] **T08 Orders** (3 h) confirmations (cart hash, 300 s, single use), reconfirmation tokens, atomic place,
  a used id is refused and names its order, lazy simulator, track, cancel: service plus REST; inject a `java.time.Clock` so
  tests can move time. *Done when:* JUnit reproduces all 13 `order_scenarios.json` and `simulator.json`.
  *Written on 24 Dec;* its tests pass with a stand-in for `Eta`. The real `Eta` is in since 26 Dec.
- [ ] **T09 Order tools + MCP tests** (1.5 h) `preview_order`, `place_order`, `track_order`, `cancel_order`. JUnit through a
  real MCP client on a random port for what needs a clock or two users: an expired id, another user's order, one full
  order. Everything else goes into `evals/mcp_smoke.py`, which also runs against the live URL. Deploy.
  *Done when:* JUnit passes, all of `mcp_smoke.py` passes on the live URL, and a full order with the ₹2,000 two-step works
  from a real client there.
  *Written on 24 Dec;* its tests pass with a stand-in for `Eta`. The real `Eta` is in since 26 Dec. Open: the live URL.

**Thu night gate: the whole hidden-test surface is live.** T10 waits until this is true.

## Fri 25: Genie

- [ ] **T10 Genie backend** (2.5 h) The client, the wrapper and streaming are already proven (`docs/GENIE_AGENT.md`).
  `POST /api/chat` (SSE); button actions and the commit gate in code; one MCP client per turn with the user's token and
  without `place_order`; `GenieTool`; system prompt; conversations and messages in the database; the "make it two"
  empty-cart check; at most 8 tool calls per turn. On 429: the next model at once → "Genie is busy". A daily cap per user
  and in total, so a public link can't use up the free quota before 31 Jan.
  *Done when:* with `curl` on the live URL, one message searches and fills the cart, and a "yes" after the preview
  places the order.
  *Written on 25 Dec;* its tests pass with a stand-in for `Eta` and one for Gemini. The real `Eta` is in since 26 Dec. Open: the real Gemini and the live URL.
- [ ] **T11 Genie frontend** (2.5 h) copy the finished design (link in `notes/PROMPTS.md`; look rules in `CLAUDE.md`; the
  46 dish pictures are ready in `notes/plates/`):
  three pages. Login and sign-up with the guest button; chat with visible tool calls, dish pictures, the live cart on your
  plate and the order card; profile, with a button that makes a key for Claude or Cursor. Cart and order load from the REST
  API when the page opens; while an order is active the page asks for its status every 5 seconds.
  Six of the screens name a step `suggest_alternatives`. We cut that tool: show `search_restaurants` or `get_menu` there.
  *Done when:* on the live URL a new account orders by chat, edits with "make it two", and the order shows PLACED.
  *Written on 25 Dec,* and tried in a browser at desktop and phone size with the two stand-ins. Open: the live URL.
- [ ] **T12 Multi-turn and limits** (0.75 h) swaps via `get_menu` and `update_cart_item`, ask-vs-act from
  `docs/GENIE_AGENT.md`, `SaidLimits` (money, allergens and diet typed in the message).
  *Done when:* "order something spicy under ₹300 that arrives in 30 minutes, no peanuts, I'm vegetarian" works on the
  live URL for a new account with an empty profile.
  *Written on 25 Dec;* the limits are tested. Swaps depend on the real Gemini, so they are untested. Open: the live URL.
- [ ] **T13 Evals** (2 h) `evals/run_evals.py` per `docs/EVALS.md`, `GET /api/eval/report`. A run of 25 intents (the brief's
  minimum; `--all` for 40 if quota allows) takes 20–25 minutes. Google resets the quota at midnight Pacific, **13:30 IST**, so
  Friday evening and Saturday morning share one day's quota. Friday evening: the script and the first run. Saturday: fix the
  top 2 failures, run again right after 13:30 → `EVAL_LOG.md` + README table.
  *Script and report written on 25 Dec.* Open: every real run, so there are no numbers yet.

**Fri night gate:** open the live link in an incognito window and go through M1–M6. A mandatory item that doesn't work live
scores nothing, so from here on fix only those.

## Sat 26: numbers, docs, rehearsal, submit

- [ ] **T14 Ship** (2.5 h) README (live link, test logins, how to get a test token, client configs, REST examples, setup,
  feature status, eval results, an AI usage log that says what really
  happened, including where I didn't use AI), `ARCHITECTURE.md` updated to the real
  code (diagram, data model, trade-offs), GitHub Actions running `./mvnw test`, `/security-review`, a fresh-account test
  of the live link from another browser, `/pre-submit`, tag `v1.0`.
- [ ] **T15 Rehearse, then submit** (1 h) `/mock-walkthrough` *before* pressing Submit: it's one attempt, and it may
  open right away. **Submit by 16:00** with the repo, live link and 3 lines on what you built.

**Sat 14:00: stop changing code.** Rehearse, then submit by 16:00. Links lock once you submit. If one of M1–M6 still fails at
16:00, there's time to fix it: the rules page accepts submissions until 23:59.

## Cut first if behind (in this order)

1. The guest button
2. Phone layout beyond "it works on a phone"
3. Diet and allergens typed in the message (keep money: the profile has no such limit. In every sample intent the diet
   and allergens are in the profile as well)
4. The second eval run: re-run only the intents that failed
5. GitHub Actions

Never cut: the golden tests, the guardrails, M1–M6, the streaming chat with visible tool calls and the live cart panel (the
brief expects all three), README, `ARCHITECTURE.md`, the nightly hour, the rehearsal.

## Only if ahead (cheapest first)

1. Hinglish: the model already understands it, so it's five test messages ("kuch spicy chahiye 300 ke andar"). Ten minutes
   for a bonus item
2. A page with all your orders, and a page of its own for "Connect apps" (both are designed)
3. G3 live tracking: the page already polls the order, so add a chat line when its status changes
4. Compare the Gemini models on the same 5 intents and put the best one first in `GEMINI_MODELS`
5. Voice input with the browser's built-in speech recognition (Chrome)
6. G2 "your usual from …"
7. Bare-agent eval run
8. "Use my location" (the rule, with its 40 km check, is already in DOMAIN_RULES)
