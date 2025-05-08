package org.example.testai;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class DataLoader {
    private final VectorStore vectorStore;
    private final JdbcClient jdbcClient;
    @Value("classpath:/support.pdf")
    private Resource resource;

    public DataLoader(VectorStore vectorStore, JdbcClient jdbcClient) {
        this.vectorStore = vectorStore;
        this.jdbcClient = jdbcClient;
    }

    @PostConstruct
    public void init() {
        try {
            // First, try to enable the required extensions
            try {
                System.out.println("Enabling PostgreSQL extensions...");
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS vector").update();
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS hstore").update();
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"").update();
                System.out.println("Extensions enabled successfully");
            } catch (Exception e) {
                System.out.println("Warning: Could not enable extensions. This might be because the user doesn't have superuser privileges: " + e.getMessage());
                // Continue anyway, as the extensions might already be enabled
            }

            // Then ensure the table exists
            System.out.println("Creating vector_store table if it doesn't exist...");
            jdbcClient.sql("CREATE TABLE IF NOT EXISTS vector_store (" +
                    "id uuid DEFAULT uuid_generate_v4() PRIMARY KEY, " +
                    "content text, " +
                    "metadata jsonb, " +
                    "embedding vector(1536)" +
                    ")")
                    .update();
            System.out.println("Table created or already exists");

            // Then create the index if it doesn't exist
            try {
                System.out.println("Creating index if it doesn't exist...");
                jdbcClient.sql("CREATE INDEX IF NOT EXISTS vector_store_embedding_idx ON vector_store " +
                        "USING HNSW (embedding vector_cosine_ops)")
                        .update();
                System.out.println("Index created or already exists");
            } catch (Exception e) {
                System.out.println("Warning: Could not create index. This might be because the vector extension is not enabled: " + e.getMessage());
            }

            // Now check if we need to load data
            Integer count = jdbcClient.sql("SELECT COUNT(*) from vector_store")
                    .query(Integer.class).single();

            System.out.println("count the number of records : " + count);

            if (count == 0) {
                System.out.println("No vector store found");
                PdfDocumentReaderConfig config =
                        PdfDocumentReaderConfig.builder().withPagesPerDocument(1).build();

                PagePdfDocumentReader reader = new PagePdfDocumentReader(resource, config);

                var textSplitter = new TokenTextSplitter();
                vectorStore.accept(reader.get());
                System.out.println("Read complete.");
            }
        } catch (Exception e) {
            System.err.println("Error initializing vector store: " + e.getMessage());
            e.printStackTrace();
        }
    }

}
