# Stage 1: build
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml                          ./
COPY game-engine-service/pom.xml      ./game-engine-service/
COPY game-session-service/pom.xml     ./game-session-service/
COPY ui-service/pom.xml               ./ui-service/

RUN mvn dependency:go-offline -pl ui-service -am -q

COPY ui-service/src ./ui-service/src
RUN mvn package -pl ui-service -am -DskipTests -q

# Stage 2: runtime
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/ui-service/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
