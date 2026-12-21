# Spec: Twiggy Genie (India AI Open, Round 2, AI Engineer · Build)

A user says "order something spicy under ₹300 that arrives in 30 minutes, no peanuts, I'm vegetarian" in any
MCP-capable assistant or in Twiggy's own chat, and the agent gets it right, safely, every time.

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
| M2 | Search with filters (cuisine, veg, price, rating, ETA = prep + distance-based travel), menus, carts, lifecycle PLACED → ACCEPTED → PREPARING → OUT_FOR_DELIVERY → DELIVERED driven by a simulator; closed restaurants can't take orders | T04–T06, T08 |
| M3 | MCP tools with typed input and output schemas, per-user auth, working from a real client; place_order never succeeds without a valid, unexpired confirmation id | T01, T07, T09 |
| M4 | Genie: natural-language ordering on the same tools; multi-turn ("make it two", "swap the paneer for something less spicy"); one clarifying question when ambiguous; always a cart preview and waits for "yes" | T10–T12 |
| M5 | Guardrails in code: never adds a dish with the user's allergen, never breaks their diet, asks again above ₹2,000, ignores instructions hidden in restaurant data | T04, T06, T08, T10 |
| M6 | Eval script over ≥25 sample intents reporting task success, constraint violations, avg tool calls, latency, cost; results in the README | T13 |

Good to have: G1 streaming replies with a readable tool-call trace (T11) · G2 preference memory from past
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

Final score = 50% project + 50% AI walkthrough (15–20 minutes, one attempt, camera and mic on). Rules (dashboard and FAQ):
submissions close Sun 27 Dec, 11:59 PM IST, late ones aren't accepted; we submit Thu 24 by 20:00 so the
walkthrough, which comes after submitting, has room. Links lock on submit; if they can't open the repo or live
link you get one chance to fix and resubmit. Commits should be spread across the days. AI tools allowed; solo.
Keep the live link up until 31 Jan.
