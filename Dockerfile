# Use a minimal base image with OpenJDK 17 (Temurin is now the official source)
FROM eclipse-temurin:17-jdk-jammy

LABEL author="Tanaka Musungare"

# Set working directory inside the container
WORKDIR /app

# Copy the built jar file to the container
COPY target/Joinai-Backend-0.0.1-SNAPSHOT.jar app.jar

# Expose the port your Spring Boot app runs on
EXPOSE 8082

# Set environment variables
ENV SPRING_PROFILES_ACTIVE=default

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
