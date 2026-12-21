# Setup before the first Claude Code session (about 45 minutes)

Everything here is free and needs no payment card. Where Windows and macOS/Linux differ, both are given.

## 1. Install

| Tool | Where | Check it works |
|---|---|---|
| Git | Windows: Git for Windows (https://git-scm.com/downloads/win). Claude Code uses its Bash; without it Claude Code falls back to PowerShell and the commands in CLAUDE.md won't match. macOS: `xcode-select --install` | `git --version` |
| Java 21 | Eclipse Temurin 21 (https://adoptium.net) | `java -version` prints 21 |
| Node.js LTS | https://nodejs.org | `node -v` |
| Claude Code | commands below | `claude --version` |
| jq (optional) | Windows: `winget install jqlang.jq`; macOS: `brew install jq` | `jq --version`; lets Claude Code print one test case instead of a whole file |
| Docker Desktop (optional) | https://www.docker.com | Only to test the 512 MB limit on your laptop; Render builds the image itself |

No Maven install needed: the project uses the Maven wrapper (`./mvnw`).

Install Claude Code with the official installer, then open a **new** terminal and run `claude --version`:

- Windows PowerShell: `irm https://claude.ai/install.ps1 | iex`
- macOS, Linux or WSL: `curl -fsSL https://claude.ai/install.sh | bash`

## 2. Free accounts

1. **GitHub**.
2. **Render** (https://render.com): sign up with GitHub. The free web service needs no card.
3. **Neon** (https://neon.com): create a project. Pick Singapore if it's offered, and later pick the same region
   on Render so the app and the database sit close together. From **Connect**, note the **pooled** host, the
   database name, the user and the password.
4. **Google AI Studio** (https://aistudio.google.com): create an API key. On the rate-limit page, note a
   Flash-Lite model id for `GEMINI_MODEL` and its real daily limit.
   **Groq** (https://console.groq.com): create a free API key for the fallback (`GROQ_API_KEY`, `GROQ_MODEL`).
5. **cron-job.org**: you create the keep-alive job in T00, once the live URL exists.

## 3. Create the repo and add the pack

1. On GitHub, create a **public, empty** repository (no README, .gitignore or license: the pack has them),
   for example `twiggy-genie`.
2. Clone it and unzip the pack into it, so `CLAUDE.md` sits at the top level.

   Windows PowerShell:
   ```powershell
   git clone https://github.com/sas645/twiggy-genie.git
   cd twiggy-genie
   Expand-Archive "$HOME\Downloads\twiggy-genie-pack-v2.zip" -DestinationPath .
   Get-ChildItem -Force    # expect .claude, CLAUDE.md, data, docs, testdata, tools ...
   ```

   macOS or Linux:
   ```bash
   git clone https://github.com/sas645/twiggy-genie.git
   cd twiggy-genie
   unzip ~/Downloads/twiggy-genie-pack-v2.zip -d .
   ls -a                   # expect .claude, CLAUDE.md, data, docs, testdata, tools ...
   ```
3. **Set this repo's git identity to sas645.** GitHub decides whose commit it is by the email inside it, and
   this PC's global git identity belongs to another account. Set it for this repo only (no `--global`):
   ```bash
   git config user.name "sas645"
   git config user.email "<id>+sas645@users.noreply.github.com"
   git config user.name; git config user.email    # check both
   ```
   Find the exact noreply address on GitHub (signed in as sas645): Settings → Emails → "Keep my email
   addresses private". Any email verified on the sas645 account also works.
4. First commit. It puts your planning at the start of the history, which the graders read:
   ```bash
   git add -A
   git commit -m "chore: plan, domain rules and golden tests from dataset analysis"
   git push
   ```
   On the first push, Git Credential Manager may already hold another GitHub login on this PC. If it pushes
   without asking or is rejected, open Windows Credential Manager → Windows Credentials, remove
   `git:https://github.com`, push again and sign in as sas645.
5. Check on GitHub: the commit shows sas645's avatar, and the repo's Contributors list shows only sas645.
   `git log -1 --format='%an <%ae>'` prints the sas645 identity. Fix it now: rewriting history later is risky.

## 4. Secrets

Copy `.env.example` to `.env` (git ignores it) and fill in values as the tasks need them: `MCP_DEV_TOKEN` for
T01, the Neon values for T02, the Gemini and Groq values for T10, `ADMIN_KEY` when a task asks.
No quotes around values. Make random values with `openssl rand -base64 48` (Git Bash or macOS).

Never paste a key into the Claude Code chat. `.claude/settings.json` blocks Claude Code from reading `.env`.

## 5. Start Claude Code

1. Check that `ANTHROPIC_API_KEY` is **not** set; if it is, Claude Code can bill the API instead of your plan.
   - PowerShell: `echo $env:ANTHROPIC_API_KEY` prints an empty line
   - Git Bash or macOS: `echo $ANTHROPIC_API_KEY` prints an empty line
2. In the repo folder, run `claude` and sign in with your Pro account in the browser.
3. Run `/model`. Use Sonnet for most tasks; switch to Opus for the hard ones (T08, T09, T10) or when stuck,
   if it's in your list. **Never pick a Fable model**: on Pro, Fable runs on paid usage credits. If Claude Code
   offers usage credits or API credits when you hit a limit, decline.
4. `/usage` shows how much of your 5-hour and weekly limits you've used.
5. Paste the kickoff prompt from `docs/PROMPTS.md`.

### What you'll see

- Sessions start in **plan mode** (set in `.claude/settings.json`): Claude Code reads and proposes, but doesn't
  edit until you approve. When it shows a plan, choose:
  - **Yes, manually approve edits**: you approve each change. Use this for all rule code (T02–T10).
  - **Yes, and use auto mode**: fewer prompts. Fine for boilerplate (Dockerfile, frontend layout, README).
  - **No, keep planning**: then say what to change.
- After you approve, the session stays in the mode you picked. Press `Shift+Tab` to get back to plan mode for
  the next task (CLAUDE.md's "plan first, wait for my OK" rule applies in every mode anyway).
- `Shift+Tab` switches mode. `Esc` stops Claude mid-step. `/rewind` (or `Esc` twice) goes back to an earlier
  point, code included. `/clear` starts a fresh conversation: use it between tasks.
- It can't run `git push`, `git remote`, `git config` or `gh` at all (blocked); you push from your own terminal.
- Its commits carry only the message you approved: no `Co-Authored-By: Claude` line (attribution is off).
- It asks before `git reset`, `git rebase`, `git commit --amend` or `rm -rf`, whatever the mode.
- Claude Code also runs inside VS Code and IntelliJ on the same Pro plan, if you'd rather see diffs there.

## Sources

- Install and first session: https://code.claude.com/docs/en/quickstart
- Permission modes and plan mode: https://code.claude.com/docs/en/permission-modes
- Permission rules (`ask`, `deny`): https://code.claude.com/docs/en/permissions
- Pro plan limits in Claude Code: https://support.claude.com/en/articles/11145838
- Fable models on Pro: https://support.claude.com/en/articles/15424964
