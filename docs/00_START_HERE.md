# Start here

This pack holds the plan, the rules (already proven on the real dataset), golden test files, and instructions
for Claude Code. It holds **no application code**: you and Claude Code write that, one explained step at a time.

## Order

1. `docs/SETUP.md`: installs, free accounts, the repo, Claude Code (about 45 minutes).
2. `docs/PROMPTS.md`, section 0: paste the kickoff prompt into your first Claude Code session.
3. Then every session: `/where-are-we`, then `/next-task`.

## What's in the pack

| Path | What it's for |
|---|---|
| `CLAUDE.md` | Claude Code reads this automatically: stack, rules, how to work with you, budget rules |
| `.claude/settings.json` | Plan mode; Claude can't push, use `gh` or change git config; no Claude co-author line; asks before reset, rebase, `rm -rf`; can't read `.env` |
| `.claude/skills/` | The `/` commands listed below |
| `docs/SETUP.md` | Everything to do before the first session |
| `docs/PROMPTS.md` | Copy-paste prompts: kickoff, every session, failures, deploys, checkpoints, submission |
| `docs/SPEC.md` | The brief, the contract and the scoring, mapped to tasks |
| `docs/TASKS.md` | The ordered task list with "done when" for each task |
| `docs/DOMAIN_RULES.md` | Every rule and number (diet, allergens, ETA, search, cart, confirmations, simulator) |
| `docs/MCP_TOOLS.md` | Exact tool names, arguments, outputs, error codes and hints, client setup |
| `docs/GENIE_AGENT.md` | How Genie works: MCP client, yes-gate in code, ask-vs-act, prompt |
| `ARCHITECTURE.md` | The graded file (repo root): draft now, schema and decisions; kept in step with the code |
| `docs/DATA_FINDINGS.md` | Traps in the dataset, with ids |
| `docs/EVALS.md` | Eval script design, checkers, metrics |
| `docs/HOSTING_FREE.md` | Free deployment that stays up until 31 Jan |
| `docs/WALKTHROUGH_PREP.md` | Answers and rehearsal for the AI walkthrough |
| `testdata/golden/` | 10 JSON files (3,608 cases) your JUnit tests must reproduce |
| `tools/reference-rules/` | The Python prototype that proved the rules and generated the golden files |
| `DEVLOG.md`, `EVAL_LOG.md`, `README.md`, `.env.example` | Templates to fill in |

## The `/` commands

| Command | When |
|---|---|
| `/where-are-we` | Start of every session: what's done, what's next, time left |
| `/next-task [id]` | Plan the next task, wait for your OK, build it test-first, teach it back |
| `/stuck <error>` | A test, build or deploy fails: diagnose first, fix after your OK |
| `/quiz-me [file]` | After each task: 3 walkthrough-style questions |
| `/explain-file <path>` | Every night, for the day's most important files |
| `/devlog` | After each task: the honest log the walkthrough asks about |
| `/progress-check [url]` | Tue night, Wed 12:00, Wed night: on track? what to cut? |
| `/pre-submit <url>` | Thu afternoon: final audit, fixes only with your OK |
| `/mock-walkthrough` | Fri–Sat: a 15-minute mock interview, scored |

## Working rhythm

- `/next-task` → read the plan → approve with **Yes, manually approve edits** (or ask why) → Claude Code builds
  and runs the tests → answer its check question → commit → you push from your terminal if it touched the backend → deploy check →
  `/quiz-me` → `/devlog` → `/clear` before the next task.
- Ask "why?" whenever something isn't obvious. Understanding is half your score.
- Pro limits: Claude Code shares your Pro usage, with a 5-hour session limit and a weekly limit. Keep sessions
  to one task, use `/clear` between tasks, check `/usage`, and never pick a Fable model (paid credits on Pro).

## The schedule

| When | Goal |
|---|---|
| Tonight | T00–T01: live URL, MCP tool working from two real clients |
| Tue 22 | T02–T07: data, auth, rules, first MCP tools (golden tests green) |
| Wed 23 by noon | T08–T09: orders; everything the hidden tests touch is live |
| Wed 23 night | T10–T11: Genie usable end to end on the live link; cut what isn't working |
| Thu 24 | T12–T14: multi-turn, evals, README, ARCHITECTURE.md; **submit by 20:00** |
| Fri–Sat | No new commits. Rehearse with `/mock-walkthrough`; take the walkthrough when it arrives |
| Sun 27, 23:59 | Submissions close (dashboard and FAQ). The walkthrough comes after you submit |

Commit on every day you work (the FAQ asks for commits spread across the days): Tue, Wed and Thu at least.
