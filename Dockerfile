# Multi-stage build: only Docker is needed, no local Maven/JDK required.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /build
COPY . .
RUN mvn -q -B -pl ${MODULE} -am clean package -DskipTests

FROM eclipse-temurin:21-jre
ARG MODULE
COPY --from=build /build/${MODULE}/target/*.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
