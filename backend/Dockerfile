# Stage 1: Build and extract layered Spring Boot JAR
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder
WORKDIR /workspace

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests \
    && java -Djarmode=tools -jar target/zyntro-api-*.jar extract --layers --launcher --destination /workspace/extracted

# Stage 2: Minimal non-root JRE 17 runtime image
FROM eclipse-temurin:17-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -g 10001 -S zyntro \
    && adduser -u 10001 -S zyntro -G zyntro \
    && apk add --no-cache curl

COPY --from=builder --chown=zyntro:zyntro /workspace/extracted/dependencies/ ./
COPY --from=builder --chown=zyntro:zyntro /workspace/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=zyntro:zyntro /workspace/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=zyntro:zyntro /workspace/extracted/application/ ./

USER zyntro:zyntro

ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
ENV SERVER_PORT=8080

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
