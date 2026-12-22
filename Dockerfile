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
