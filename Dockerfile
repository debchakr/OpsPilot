# Multi-stage build: only Docker is needed, no local Maven/JDK required.
FROM maven:3.10-eclipse-temurin-21@sha256:f730a52ec8fe6a7d1de467e7e06f5dc002691ef6c631ef6b7fb166f56b6e1ba2 AS build
ARG MODULE
WORKDIR /build
COPY . .
RUN mvn -q -B -pl ${MODULE} -am clean package -DskipTests

FROM eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b
ARG MODULE
COPY --from=build /build/${MODULE}/target/*.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
