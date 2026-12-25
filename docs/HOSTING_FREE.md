# Running everything for free until 31 Jan

AccioJob needs the live link up until 31 Jan, and companies open it. Free tiers change often: check each
limit on the provider's page before you rely on it. Figures below were checked on 22 December 2026.

## The setup

| Piece | Free option | Limits that matter |
|---|---|---|
| App (Spring Boot + React build) | **Render free web service** (Docker), no card | 512 MB RAM and 0.1 CPU ([compute plans](https://render.com/docs/compute-plans)); sleeps after 15 min without traffic and takes about a minute to wake; 750 free hours a month **per workspace**, enough for exactly one service running all month, so don't add a second; 500 build minutes a month; local disk is wiped on every redeploy or sleep |
| Keep-alive | **cron-job.org** (free): GET `/api/health` every 10 minutes; add UptimeRobot as a backup | Ping a real route of yours; Render answers `/robots.txt` itself without waking the app |
| Database | **Neon free** Postgres, no card | 100 CU-hours per project per month; scales to zero after 5 idle minutes (can't be disabled) and wakes in under a second; if you hit a monthly limit, compute stops until the next month |
| LLM | **Gemini free tier** (Google AI Studio key), three free models tried in order | Per project and per model, no published number, so read yours in AI Studio. Google may use free-tier prompts to improve its products, so tell users not to type private details |
| Building the code | **Claude Code on your Pro plan** | Included in Pro, shared with your Claude chat usage, with a 5-hour session limit and a weekly limit |

Claude can't power Genie: a Pro plan doesn't include API access (the Claude API is billed separately
through the Claude Console). Use Claude Code to **build**, Gemini to **run** Genie.

## Make Spring Boot fit in 512 MB and 0.1 CPU

Measured on 22 Dec with a small test app (same libraries, one MCP tool set, Genie's loop), held to a tenth of one
processor core on this PC. On Render itself, the T00 skeleton
(web part only) starts in 15 s. Measure again when the MCP and AI libraries are in (T01).

| | Result |
|---|---|
| Start-up, plain jar | 121 s |
| Start-up, unpacked jar + class cache | **60 s** |
| First chat after a start | 14 to 24 s; later chats 2 to 4 s (without the AI's own thinking time) |
| Five chats at once | 6.5 to 10 s each, none failed |
| Memory, after 10,000 tool calls | peak 358 MB of the 512 |
| The finished app on 26 Dec, 120 chats with a stand-in for Gemini, three at a time (on Windows, not on Render) | peak 405 MB |

**Class cache:** Java normally reads and checks thousands of classes on every start. We start the app once while the
image is built, Java writes down what it loaded, and later starts reuse that file. It's
[Spring Boot's documented way](https://docs.spring.io/spring-boot/reference/packaging/container-images/dockerfiles.html)
for Java 21. The Dockerfile (each piece is tried, but the whole file gets its first run in T00):

```dockerfile
# 1. The React app
FROM node:24-slim AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. The jar, with the React build inside, then unpacked
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# "sh mvnw", because a script committed from Windows isn't marked as runnable
RUN sh mvnw -q dependency:go-offline
COPY src/ src/
COPY --from=web /web/dist/ src/main/resources/static/
RUN sh mvnw -q package -DskipTests && java -Djarmode=tools -jar target/twiggy.jar extract --destination /app

# 3. What runs on Render
FROM bellsoft/liberica-openjre-debian:21-cds
WORKDIR /app
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:MaxRAMPercentage=50 -XX:MaxMetaspaceSize=160m"
COPY --from=build /app/ ./
COPY data/ data/
# One start without a database, only to record the class cache
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
    -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
    -Dspring.datasource.url=jdbc:postgresql://localhost:1/none -Dspring.ai.google.genai.api-key=none \
    -jar twiggy.jar
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "twiggy.jar"]
```

- The memory flags live in the Dockerfile, so the recording and the real start use the same ones. Nothing to set on
  Render. Half of the memory for the heap was enough, and leaves room for everything else Java needs.
- That one start has no database, so nothing may read it in a constructor: the seeder and the `Catalog` load in an
  `ApplicationRunner`, which runs after the start. `/api/health` answers 503 until the catalogue is loaded, and
  Render's health check path is `/api/health`, so a new deploy gets visitors only when it's ready.
- `server.tomcat.threads.max=30`: the default of 200 threads can use more memory than we have.
- Load only what you use: no actuator extras, no devtools in the image.
- **After every deploy, send Genie one message yourself.** The first chat after a start is the slow one: better you
  than a judge.
- Render → Settings → Build Filters → Ignored Paths: `docs/**`, `*.md`. A docs commit then doesn't restart the site.
- Test locally like Render before deploying:
  `docker run -m 512m --cpus 0.1 -p 8080:8080 --env-file .env twiggy`. Note the startup time and memory.

## Let Neon sleep (or you'll burn the free compute)

- HikariCP: `maximum-pool-size=5`, `minimum-idle=0`, `idle-timeout=60000`, so idle connections close and Neon
  can scale to zero. Don't drop these: by default Hikari keeps idle connections and pings each one every 2
  minutes, Neon would never sleep, and 100 CU-hours last about 17 days, not until 31 Jan.
- `/api/health` must **not** touch the database. The keep-alive pings it every 10 minutes all month.
- Use Neon's pooled connection string; add `sslmode=require`.

## Stay inside the free LLM quotas

- `GEMINI_MODELS=gemini-3.5-flash-lite,gemini-3.1-flash-lite,gemini-3.6-flash`; put the one that does best on our intents
  first. My limits in AI Studio: <requests a day / a minute for each model: fill in during T01>.
- On a 429 (quota used up): the next model at once, nobody waits → "Genie is busy" when all three have failed.
- Daily caps on `/api/chat` (per user, and `CHAT_DAILY_LIMIT` in total), because the link is public until 31 Jan.
- The evals and the live site share one quota. It resets at midnight Pacific, 13:30 IST. Leave about 7 seconds
  between eval turns.

## Environment variables (Render → Environment)

`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `GEMINI_API_KEY`, `GEMINI_MODELS`, `CHAT_DAILY_LIMIT` and
`SIM_SPEED=10`. Since T02 the app can't start without `DATABASE_URL`, so enter the three database values before you deploy it.

## If Render free isn't enough

**Plan B, same Dockerfile: Vercel's container runtime.** It's in beta on every plan, including the free Hobby one:
1 vCPU, 2 GB, at most 5 minutes per request, and it scales down after 5 minutes without traffic. That's far more
CPU than Render free, but it's a beta we haven't tried. Switch only if start-up or response times on Render are bad.

All of these are free but need a payment card at sign-up: Koyeb (one small service), Oracle Cloud Always Free
(the most RAM, more setup), Google Cloud Run (scales to zero, slow Java cold starts). Hugging Face Spaces is no
longer a safe bet: free Docker Spaces have been restricted since mid-2026.

## Sources

- Render free tier: https://render.com/docs/free · build minutes: https://render.com/docs/build-pipeline · build
  filters: https://render.com/docs/monorepo-support
- Class cache: https://docs.spring.io/spring-boot/reference/packaging/container-images/dockerfiles.html · starting without
  a database: https://github.com/spring-projects/spring-lifecycle-smoke-tests (READMEs of `data-jpa` and `flyway`)
- Vercel containers: https://vercel.com/docs/functions/runtimes/container
- Gemini free models: https://aistudio.google.com/docs/pricing · shutdown dates:
  https://aistudio.google.com/docs/deprecations · limits: https://ai.google.dev/gemini-api/docs/rate-limits
- Hikari defaults: https://github.com/brettwooldridge/HikariCP#readme
- Neon free plan: https://neon.com/faqs/free-plan-limits-and-quotas
- Claude plans vs API: https://support.claude.com/en/articles/9876003
- Claude Code on Pro: https://support.claude.com/en/articles/11145838
