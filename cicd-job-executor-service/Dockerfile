# Use Eclipse Temurin OpenJDK 21 as base image (replacement for deprecated openjdk images)
FROM eclipse-temurin:21-jdk-jammy

# Set working directory
WORKDIR /app

# Install necessary packages
RUN apt-get update && apt-get install -y \
    curl \
    wget \
    git \
    maven \
    && rm -rf /var/lib/apt/lists/*

# Copy the JAR file
COPY target/cicd-job-executor-service-*.jar app.jar

# Expose port
EXPOSE 8082

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
    CMD curl -f http://localhost:8082/job-executor/api/jobs/health || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
