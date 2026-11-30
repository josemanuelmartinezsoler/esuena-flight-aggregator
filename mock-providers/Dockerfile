# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY . .

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl mock-providers -am package -DskipTests

FROM eclipse-temurin:21-jre

RUN groupadd --system --gid 10001 esuena && useradd --system --uid 10001 --gid esuena --no-create-home esuena
WORKDIR /app
COPY --from=build /workspace/mock-providers/target/mock-providers.jar /app/mock-providers.jar
USER esuena

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8090

HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=5 \
    CMD curl --fail --silent http://localhost:8090/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-jar", "/app/mock-providers.jar"]
