# Stage 1 — Build
FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /app
COPY pom.xml .
# Vendored Vertragspakete (de.sdlc:*) aus backend/libs/maven-repo: liegen im Build-
# context, damit der Image-Build ohne Zugang zum privaten Quell-Repo auskommt.
COPY libs ./libs
# Dependencies vorab cachen (Layer-Cache bei unveränderter pom.xml)
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q && \
    cp $(find /app/target -maxdepth 1 -name "*.jar" ! -name "*original*") /app/actor.jar

# Stage 2 — Runtime
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
# Alpine-Sicherheitsupdates (busybox, openssl) einspielen; Basis-Image allein
# enthält die gefixten Versionen noch nicht (Trivy HIGH-Funde im CI).
RUN apk upgrade --no-cache && \
    addgroup -S actor && adduser -S -G actor actor && \
    mkdir -p /app/uploads && chown -R actor:actor /app
COPY --from=build --chown=actor:actor /app/actor.jar app.jar
USER actor
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --retries=3 --start-period=15s \
  CMD wget -qO- http://localhost:8080/api/v1/health/ping || exit 1

ENTRYPOINT ["java", "-XX:+TieredCompilation", "-XX:TieredStopAtLevel=1", "-jar", "app.jar"]
