# TestAI Application

This is a Spring Boot application that uses OpenAI and pgvector for vector similarity search.

## Super Simple Deployment Guide

Hello! This app is like a smart helper that can answer questions about Joinai. It uses AI to understand questions and give helpful answers.

Let's deploy this app together in the simplest way possible:

### Running on Your Computer

1. **Get the app**: Copy all these files to your computer
2. **Get Docker**: Install Docker on your computer (it's like a magic box that runs apps)
3. **Add your magic key**: 
   - Get an OpenAI API key from the OpenAI website
   - Open the file called `application.properties` in the `src/main/resources` folder
   - Find the line with `spring.ai.openai.api-key=` and put your key after the equals sign
4. **Start the app**: Open a command window, go to the app folder, and type:
   ```
   docker-compose up
   ```
5. **Use the app**: Open your web browser and go to: http://localhost:8082
   - Try typing a question in the box and see the answer!

That's it! Your app is running! 🎉

#### If Something Goes Wrong

- **App doesn't start**: Make sure Docker is running on your computer
- **Can't find the app**: Make sure you're going to http://localhost:8082 in your web browser
- **App starts but doesn't work**: Check that you put your OpenAI API key in the right place

### Putting It on the Internet (Railway)

1. **Put app on GitHub**:
   - Make a GitHub account at github.com
   - Make a new repository (like a folder on the internet)
   - Follow these simple commands to upload your app:
     ```
     git init
     git add .
     git commit -m "My app"
     git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPO_NAME.git
     git push -u origin main
     ```

2. **Put app on Railway**:
   - Make a Railway account at railway.app
   - Click "New Project"
   - Click "Deploy from GitHub repo"
   - Find and select your repository
   - Click "Deploy Now"
   - Add these important settings in the "Variables" tab:
     - `SPRING_PROFILES_ACTIVE` = `docker`
     - `SPRING_AI_OPENAI_API_KEY` = your OpenAI API key

   - If you're using Railway's database:
     - Create a PostgreSQL database in Railway
     - Get the connection details from the "Connect" tab
     - Add these settings (with your actual values):
       - `SPRING_DATASOURCE_URL` = `jdbc:postgresql://shuttle.proxy.rlwy.net:22793/railway`
       - `SPRING_DATASOURCE_USERNAME` = `postgres`
       - `SPRING_DATASOURCE_PASSWORD` = `your-password`
     - IMPORTANT: Don't mix username/password with the URL!
     - SUPER IMPORTANT: This app needs a special feature called "pgvector" in the database. The app will try to set this up automatically, but if you see errors about "vector type does not exist", you'll need to:
       1. Ask Railway support to enable the "pgvector" extension for your database
       2. Restart your app after they've enabled it

   - Railway will build and start your app automatically!

3. **Use your app**: 
   - Railway will give you a link to your app (look for "Deployments" → "View")
   - Share this link with friends so they can use your app too!

That's all! Now anyone on the internet can use your app! 🚀

#### If Something Goes Wrong on Railway

- **App doesn't deploy**: Check the logs in Railway to see what went wrong
- **App deploys but doesn't work**: Make sure you added all the Variables correctly
- **Database connection errors**: If you see errors like "The connection attempt failed" or "UnknownHostException", check your database connection string format. For Railway PostgreSQL databases, use this format:
  ```
  SPRING_DATASOURCE_URL=jdbc:postgresql://shuttle.proxy.rlwy.net:22793/railway
  SPRING_DATASOURCE_USERNAME=postgres
  SPRING_DATASOURCE_PASSWORD=hRPEVCSxvpGbzDNqcOfUKryWdgojaxls
  ```
  Do NOT include username and password in the URL itself.

- **SQL grammar errors**: If you see errors like "bad SQL grammar", "relation vector_store does not exist", "type vector does not exist", or "Unknown type vector", the application will now try to create the necessary tables and indexes automatically. Check the logs for more information. If you still see errors, you might need to:
  1. Make sure your database user has permission to create tables and extensions
  2. Ask Railway support to enable the pgvector extension for your database
  3. Try restarting your application after the pgvector extension is enabled

  The "type vector does not exist" error specifically means that the pgvector extension is not properly installed or enabled in your PostgreSQL database. This extension is required for vector similarity search. The application will now provide a more helpful error message when this happens, but you'll still need to ensure the extension is enabled.
- **Need more help**: Click the "Support" button in Railway

## Detailed Docker Deployment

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
   - `SPRING_AI_OPENAI_API_KEY=your-openai-api-key`

5. For database connection, you have two options:

   **Option 1: Use the built-in pgvector database from docker-compose.yml**
   - `SPRING_DATASOURCE_URL=jdbc:postgresql://pgvector:5432/spring`
   - `SPRING_DATASOURCE_USERNAME=postgres`
   - `SPRING_DATASOURCE_PASSWORD=root` (use a secure password)

   **Option 2: Use a Railway PostgreSQL database**
   - Create a PostgreSQL database in Railway
   - Get the connection details from the "Connect" tab
   - Set these environment variables (example values shown):
     ```
     SPRING_DATASOURCE_URL=jdbc:postgresql://shuttle.proxy.rlwy.net:22793/railway
     SPRING_DATASOURCE_USERNAME=postgres
     SPRING_DATASOURCE_PASSWORD=hRPEVCSxvpGbzDNqcOfUKryWdgojaxls
     ```
   - IMPORTANT: Do NOT include username and password in the URL itself
   - NOTE: The application will attempt to enable the pgvector extension and create necessary tables automatically. If you encounter issues, you may need to manually enable the pgvector extension in your Railway PostgreSQL database.
   - IMPORTANT: The pgvector extension is REQUIRED for this application to work properly. If you see errors like "type vector does not exist" or "Unknown type vector", it means the extension is not properly enabled. You may need to:
     1. Contact Railway support to enable the pgvector extension for your database
     2. Ensure your database user has the necessary permissions to create extensions
     3. Manually run `CREATE EXTENSION vector;` in your database if possible

6. Set up a Railway volume for persistent storage (if using Option 1):
   - Go to the "Volumes" tab in your Railway project
   - Create a new volume
   - Attach the volume to your pgvector service
   - Set the mount path to `/var/lib/postgresql/data`

7. Deploy the application

Railway will use the Docker Compose configuration to deploy both the application and the pgvector database, with persistent storage managed by Railway volumes.

### Separate Database Deployment Option

You can also choose to deploy the database separately from the application. This approach offers several benefits:

#### Benefits of Separate Database Deployment:
- **Scalability**: Scale your application and database independently based on their specific resource needs
- **Reliability**: Database failures won't directly impact your application and vice versa
- **Management**: Easier to manage, backup, and maintain the database separately
- **Security**: Better isolation between application and database layers
- **Cost optimization**: Choose the most appropriate instance type for each component

#### Drawbacks:
- More complex setup and configuration
- Potentially higher costs for running separate services
- Additional network latency between application and database

#### How to Deploy with a Separate Database:

1. **Create a PostgreSQL Database with pgvector**:
   - Use a managed PostgreSQL service that supports pgvector extension (like Neon, Supabase, or a self-hosted solution)
   - Ensure the pgvector extension is installed and enabled
   - Run the initialization script (init.sql) to create the necessary tables and indexes

2. **Configure Your Application**:
   - Use the provided `docker-compose-app-only.yml` file which contains only the application service:
     ```bash
     # Deploy using the app-only configuration
     docker-compose -f docker-compose-app-only.yml up
     ```
   - Update the environment variables in the file or set them in Railway to point to your external database:
     ```
     SPRING_DATASOURCE_URL=jdbc:postgresql://your-database-host:5432/your-database-name
     SPRING_DATASOURCE_USERNAME=your-database-username
     SPRING_DATASOURCE_PASSWORD=your-database-password
     ```

3. **Deploy Only the Application to Railway**:
   - Railway will now only deploy the application service
   - The application will connect to your external database

This approach gives you more flexibility and control over your database while still allowing you to deploy your application easily on Railway.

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
