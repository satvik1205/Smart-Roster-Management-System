# ---------------------------------------------------------------------------
# Smart Roster backend image.
#
# Stage 1 compiles the Spring Boot jar with Maven. Stage 2 keeps only a JRE and
# the jar, so the final image is small enough for Render's free instance.
#
# Build context is the backend/ directory (Render Root Directory = backend).
# COPY sources are therefore relative to backend/, not the repository root:
#   backend/pom.xml -> pom.xml
#   backend/src     -> src
#
# Render sets PORT at runtime. The entrypoint passes it to Spring Boot and
# falls back to 8080 for local Docker usage.
# ---------------------------------------------------------------------------

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Resolve dependencies before copying sources so ordinary code changes reuse
# the dependency layer.
COPY pom.xml ./pom.xml
RUN mvn -B -ntp -DskipTests dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:17-jre-jammy AS runtime

RUN groupadd --system spring \
    && useradd --system --gid spring --home-dir /app spring

WORKDIR /app
COPY --from=build /app/target/*.jar /app/app.jar
RUN chown -R spring:spring /app

USER spring
EXPOSE 8080

# Render free tier has limited memory; keep heap small and always bind to $PORT.
ENV JAVA_OPTS="-Xmx350m -Xss512k -XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
