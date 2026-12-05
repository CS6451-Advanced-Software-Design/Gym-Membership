# One Dockerfile for every service: Compose passes the module to build as SERVICE (gateway, billing, ...)
ARG SERVICE

# Builds that module's jar. Tests run in CI, so they are skipped here. No BuildKit cache mount: Railway only accepts
# one with an id tied to a single Railway service, and this Dockerfile serves them all
FROM eclipse-temurin:21-jdk-noble AS build
ARG SERVICE
WORKDIR /app
COPY . .
RUN ./mvnw -B -q package -pl "$SERVICE" -am -DskipTests \
    && cp "$SERVICE"/target/"$SERVICE"-*.jar app.jar

# Runs the jar on a JRE. A service keeps its JSON files in /data, on a volume of its own
FROM eclipse-temurin:21-jre-noble
WORKDIR /app
COPY --from=build /app/app.jar app.jar
ENV GYM_PERSISTENCE_DIRECTORY=/data
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
