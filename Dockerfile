FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --home /app app \
    && mkdir -p /data/audit \
    && chown -R app:app /app /data/audit
COPY --from=build /src/target/ai-delegation-layer.jar /app/app.jar
USER app
EXPOSE 8080
ENV SERVER_PORT=8080 \
    AUDIT_DIR=/data/audit
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
