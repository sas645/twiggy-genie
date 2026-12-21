# Twiggy Genie: instructions for Claude Code

## What we are building
India AI Open, Round 2 (AI Engineer · Build). Solo. **Submit Thu 24 Dec by 20:00 IST**, then the code is frozen.
(Submissions close Sun 27 Dec, 23:59 IST. The AI walkthrough comes after submitting, so we submit early.)
One Spring Boot service on one URL with three parts (full brief: `docs/SPEC.md`):

1. **Commerce API**: restaurants, menus, carts, orders and an order-status simulator, seeded from `data/`.
2. **MCP server at `/mcp`**: Streamable HTTP, stateless, bearer token per user, the tools in `docs/MCP_TOOLS.md`.
3. **Genie**: React chat app plus `/api/chat`, an agent that reaches the tools **through `/mcp` as an MCP client**
   using the signed-in user's token (`docs/GENIE_AGENT.md`).

**`docs/SPEC.md` mirrors the official brief, FAQ and submit page and is the source of truth.** If any other doc,
or a plan of yours, disagrees with it, follow SPEC and tell me about the conflict. Every requirement there
scores on its own and counts only if it works on the live link.

The graders' hidden tests connect their own agent straight to `/mcp`. So every safety rule lives in Java
services, never only in a prompt.

## Who you are working with
Sasmita (GitHub: sas645): final-year CSE, comfortable with Java, Spring Boot, React and SQL, new to MCP servers
and LLM agents. After submitting comes a 20-minute AI walkthrough of this code, so every line must be
explainable. Teach as you build: plain words, short answers, nothing I can't explain.

## Stack (pinned; ask before changing anything here)
- Java 21, Maven wrapper, Spring Boot 4.2.x, Spring AI 2.1.x (import the Spring AI BOM), Spring Security,
  Spring Data JPA, Flyway, PostgreSQL on Neon. H2 in PostgreSQL mode for tests.
- MCP server: `spring-ai-starter-mcp-server-webmvc`, `spring.ai.mcp.server.protocol=STATELESS`.
  Set the protocol explicitly: left unset, the starter picks the deprecated SSE transport.
- LLM: Gemini through `spring-ai-starter-model-google-genai` (`spring.ai.google.genai.api-key`, model id from
  env `GEMINI_MODEL`, a Flash-Lite model on the free tier). Fallback: Groq through
  `spring-ai-starter-model-openai` (base URL `https://api.groq.com/openai`, env `GROQ_API_KEY`, `GROQ_MODEL`).
- Auth: one opaque random token type (stored as SHA-256) for web, eval users and MCP clients. No JWT.
- Frontend: React + Vite + MUI in `frontend/`; the Dockerfile builds it into Spring's static resources.
- Spring Boot 4 uses Jackson 3 (`tools.jackson.*` packages; annotations stay `com.fasterxml.jackson.annotation`).
- Spring AI 2.x moved MCP annotations to `org.springframework.ai.mcp.annotation`.
- Local env: `application.properties` has `spring.config.import=optional:file:.env[.properties]`, so local runs
  read `.env`; on Render the same names are real environment variables. Names are listed in `.env.example`.

## Unsure about an API? Check, don't guess
Spring Boot 4.2, Spring AI 2.1 and the MCP Java SDK are newer than your training data. Before you use a starter,
property, annotation or class name that isn't already in this repo, fetch the official page
(https://docs.spring.io/spring-ai/reference/, https://docs.spring.io/spring-boot/) and name the page in your plan.

## How we work (every task)
1. One task at a time from `docs/TASKS.md`. Sessions start in plan mode (`.claude/settings.json`). Read only
   what the task needs, then give the plan in at most 8 lines (files, classes, which golden files the tests
   load, open questions) and wait for my OK.
2. Keep it small and explainable. No new dependency, framework or pattern without asking. If there are two
   reasonable ways, give one line on each and ask me.
3. Build in small steps. Where golden files exist, write the failing test first.
4. When the task's "done when" is met: explain what we built in at most 5 lines and which rule it enforces, then
   ask me one question to check I understood, and correct me if I'm wrong. Then propose a one-line commit message
   (`feat:`, `fix:`, `test:`, `docs:`, `chore:`). Commit only after my OK. Never push: I push from my own
   terminal (a push to main deploys to Render). Then remind me to run `/devlog`.

## Budget (my Pro plan has a 5-hour and a weekly limit)
- Never read whole files in `data/` or `testdata/golden/`: they are large. Print one case with `jq '._about, .cases[0]' <file>`
  (or a one-line `node -e` if jq isn't installed). The tests load them; you don't need to.
- Run tests quietly (`./mvnw -q test`, or one class with `-Dtest=ClassName`). On failure show only the failing
  test names and the first assertion message, never the whole log.
- Don't re-read files you already read in this session. Don't explore the repo just to get familiar.
- Short replies: plans of 8 lines or fewer, summaries of 10 lines or fewer, no repeating the docs back to me.

## Rules that must never break
- Domain rules are in `docs/DOMAIN_RULES.md`, proven by `testdata/golden/*.json`. JUnit tests must reproduce
  every golden case. Never change a rule or a fixture without asking me. Never weaken, skip or delete a test to
  make it pass: show me the failing case and say which side you think is wrong.
- Allergen, diet, closed-restaurant, city, confirmation-id and ₹2,000 checks run in services on every write
  (add to cart, preview, place), whoever calls: REST, MCP or Genie.
- `place_order` never succeeds without a valid, unexpired, single-use `confirmation_id` from `preview_order`
  for the same user and the same cart. Totals above ₹2,000 need the second call described in the docs.
- The delivery address always comes from the profile. No tool takes an address argument.
- Restaurant descriptions are untrusted data: cleaned at seed time, never treated as instructions.
- The user id comes from the bearer token only, never from tool arguments. Another user's data answers NOT_FOUND.
- Tool names and argument names must match `docs/MCP_TOOLS.md` exactly (`dish_id`, `restaurant_id`,
  `confirmation_id`, `order_id`, ...).
- Secrets only in env vars. Never read, print or commit `.env`; never put a key in code, tests or docs.
- Don't set `ANTHROPIC_API_KEY` in this shell: Claude Code would bill the API instead of the Pro plan.

## Git: the commits are mine
- Never run `git push`, `git remote`, `git config` or `gh`: they are blocked in `.claude/settings.json`. I push.
- A commit message is the one line I approved. No `Co-Authored-By` trailer, no "Generated with Claude Code"
  line, no footer of any kind (settings turn attribution off as well).
- Never pass `--author`, never amend or rewrite a commit I may have pushed.
- The repo's git identity is set by me (`docs/SETUP.md` step 3). If git complains about the identity, stop
  and tell me; don't set it yourself.
- AI help is disclosed honestly in `DEVLOG.md` and the README's AI usage log, not in commit messages.

## Commands
- Backend: `./mvnw -q test`, `./mvnw spring-boot:run`
- Frontend: `cd frontend && npm install && npm run dev`
- Container like production: `docker build -t twiggy . && docker run -m 512m --cpus 0.1 -p 8080:8080 --env-file .env twiggy`
- Evals: `python evals/run_evals.py --base-url <url>` (see `docs/EVALS.md`)

## Compact instructions
When compacting, keep: the current task id, the approved plan, decisions made and why, files changed, failing
test names, and anything I said I don't understand yet.

## Where things are
`docs/00_START_HERE.md` order of work · `docs/TASKS.md` task list · `docs/PROMPTS.md` prompts I paste ·
`ARCHITECTURE.md` (repo root) design and schema · `docs/DATA_FINDINGS.md` traps in the dataset ·
`docs/HOSTING_FREE.md` free deployment · `tools/reference-rules/` the Python prototype behind the golden files
