package org.example.testai.util;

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
            try {
                System.out.println("Enabling PostgreSQL extensions...");
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS vector").update();
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS hstore").update();
                jdbcClient.sql("CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"").update();
            } catch (Exception e) {
                System.out.println("Warning: Could not enable extensions. This might be because the user doesn't have superuser privileges: " + e.getMessage());

            }
            jdbcClient.sql("CREATE TABLE IF NOT EXISTS vector_store (" +
                    "id uuid DEFAULT uuid_generate_v4() PRIMARY KEY, " +
                    "content text, " +
                    "metadata jsonb, " +
                    "embedding vector(1536)" +
                    ")")
                    .update();

            try {
                jdbcClient.sql("CREATE INDEX IF NOT EXISTS vector_store_embedding_idx ON vector_store " +
                        "USING HNSW (embedding vector_cosine_ops)")
                        .update();
            } catch (Exception e) {
            }

            Integer count = jdbcClient.sql("SELECT COUNT(*) from vector_store")
                    .query(Integer.class).single();
            System.out.println("count the number of records : " + count);

            if (count == 0) {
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
