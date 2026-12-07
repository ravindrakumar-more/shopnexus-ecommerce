# syntax=docker/dockerfile:1.7
# ─────────────────────────────────────────────────────────────────────────────
# ShopNexus: SINGLE-APPLICATION image (UI + API in one Spring Boot jar).
#   docker build -t shopnexus-app .
#   docker run -p 8081:8081 --env-file .env shopnexus-app      # http://localhost:8081
# The React build is copied into the backend's static resources, so one container serves the storefront,
# the admin console and /api. (Multi-image alternative: shopnexus-api/Dockerfile + shopnexus-ui/Dockerfile.)
# ─────────────────────────────────────────────────────────────────────────────

# ---- 1. build the UI ----
FROM node:24-alpine AS ui
WORKDIR /ui
COPY shopnexus-ui/package.json shopnexus-ui/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY shopnexus-ui/ ./
# public build-time settings (same origin: the API is served by the same app, so no base URL)
ARG VITE_AUTH0_DOMAIN=""
ARG VITE_AUTH0_CLIENT_ID=""
ARG VITE_AUTH0_AUDIENCE="https://api.shopnexus.app"
ENV VITE_API_BASE_URL="" \
    VITE_AUTH0_DOMAIN=$VITE_AUTH0_DOMAIN \
    VITE_AUTH0_CLIENT_ID=$VITE_AUTH0_CLIENT_ID \
    VITE_AUTH0_AUDIENCE=$VITE_AUTH0_AUDIENCE
RUN npm run build

# ---- 2. build the API with the UI bundled into classpath:/static ----
FROM eclipse-temurin:25-jdk AS api
WORKDIR /src
COPY shopnexus-api/.mvn/ .mvn/
COPY shopnexus-api/mvnw shopnexus-api/pom.xml ./
RUN chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY shopnexus-api/src/ src/
COPY --from=ui /ui/dist/ src/main/resources/static/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/shopnexus-api-*.jar extract --layers --launcher --destination /extracted

# ---- 3. runtime: JRE only, non-root, layered ----
FROM eclipse-temurin:25-jre
RUN groupadd --system shopnexus && useradd --system --gid shopnexus --no-create-home shopnexus
WORKDIR /app
COPY --from=api /extracted/dependencies/ ./
COPY --from=api /extracted/spring-boot-loader/ ./
COPY --from=api /extracted/snapshot-dependencies/ ./
COPY --from=api /extracted/application/ ./
USER shopnexus
ENV PORT=8081 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=5s --start-period=120s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/${PORT} && printf "GET /actuator/health/readiness HTTP/1.0\r\nHost: localhost\r\n\r\n" >&3 && grep -q "\"UP\"" <&3'
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
