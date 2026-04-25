package org.example.testai.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataLoader {
    private final VectorStore vectorStore;
    private final JdbcClient jdbcClient;
    private final ObjectMapper objectMapper;
    @Value("classpath:/support.pdf")
    private Resource resource;

    public DataLoader(VectorStore vectorStore, JdbcClient jdbcClient, ObjectMapper objectMapper) {
        this.vectorStore = vectorStore;
        this.jdbcClient = jdbcClient;
        this.objectMapper = objectMapper;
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
                List<Document> documents = reader.get();

                try {
                    vectorStore.accept(documents);
                    System.out.println("Vector embeddings loaded from support.pdf");
                } catch (Exception embeddingException) {
                    System.out.println("Embedding load failed, storing text-only fallback content: "
                            + embeddingException.getMessage());
                    storeDocumentsForKeywordFallback(documents);
                }
            }
        } catch (Exception e) {
            System.err.println("Error initializing vector store: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void storeDocumentsForKeywordFallback(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return;
        }

        for (Document document : documents) {
            String text = document.getText();
            if (text == null || text.isBlank()) {
                continue;
            }

            String metadata = toJson(document.getMetadata());
            jdbcClient.sql("INSERT INTO vector_store (content, metadata, embedding) " +
                            "VALUES (:content, CAST(:metadata AS jsonb), NULL)")
                    .param("content", text)
                    .param("metadata", metadata)
                    .update();
        }
        System.out.println("Stored " + documents.size() + " text-only fallback records from support.pdf");
    }

    private String toJson(Object metadata) {
        if (metadata == null) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

}
