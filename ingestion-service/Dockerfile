# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY . .

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl ingestion-service -am package -DskipTests

FROM eclipse-temurin:21-jre

RUN groupadd --system --gid 10001 esuena && useradd --system --uid 10001 --gid esuena --no-create-home esuena
WORKDIR /app
COPY --from=build /workspace/ingestion-service/target/ingestion-service.jar /app/ingestion-service.jar
USER esuena

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8081

HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
    CMD curl --fail --silent http://localhost:8081/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-jar", "/app/ingestion-service.jar"]
