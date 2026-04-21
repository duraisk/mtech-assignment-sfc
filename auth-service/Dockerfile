# ---------- Build stage ----------
# Maven image with JDK 17 pre-installed. Build artifacts are discarded.
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /workspace

# Copy pom first so layer caching works across source changes.
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

# Copy sources and produce the fat jar.
COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

# ---------- Runtime stage ----------
# Distroless provides the JRE without a shell or package manager. This
# dramatically reduces the attack surface (no apt, no bash, no curl available
# for an attacker who achieves RCE).
FROM gcr.io/distroless/java17-debian12:nonroot AS runtime

# Run as the built-in non-root user (uid 65532).
USER nonroot:nonroot

WORKDIR /app
COPY --from=build --chown=nonroot:nonroot /workspace/target/auth-service.jar /app/app.jar

EXPOSE 8081

# Tune JVM memory defaults; can be overridden at deploy time.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

# Distroless has no shell, so use exec form.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
