# Stage 1: build
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml                          ./
COPY game-engine-service/pom.xml      ./game-engine-service/
COPY game-session-service/pom.xml     ./game-session-service/
COPY ui-service/pom.xml               ./ui-service/

RUN mvn dependency:go-offline -pl game-session-service -am -q

COPY game-session-service/src ./game-session-service/src
RUN mvn package -pl game-session-service -am -DskipTests -q

# Stage 2: runtime
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/game-session-service/target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
