# Eval log

One entry per eval run. Keep the honest numbers, including the bad ones.

## Runs

### Run 1 · 2026-12-26 · commit 6d1ceb5 · model gemini-3.5-flash-lite (37 turns), gemini-3.1-flash-lite (4)
- Task success: 15/25 · violations: 0 · avg tool calls: 2.6 · p50/p95 turn latency: 6.0 s / 12.2 s · cost: ₹0 (free tier; list
  price ≈ $0.0034 a task)
- Worst failure: #1, #2, #7, #9, #13, #14, #16, #21, #23. The person said "anything that fits my profile is fine", and Genie
  searched and asked again instead of choosing. #4: two questions in one answer, and in Hinglish to an English message.
- Root cause: the prompt never said what to do when the choice is left to Genie. "Reply in the user's language and style,
  Hinglish too" was too vague. Genie also searched for dishes named "spicy" or "jain", which finds nothing.
- Change: a rule for each in `genie/system.txt`, and a clearer description of `query` in `search_restaurants`.
- Next run: 15/25 → 25/25 (run 2).

### Run 2 · 2026-12-26 21:24 · commit f11096e · model gemini-3.5-flash-lite (39 turns), gemini-3.1-flash-lite (2)
- Task success: 25/25 · violations: 0 · avg tool calls: 4.3 · p50/p95 turn latency: 5.4 s / 12.5 s · cost: ₹0 (free tier; list
  price ≈ $0.0057 a task)
- Worst failure: none in this run. It is the same list of requests that the prompt was corrected on, so new sentences may still fail.
- Root cause: –
- Change: since run 1 the prompt rules for choosing, `closest` in the search, `plan_meal`, and the commands in code.
- Next run: sentences Genie hasn't seen, more of them in Hinglish.

## Template

### Run N · YYYY-MM-DD · commit <hash> · model <id>
- Task success: x/40 · violations: n · avg tool calls: x · p50/p95 turn latency: a s / b s · cost: ₹0 (free tier; list price ≈ …)
- Worst failure: <intent ids and what happened>
- Root cause: <why>
- Change: <what you changed>
- Next run: <before → after>
