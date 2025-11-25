# Use Eclipse Temurin OpenJDK 21 as base image (replacement for deprecated openjdk images)
FROM eclipse-temurin:21-jdk-jammy

# Set working directory
WORKDIR /app

# Install necessary packages
RUN apt-get update && apt-get install -y \
    curl \
    && rm -rf /var/lib/apt/lists/*

# Copy the JAR file
COPY target/cicd-pipeline-service-*.jar app.jar

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD curl -f http://localhost:8080/api/pipelines/health || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]

