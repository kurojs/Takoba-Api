# syntax=docker/dockerfile:1

# ---- build stage: compiles the jar with the Maven wrapper ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Dependencies first, so this layer is cached until the pom changes
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -q -DskipTests package && cp target/*.jar app.jar

# ---- runtime stage: JRE only, non-root user ----
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home app
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar

USER app
EXPOSE 8080

# Size the heap from the container memory limit instead of the host's RAM
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
