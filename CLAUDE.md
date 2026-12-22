# Twiggy Genie: instructions for Claude Code

## What we are building
India AI Open, Round 2 (AI Engineer · Build). Solo. **Submit Sat 26 Dec by 16:00 IST**, then the code is frozen.
Commit on each of the five days, 22 to 26 December, and never with a changed date.
(The rules page closes submissions Sat 26 Dec, 23:59 IST; the dashboard says Sun 27. Treat Sat as final. The AI
walkthrough comes after submitting, maybe right away: rehearse before pressing Submit.)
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
explainable. Teach as you build, and write nothing I can't explain.

When you reply to me, use full, plain sentences, and say what a new term or short name means the first time you
use it. This is for your replies to me: write the docs and the app's own text for the people who read those.

## Stack (pinned; ask before changing anything here)
- Java 21, Maven wrapper, Spring Boot 4.2.x, Spring AI 2.1.x (import the Spring AI BOM), Spring Security,
  Spring Data JPA, Flyway, PostgreSQL on Neon. H2 in PostgreSQL mode for tests.
- MCP server: `spring-ai-starter-mcp-server-webmvc`, `spring.ai.mcp.server.protocol=STATELESS`.
  Set the protocol explicitly: left unset, the starter picks the deprecated SSE transport.
- LLM: Gemini through `spring-ai-starter-model-google-genai` (`spring.ai.google.genai.api-key`), free tier only. Env
  `GEMINI_MODELS` lists three model ids: when one is out of quota, the next one answers. No other provider.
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

## Screens: your own steel plate
The idea: many Indian homes own a steel plate with the owner's name punched into it in dots. The live cart is that
plate. The user's name, joining date and food rules are punched into its rim, food lands on it, and what they can't eat
never does. Everything around the plate stays plain.
- Chat on the left, on plain white. On the right the plate, on a blue checked cloth, with a white card over its lower
  edge ("Your cart", later the order). On a phone the plate peeks out of a strip of cloth with "View cart".
- Colours: blue `#1D4F91` for buttons and links, deep blue `#143A70`, dark text `#1C1C1C`, grey text `#565D66`, thin lines
  `#DCE1E7`, field borders `#9FB0C4`. Red `#C62828` only for a refusal, green `#0F7A38` only for the veg mark and
  ratings, amber `#FFF1D6` only for the ₹2,000 question. Set them once, in the MUI theme.
- Font Shrikhand only for "twiggy", page headings, "Not on your plate." and "×8". Figtree for everything else. Corners:
  8 px on buttons and inputs, 12 px on cards.
- A dish is a picture on a small steel plate, with no box around it: veg or non-veg mark, name in bold, rating, minutes,
  restaurant, price and an outlined "Add". Plain labels: "Your cart", "Add", "Place order".
- Each tool step is one line in plain words plus the tool's real name; a click shows what was sent.
- What happens shows on the plate: food lands right after Add, a refusal turns its rule on the rim red, eight dosas are a
  stack of three with "×8", a cancelled order leaves the plate empty.
- Don't use: purple, cream or beige, gradients, grey card shadows, ALL-CAPS labels (the punched rim is the one
  exception), "01 / 02 / 03" numbers, pill-shaped buttons, emoji as icons, mascots. Monospace is only for keys,
  commands and tool names.
- The finished screens are in the design linked under T11 in `notes/PROMPTS.md`. Copy it when you build a page.

## How we work (every task)
1. One task at a time from `docs/TASKS.md`. Sessions start in plan mode (`.claude/settings.json`). Read only
   what the task needs, then give me the plan: what the task adds and why, files, classes, which golden files
   the tests load, open questions. Wait for my OK.
2. Keep it small and explainable. No new dependency, framework or pattern without asking. If there are two
   reasonable ways, give one line on each and ask me.
3. Build in small steps. Where golden files exist, write the failing test first.
4. When the task's "done when" is met: explain what we built, how it works and which rule it enforces, then
   ask me one question to check I understood, and correct me if I'm wrong. Then propose a one-line commit message:
   short and plain, like "add live link to readme", no `feat:` prefix, one topic per commit. Commit only after my OK. Never push: I push from my own
   terminal (a push to main deploys to Render). Then remind me to run `/devlog`.

## Budget (my Pro plan has a 5-hour and a weekly limit)
- Never read whole files in `data/` or `testdata/golden/`: they are large. Print one case with `jq '._about, .cases[0]' <file>`
  (or a one-line `node -e` if jq isn't installed). The tests load them; you don't need to.
- Run tests quietly (`./mvnw -q test`, or one class with `-Dtest=ClassName`). On failure show only the failing
  test names and the first assertion message, never the whole log.
- Don't re-read files you already read in this session. Don't explore the repo just to get familiar.
- Don't repeat the docs back to me.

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
- The repo's git identity is set by me (once, outside the repo). If git complains about the identity, stop
  and tell me; don't set it yourself.
- AI help is disclosed honestly in `DEVLOG.md` and the README's AI usage log, not in commit messages.

## Commands
- Backend: `./mvnw -q test`, `./mvnw spring-boot:run`
- Frontend: `cd frontend && npm install && npm run dev`
- Container like production: `docker build -t twiggy . && docker run -m 512m --cpus 0.1 -p 8080:8080 --env-file .env twiggy`
- Safety checks without AI: `python evals/mcp_smoke.py --base-url <url>` · evals: `python evals/run_evals.py --base-url <url>`
  (both in `docs/EVALS.md`)

## Compact instructions
When compacting, keep: the current task id, the approved plan, decisions made and why, files changed, failing
test names, and anything I said I don't understand yet.

## Where things are
`docs/SPEC.md` the brief (source of truth) · `docs/TASKS.md` tasks and schedule · `notes/` (git-ignored) my notes ·
`ARCHITECTURE.md` (repo root) design and schema · `docs/DATA_FINDINGS.md` traps in the dataset ·
`docs/HOSTING_FREE.md` free deployment · `tools/reference-rules/` the Python prototype behind the golden files
