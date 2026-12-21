# Running everything for free until 31 Jan

AccioJob needs the live link up until 31 Jan, and companies open it. Free tiers change often: check each
limit on the provider's page before you rely on it. Figures below were checked in December 2026.

## The setup

| Piece | Free option | Limits that matter |
|---|---|---|
| App (Spring Boot + React build) | **Render free web service** (Docker), no card | 512 MB RAM, 0.1 CPU; sleeps after 15 min without traffic and takes about a minute to wake; 750 free hours a month (enough for one service running all month); local disk is wiped on every redeploy or sleep |
| Keep-alive | **cron-job.org** (free): GET `/api/health` every 10 minutes; add UptimeRobot as a backup | Ping a real route of yours; Render answers `/robots.txt` itself without waking the app |
| Database | **Neon free** Postgres, no card | 100 CU-hours per project per month; scales to zero after 5 idle minutes (can't be disabled) and wakes in under a second; if you hit a monthly limit, compute stops until the next month |
| LLM | **Gemini free tier** (Google AI Studio key), no card; **Groq free tier** as fallback, no card | Per project and per model; Google publishes no fixed free quota, so read your real numbers in AI Studio. Two providers = two independent quotas |
| Building the code | **Claude Code on your Pro plan** | Included in Pro, shared with your Claude chat usage, with a 5-hour session limit and a weekly limit |

Claude can't power Genie: a Pro plan doesn't include API access (the Claude API is billed separately
through the Claude Console). Use Claude Code to **build**, Gemini to **run** Genie.

## Make Spring Boot fit in 512 MB and 0.1 CPU

- Environment variable on Render:
  `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:MaxMetaspaceSize=160m`
- Load only what you use: no actuator extras, no devtools in the image. Consider
  `spring.main.lazy-initialization=true` if startup is too slow.
- Test locally exactly like Render before deploying:
  `docker run -m 512m --cpus 0.1 -p 8080:8080 --env-file .env twiggy`. Note the startup time and memory.
- Multi-stage Dockerfile: stage 1 builds the React app (node), stage 2 builds the jar (maven) with the React
  build copied into `src/main/resources/static`, stage 3 runs on a slim JRE 21 image.

## Let Neon sleep (or you'll burn the free compute)

- HikariCP: `maximum-pool-size=5`, `minimum-idle=0`, `idle-timeout=60000`, so idle connections close and Neon
  can scale to zero.
- `/api/health` must **not** touch the database. The keep-alive pings it every 10 minutes all month.
- Use Neon's pooled connection string; add `sslmode=require`.

## Stay inside the Gemini free quota

- `GEMINI_MODEL` = a Flash-Lite model id copied from AI Studio's rate-limit page (don't trust tutorials:
  model names change). Write the real limits you see there into this file.
- Fallback: Groq free tier (https://console.groq.com, no card), through Spring AI's OpenAI starter with
  base URL `https://api.groq.com/openai`. Separate quota; Groq is named in the brief.
- On a 429, retry once after the suggested delay, then Groq, then "Genie is busy".
- Evals: run all 40 intents once a day at most, about 7 seconds apart.

## Environment variables (Render → Environment)

`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `GEMINI_API_KEY`,
`GEMINI_MODEL`, `GROQ_API_KEY`, `GROQ_MODEL`, `ADMIN_KEY` (for the open/close simulator endpoint), `SIM_SPEED=10`,
`JAVA_TOOL_OPTIONS` as above.

## If Render free isn't enough

All of these are free but need a payment card at sign-up: Koyeb (one small service), Oracle Cloud Always Free
(the most RAM, more setup), Google Cloud Run (scales to zero, slow Java cold starts). Hugging Face Spaces is no
longer a safe bet: free Docker Spaces have been restricted since mid-2026.

## Sources

- Render free tier: https://render.com/docs/free
- Neon free plan: https://neon.com/faqs/free-plan-limits-and-quotas
- Gemini limits: https://ai.google.dev/gemini-api/docs/rate-limits (your real numbers are in AI Studio)
- Claude plans vs API: https://support.claude.com/en/articles/9876003
- Claude Code on Pro: https://support.claude.com/en/articles/11145838
