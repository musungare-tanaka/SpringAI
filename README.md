# TestAI Application

This is a Spring Boot application that uses OpenAI and pgvector for vector similarity search.

## Docker Deployment

This application is containerized using Docker and can be deployed on platforms like Railway.

### Prerequisites

- Docker and Docker Compose installed on your local machine
- An OpenAI API key

### Local Development

1. Clone the repository
2. Update the OpenAI API key in `src/main/resources/application.properties` or `src/main/resources/application-docker.properties`
3. Run the application using Docker Compose:

```bash
docker-compose up
```

The application will be available at http://localhost:8082

### Pushing to Git and Deploying to Railway

To deploy this application to Railway, you first need to push it to a Git repository (like GitHub):

1. Initialize a Git repository (if not already done):
   ```bash
   git init
   ```

2. Add all files to the repository:
   ```bash
   git add .
   ```

3. Commit the changes:
   ```bash
   git commit -m "Initial commit with Docker configuration"
   ```

4. Create a new repository on GitHub (or another Git provider)

5. Connect your local repository to the remote repository:
   ```bash
   git remote add origin https://github.com/yourusername/your-repo-name.git
   ```

6. Push your code to the remote repository:
   ```bash
   git push -u origin main
   ```
   (Use `master` instead of `main` if that's your default branch)

### Deploying to Railway

Once your code is on GitHub, you can deploy it to Railway:

1. Create a new project in Railway
2. Connect your GitHub repository
3. Railway will automatically detect the Docker Compose configuration
4. Add the following environment variables:
   - `SPRING_PROFILES_ACTIVE=docker`
   - `SPRING_DATASOURCE_URL=jdbc:postgresql://pgvector:5432/spring`
   - `SPRING_DATASOURCE_USERNAME=postgres`
   - `SPRING_DATASOURCE_PASSWORD=root` (use a secure password)
   - `SPRING_AI_OPENAI_API_KEY=your-openai-api-key`

5. Set up a Railway volume for persistent storage:
   - Go to the "Volumes" tab in your Railway project
   - Create a new volume
   - Attach the volume to your pgvector service
   - Set the mount path to `/var/lib/postgresql/data`

6. Deploy the application

Railway will use the Docker Compose configuration to deploy both the application and the pgvector database, with persistent storage managed by Railway volumes.

## API Endpoints

- `/simplify-question?question=your question here` - Get an answer to your question
- `/default-question` - Get an answer to the default question "What is joinai"

## Architecture

The application uses:
- Spring Boot for the web application
- OpenAI for generating responses
- pgvector for vector similarity search
- Docker for containerization

All components, including the vector store, are included in the Docker configuration, making it easy to deploy on platforms like Railway.
