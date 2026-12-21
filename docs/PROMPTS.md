# Prompts for Claude Code (copy and paste)

`CLAUDE.md` loads by itself in every session, so these prompts stay short. Commands that start with `/` are
the skills in `.claude/skills/`.

**One rule for you:** if Claude Code writes something you can't explain, stop and ask before moving on.
Five minutes now is worth more than any feature in the walkthrough.

## 0. First session only: the kickoff

```text
Hi! I'm Sasmita (GitHub: sas645), final-year CSE, building solo for India AI Open Round 2 (AI Engineer · Build). I know Java,
Spring Boot, React and SQL, but I haven't built an MCP server or an LLM agent before. I submit on Thu 24 Dec by
20:00 IST, and afterwards an AI interviewer will question me on this code for 15-20 minutes. So I need to
understand every line: teach me as we go.

This repo has the plan, not the app. CLAUDE.md (already loaded) has the rules. docs/DOMAIN_RULES.md was tested
against the real dataset with a Python prototype (tools/reference-rules/), and testdata/golden/ holds 3,608
cases our JUnit tests must reproduce.

No code in this first reply. Please:
1. Read docs/00_START_HERE.md, docs/SPEC.md and docs/TASKS.md. Look only at the headings of the other docs;
   read them fully when a task needs them. Don't open files in data/ or testdata/golden/ whole.
2. Tell me in at most 10 lines, in your own words, what we're building and how the parts connect, so I can
   check you got it.
3. List anything in the docs that looks unclear, contradictory or wrong: versions, property names, the
   schedule, the task order. Be blunt. Don't edit the docs yet.
4. Ask me what you need before T00: my OS, what I have installed, my GitHub repo URL, whether my Render and
   Neon accounts exist, and anything else. At most 6 questions.
5. Then give me the T00 plan in at most 8 lines and wait for my OK.

For every task after this: plan first and wait for my OK; small steps with tests; after each task explain what
you built in 5 lines and ask me one question to check I understood; commit only when I say OK, with the message line only (no
Co-Authored-By or Claude footer); never push, I push myself. If you're unsure about a Spring Boot 4.2, Spring AI 2.1 or MCP API, read the official docs page first and
tell me which one. Keep replies short: my Pro plan has a 5-hour and a weekly limit.
```

## 1. Start of every later session

```text
/where-are-we
```
then
```text
/next-task
```

## 2. Answering a plan

- Looks right → choose **Yes, manually approve edits**.
- You don't follow a choice → choose **No, keep planning** and type:
  `Why this way? What's the simpler alternative, and what would we lose with it?`
- Too big → `Split this into two steps and plan only the first.`
- You want to understand it before it exists →
  `Before writing it, show me the skeleton of the main class: signatures and one comment per method.`

## 3. While it builds

- Before approving an edit you don't follow: `Explain this change in 3 lines before I approve it.`
- It goes beyond the plan: `Stop. That's outside the plan we agreed. Undo it or tell me why it's needed.`
- `Esc` stops it; `/rewind` (or `Esc` twice) goes back to an earlier point, code included.

## 4. After every task (5 minutes, every time)

```text
/quiz-me
```
```text
/devlog
```
Every night, for the 2–3 most important files of the day: `/explain-file <path>`

## 5. When something fails

```text
/stuck <paste the first lines of the error, or the failing test name>
```

## 6. Deploy check (after pushing a task that touched the backend)

Wait until Render shows the deploy as **Live**, then:
```text
Render shows the new deploy as Live at https://<app>.onrender.com. Check /api/health, then this task's
"done when" from docs/TASKS.md, using curl only. Report pass or fail per item in at most 6 lines.
Don't change code.
```

## 7. Checkpoints (Tue night, Wed 12:00, Wed night)

```text
/progress-check https://<app>.onrender.com
```

## 8. Before submitting (Thu afternoon, leaving 3 hours to fix things)

```text
/pre-submit https://<app>.onrender.com
```

## 9. After submitting (Fri–Sat, no commits)

```text
/mock-walkthrough
```

## 10. Stopping, or hitting the usage limit

Before you stop for the night, or when `/usage` shows you're close to the limit:
```text
We're stopping here. Add a "Stopped at" note at the end of DEVLOG.md: what's done, what's next, any failing
test, any open decision. Commit only if the tests pass.
```
If the limit hits mid-step, let Claude finish the step it's on. Next session: `/where-are-we`.

## 11. Add-ons for specific tasks (paste after `/next-task` if its plan misses them)

**T00**
```text
For Render, give me the exact clicks (New → Web Service → this repo → Docker → Free → region → env vars).
I'll do the clicks and tell you what I see. After the first deploy, give me the cron-job.org settings:
GET /api/health every 10 minutes.
```

**T01**
```text
After the deploy I'll test from two real clients. Give me the steps for both and wait for my results:
1. MCP Inspector: npx @modelcontextprotocol/inspector → Streamable HTTP → the live /mcp URL → Bearer token.
2. Claude Code acting as a user's agent, from a separate folder (not this repo):
   claude mcp add --transport http twiggy https://<app>.onrender.com/mcp --header "Authorization: Bearer <MCP_DEV_TOKEN value>"
   then start claude in that folder, check /mcp shows twiggy connected, and ask "what's my profile?"
```

**T02**
```text
Show me V1__init.sql before you write the seeder, with one line on why each CHECK constraint exists.
```

**T08**
```text
Before coding, list the scenario names in order_scenarios.json (jq '.cases[].name', names only) and map
each one to the method that will handle it.
```

**T10**
```text
Show me the exact code path where a user's "yes" becomes place_order, and add a test proving the LLM
can't reach place_order by itself.
```

**T13**
```text
Run 5 intents first to check the script works, then all 40, about 7 seconds apart (Gemini free tier).
```

**T14**
```text
Write the README and ARCHITECTURE.md from the real code and the EVAL_LOG numbers. Don't claim anything we
didn't build; list known limits honestly.
```
