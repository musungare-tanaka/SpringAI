package org.example.testai;


import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.*;
import org.springframework.ai.vectorstore.SearchRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@CrossOrigin("*")
public class JoinaiController {

    private final ChatModel chatModel;
    private final VectorStore vectorStore;

    private static final String PROMPT = """
            Your task is to answer the questions about the Joinai. Use the information from the DOCUMENTS
            section to provide accurate answers. If unsure or if the answer isn't found in the DOCUMENTS section,\s
            simply state that you don't know the answer, I recommend you should contact support.

            QUESTION:
            {input}

            DOCUMENTS:
            {documents}
           \s""";

    public JoinaiController(ChatModel chatModel, VectorStore vectorStore) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
    }

    @PostMapping("/simplify-question")
    public String simplify(@RequestBody QuestionRequest request) {
        String question = request.getQuestion();
        String email = request.getEmail();

        // Check if this is an email submission in response to a previous prompt
        if (question != null && !question.isBlank() && 
            isLikelyEmail(question) && 
            (email == null || email.isBlank())) {
            // This looks like an email submission in the question field
            System.out.println("Detected email submission in question field: " + question);
            // Store the email for future use
            request.setEmail(question.trim());
            return "Thank you! We've received your email address (" + question.trim() + ") and our support team will contact you soon.";
        }

        if (question == null || question.isBlank()) {
            question = "What is joinai";
        }

        try {
            String documents = findSimilarData(question);
            PromptTemplate template = new PromptTemplate(PROMPT);
            Map<String, Object> promptParameters = new HashMap<>();
            promptParameters.put("input", question);
            promptParameters.put("documents", documents);

            String response = chatModel
                    .call(template.create(promptParameters))
                    .getResult()
                    .getOutput()
                    .getText();

            // Check if the response indicates that the AI doesn't know the answer
            if (response.toLowerCase().contains("don't know") || 
                response.toLowerCase().contains("don't have") || 
                response.toLowerCase().contains("contact support")) {
                if (email != null && !email.isBlank()) {
                    System.out.println("User email for follow-up: " + email);
                } else {
                    System.out.println("No email provided for follow-up.");
                    // Modify the response to ask for the user's email
                    response += "\n\nPlease provide your email address so our support team can follow up with you directly.";
                }
            }

            return response;
        } catch (Exception e) {
            return "An error occurred while processing your request. Please try again.";
        }
    }



    /**
     * Checks if a string is likely to be an email address.
     * This is a simple validation that checks for basic email format.
     */
    private boolean isLikelyEmail(String text) {
        // Basic email pattern check
        String trimmedText = text.trim();
        return trimmedText.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    private String findSimilarData(String question) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(question)
                    .topK(5)
                    .build();

            try {
                List<Document> documents = vectorStore.similaritySearch(searchRequest);
                return documents.stream()
                        .map(Document::getText)
                        .collect(Collectors.joining("\n"));
            } catch (Exception e) {
                // Check if the error is related to the vector type not existing
                if (e.getMessage() != null && 
                    (e.getMessage().contains("type \"vector\" does not exist") || 
                     e.getMessage().contains("Unknown type vector"))) {
                    System.err.println("Error: The pgvector extension is not properly enabled in the database.");
                    System.err.println("Please ensure that:");
                    System.err.println("1. The PostgreSQL database has the pgvector extension installed");
                    System.err.println("2. The database user has permission to create extensions");
                    System.err.println("3. The extension has been enabled with CREATE EXTENSION vector;");

                    // Return a more helpful message for the user
                    return "The database is not properly configured for vector similarity search. " +
                           "Please contact the administrator to enable the pgvector extension.";
                } else {
                    // For other errors, print the stack trace and return a generic message
                    e.printStackTrace();
                    return "An error occurred during similarity search: " + e.getMessage();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "No relevant documents found.";
        }
    }


}
