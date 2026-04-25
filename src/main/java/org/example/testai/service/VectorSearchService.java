package org.example.testai.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class VectorSearchService {

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from", "how", "i", "in", "is",
            "it", "me", "my", "of", "on", "or", "please", "the", "to", "we", "what", "when", "where",
            "which", "who", "why", "you", "your", "hi", "hello", "hey", "good", "morning", "afternoon", "evening"
    );

    private final VectorStore vectorStore;
    private final JdbcClient jdbcClient;

    public VectorSearchService(VectorStore vectorStore, JdbcClient jdbcClient) {
        this.vectorStore = vectorStore;
        this.jdbcClient = jdbcClient;
    }

    public String findSimilarData(String question) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(question)
                    .topK(5)
                    .build();

            try {
                List<Document> documents = vectorStore.similaritySearch(searchRequest);

                if (documents.isEmpty()) {
                    return findKeywordFallback(question);
                }

                String semanticResult = documents.stream()
                        .map(Document::getText)
                        .filter(text -> text != null && !text.isBlank())
                        .collect(Collectors.joining("\n\n"))
                        .trim();
                return semanticResult.isBlank() ? findKeywordFallback(question) : semanticResult;

            } catch (Exception e) {
                System.err.println("Vector similarity search failed, using keyword fallback: " + e.getMessage());
                return findKeywordFallback(question);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return findKeywordFallback(question);
        }
    }

    private String findKeywordFallback(String question) {
        try {
            List<String> keywords = extractKeywords(question);
            if (keywords.isEmpty()) {
                return "";
            }

            String whereClause = buildKeywordWhereClause(keywords.size());
            String scoreClause = buildKeywordScoreClause(keywords.size());

            String sql = "SELECT content FROM vector_store " +
                    "WHERE content IS NOT NULL AND (" + whereClause + ") " +
                    "ORDER BY (" + scoreClause + ") DESC, id DESC LIMIT 5";

            JdbcClient.StatementSpec statement = jdbcClient.sql(sql);
            for (int i = 0; i < keywords.size(); i++) {
                statement = statement.param("term" + i, "%" + keywords.get(i) + "%");
            }

            List<String> rows = statement.query(String.class).list();
            return rows.stream()
                    .filter(row -> row != null && !row.isBlank())
                    .collect(Collectors.joining("\n\n"))
                    .trim();
        } catch (Exception e) {
            System.err.println("Keyword fallback retrieval failed: " + e.getMessage());
            return "";
        }
    }

    private List<String> extractKeywords(String question) {
        if (question == null || question.isBlank()) {
            return List.of();
        }

        String normalized = question.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s-]", " ");
        Set<String> tokens = Arrays.stream(normalized.split("\\s+"))
                .filter(token -> token != null && !token.isBlank())
                .filter(token -> token.length() > 1)
                .filter(token -> !STOP_WORDS.contains(token))
                .limit(6)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (tokens.isEmpty() && !normalized.isBlank()) {
            return List.of(normalized.trim());
        }
        return List.copyOf(tokens);
    }

    private String buildKeywordWhereClause(int count) {
        StringBuilder where = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                where.append(" OR ");
            }
            where.append("LOWER(content) LIKE LOWER(:term").append(i).append(")");
        }
        return where.toString();
    }

    private String buildKeywordScoreClause(int count) {
        StringBuilder score = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                score.append(" + ");
            }
            score.append("CASE WHEN LOWER(content) LIKE LOWER(:term").append(i).append(") THEN 1 ELSE 0 END");
        }
        return score.toString();
    }
}
