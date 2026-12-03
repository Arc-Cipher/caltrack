FROM ubuntu:latest
LABEL authors="Waees ansari"

ENTRYPOINT ["top", "-b"]

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy pom first so dependency downloads are cached between builds
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
# Tests are skipped here: contextLoads needs a live DB. Run tests in CI instead.
RUN mvn -q -B -DskipTests package

# ---------- run stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Don't run as root inside the container
RUN useradd --system --create-home appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]