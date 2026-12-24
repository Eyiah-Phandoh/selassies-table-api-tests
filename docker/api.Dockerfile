# Builds the reservation API from its own source, unchanged. docker-compose.yml supplies "api-source".
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /api
COPY --from=api-source pom.xml .
RUN mvn -B -q dependency:go-offline
COPY --from=api-source src src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /api/target/tables-api-*.jar /api.jar
USER nobody
EXPOSE 8080
HEALTHCHECK --interval=2s --timeout=2s --start-period=60s --retries=5 \
    CMD curl --fail --silent --output /dev/null http://localhost:8080/api/tables
CMD ["java", "-jar", "/api.jar"]
