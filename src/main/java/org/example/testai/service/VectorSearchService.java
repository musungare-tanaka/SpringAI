package org.example.testai.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class VectorSearchService {
    
    @Autowired
    private VectorStore vectorStore;
    
    public String findSimilarData(String question) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(question)
                    .topK(5)
                    .build();

            try {
                List<Document> documents = vectorStore.similaritySearch(searchRequest);

                if (documents.isEmpty()) {
                    return "No relevant documents found for the query.";
                }

                return documents.stream()
                        .map(Document::getText)
                        .filter(text -> text != null && !text.isBlank())
                        .collect(Collectors.joining("\n\n"));

            } catch (Exception e) {
                if (e.getMessage() != null &&
                        (e.getMessage().contains("type \"vector\" does not exist") ||
                                e.getMessage().contains("Unknown type vector"))) {
                    System.err.println("Error: The pgvector extension is not properly enabled in the database.");
                    return "The database is not properly configured for vector similarity search. " +
                            "Please contact the administrator to enable the pgvector extension.";
                } else {
                    e.printStackTrace();
                    return "An error occurred during similarity search. Using fallback information.";
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "No relevant documents found due to search error.";
        }
    }
}