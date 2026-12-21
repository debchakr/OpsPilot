# Multi-stage build: only Docker is needed, no local Maven/JDK required.
FROM maven:3.10-eclipse-temurin-21@sha256:f730a52ec8fe6a7d1de467e7e06f5dc002691ef6c631ef6b7fb166f56b6e1ba2 AS build
ARG MODULE
WORKDIR /build
COPY . .
RUN mvn -q -B -pl ${MODULE} -am clean package -DskipTests

FROM eclipse-temurin:25-jre@sha256:daac5882d913911e9e6a8636545b89fa774963a97a2f18f57825d288246ff15a
ARG MODULE
COPY --from=build /build/${MODULE}/target/*.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
