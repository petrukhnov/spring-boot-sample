ARG SERVICE

FROM docker.io/library/eclipse-temurin:25-jdk AS build
ARG SERVICE
WORKDIR /workspace
COPY . .
RUN chmod +x gradlew && ./gradlew ":${SERVICE}:bootJar" --no-daemon

FROM docker.io/library/eclipse-temurin:25-jre
ARG SERVICE
WORKDIR /app
COPY --from=build /workspace/${SERVICE}/build/libs/${SERVICE}.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
