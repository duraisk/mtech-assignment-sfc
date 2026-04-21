# ---------- Build stage ----------
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /workspace

COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

# ---------- Runtime stage ----------
FROM gcr.io/distroless/java17-debian12:nonroot AS runtime
USER nonroot:nonroot

WORKDIR /app
COPY --from=build --chown=nonroot:nonroot /workspace/target/product-service.jar /app/app.jar

EXPOSE 8082

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
