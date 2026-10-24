# Multi-stage Dockerfile for HackHub (Spring Boot 3 + Java 17)
# Stage 1: Build the JAR with memory-safe options for cloud free tiers
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app

ENV MAVEN_OPTS="-Xmx400m"

COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Minimal Runtime Image
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Non-root user for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=builder /app/target/hackhub-1.0.0.jar app.jar

ENV PORT=8080
EXPOSE 8080

# Shell wrapper ensures ${PORT:-8080} expands dynamically to Render/Railway port
ENTRYPOINT ["sh", "-c", "java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Dserver.port=${PORT:-8080} -Djava.security.egd=file:/dev/./urandom -jar app.jar"]
