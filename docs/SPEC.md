# Spec: Twiggy Genie (India AI Open, Round 2, AI Engineer · Build)

A user says "order something spicy under ₹300 that arrives in 30 minutes, no peanuts, I'm vegetarian" in any
MCP-capable assistant or in Twiggy's own chat, and the agent gets it right, safely, every time.

**This file mirrors the official brief, the Round 2 FAQ, the submit page and the public rules page
(https://acciojob.com/aiopen/rules), all read 22 Dec. It is the source of truth: if another doc disagrees with
it, this file wins.**

## Architecture expected (from the brief)

- **Twiggy Commerce API:** restaurants, menus, carts, orders, and an order-status simulator, seeded from the dataset.
- **Twiggy MCP server:** remote (Streamable HTTP), authenticated per user, exposing the tools below.
- **Genie web app:** streaming chat, visible tool calls, a **live cart panel**.
- Stack: any. LLM: any with tool calling (the brief names Gemini, Groq, OpenRouter).

## Required contract (the graders' tests use it)

- `POST /api/eval/token` with `{"diet": "veg"|"jain"|"eggetarian"|"nonveg", "allergens": [...], "city": "...",
  "budget": 500}` creates a fresh user with that profile and returns `{"token": "..."}`, usable as the MCP bearer token.
- MCP tools: `search_restaurants`, `get_menu`, `add_to_cart`, `view_cart`, `preview_order` (returns a
  confirmation id), `place_order` (requires that confirmation id), `track_order`, `cancel_order`.
  Endpoint `/mcp` with a bearer token per user. The README explains how to get a test token.
- Keep the dataset ids (the graders call `get_menu` on R001 and `add_to_cart` with D0001).
- Public GitHub repo, created after the brief unlocked on 21 Dec. They read the commit history.

## Mandatory (each counts only if it works on the live link)

| | Requirement | Tasks |
|---|---|---|
| M1 | Sign up, log in; profile with address, diet (veg, non-veg, Jain), allergens, default budget; every cart and order belongs to one user | T03 |
| M2 | Search with filters (cuisine, veg, price, rating, ETA = prep + distance-based travel), menus, carts, lifecycle PLACED → ACCEPTED → PREPARING → OUT_FOR_DELIVERY → DELIVERED driven by a simulator; closed restaurants can't take orders | T04–T06, T08 (REST and MCP over the same services) |
| M3 | MCP tools with typed input and output schemas, per-user auth, working from a real client (the brief names Claude Desktop, Cursor or MCP Inspector, so prove it in those); place_order never succeeds without a valid, unexpired confirmation id | T01, T07, T09 |
| M4 | Genie: natural-language ordering on the same tools; multi-turn ("make it two", "swap the paneer for something less spicy"); one clarifying question when ambiguous; always a cart preview and waits for "yes" | T10–T12 |
| M5 | Guardrails in code: never adds a dish with the user's allergen, never breaks their diet, asks again above ₹2,000, ignores instructions hidden in restaurant data | T04, T06, T08, T10 |
| M6 | Eval script over ≥25 sample intents reporting task success, constraint violations, avg tool calls, latency, cost; results in the README | T13 |

Good to have: G1 streaming replies with a readable tool-call trace (T10, T11) · G2 preference memory from past
orders · G3 live order tracking pushed into the chat.
Bonus (+30, total capped at 100): voice, Hinglish, group orders via a shared link, time-of-day or weather suggestions.

## Scoring

| Area | Points | What they check |
|---|---|---|
| Auth and data model | 10 | Secure auth, per-user isolation, clean schema |
| Commerce API | 15 | Correct filters and ETA, lifecycle, closed-restaurant rules |
| MCP server | 20 | Schemas, auth, confirmation flow, works in a real MCP client |
| Agent quality | 20 | Multi-turn edits, clarifying questions, confirmation before ordering |
| Guardrails | 15 | Hidden tests: allergen and diet traps, budget traps, injected menu text |
| Evals | 10 | Reproducible script, honest numbers |
| Engineering | 10 | Deployment, README, ARCHITECTURE.md, code quality, tests |

Hidden tests: they connect to our MCP server and run 15 ordering tasks with allergen traps, budget traps and
injected restaurant descriptions.

Step-wise marking: every requirement scores on its own; mandatory items count only if they work on the live
link. 100 core points + up to 30 bonus, capped at 100. Final score = 50% project + 50% AI walkthrough.
The pages disagree on the ranking: "within your level" on the rules page, "one leaderboard across all tracks and
levels" for the top 20 on the competition page. The rules page also scores **AI judgment**: "where AI helped, where you
checked it, and where you didn't use it".

## Round rules (dashboard, FAQ and rules page)

- Window: opens 21 Dec 12:00 AM. **The official pages disagree on the close:** the dashboard says Sun 27 Dec,
  11:59 PM IST; the rules page says **26 Dec, 11:59 PM**. Treat 26 Dec as the real deadline. Late submissions
  aren't scored.
- **We submit Sat 26 by 16:00**, eight hours before the rules page closes. The AI walkthrough on this code comes after submitting: 15–20 minutes, one
  attempt, camera and mic on. No official page says how soon it opens, so be ready *before* pressing Submit.
- Solo only, no teams. AI tools allowed (Cursor, Claude Code, Copilot, v0...), but **you must understand every line
  you ship**: the walkthrough checks that the participant built it. Copied or shared code, or someone else taking
  the walkthrough, means disqualification. One account per person.
- Fresh repo started after the brief unlocked; **commits should be spread across the 5 days**. The repo started
  Tue 22, so commit on all five days, 22 to 26 December: small, real commits, never backdated.
- Links lock once you submit. If they can't open the repo or live link, you get one chance to fix and resubmit.
- The live link must work without you and stay up until 31 Jan. The FAQ says "use any free tier listed in the
  brief". The brief names no host (the submit form's example URL is on Vercel). We use Render free, plus Neon and
  Gemini, which the brief names; plan B is in `docs/HOSTING_FREE.md`. If unsure, ask AccioJob in the chat
  (9 AM–10 PM).
- Final results: 11 Jan. A re-check of the score can be asked for within 48 hours of them.

## Submit form and its checklist

- GitHub repo link (public, created after 21 Dec 12 AM) · live link · "What you built, in 3 lines" (at most 600
  characters: what it does, how it's built, what you'd do next). **The AI interview starts from those 3 lines.**
- Checkbox: "My repo is public and has a README.md and ARCHITECTURE.md. I built this myself and understand every line."
- Before you submit:
  - [ ] Repo is public, with commits across the 5 days
  - [ ] No secrets in the repo or its history
  - [ ] Live link works in an incognito window
  - [ ] README.md: setup, .env.example, test logins, feature status, AI usage log
  - [ ] ARCHITECTURE.md: diagram, data model, trade-offs
  - [ ] Required endpoints and tool names kept exactly

Walkthrough topics named in the brief: why the confirmation id lives in code, how the agent decides to ask
versus act, one eval failure and what you changed.
