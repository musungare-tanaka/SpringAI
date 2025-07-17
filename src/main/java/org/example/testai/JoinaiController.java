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

            // Extract just the email part
            String extractedEmail = extractEmail(question);
            if (extractedEmail == null) {
                // Fallback to the original behavior if extraction fails
                extractedEmail = question.trim();
            }

            // Store the email for future use
            request.setEmail(extractedEmail);

            // Get the original question if available
            String originalQuestion = request.getOriginalQuestion();
            if (originalQuestion != null && !originalQuestion.isBlank()) {
                System.out.println("User email for follow-up: " + extractedEmail + " | Question: " + originalQuestion);
                return "Thank you! We've received your email address (" + extractedEmail + ") and our support team will contact you soon regarding your question: \"" + originalQuestion + "\"";
            } else {
                return "Thank you! We've received your email address (" + extractedEmail + ") and our support team will contact you soon.";
            }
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
                // Store the original question that led to this email request
                request.setOriginalQuestion(question);
                System.out.println("Storing original question for follow-up: " + question);

                if (email != null && !email.isBlank()) {
                    System.out.println("User email for follow-up: " + email + " | Question: " + question);
                } else {
                    System.out.println("No email provided for follow-up. Question: " + question);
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
     * Checks if a string contains an email address.
     * This validation checks for basic email format within the text.
     * @return true if an email is found in the text
     */
    private boolean isLikelyEmail(String text) {
        // Basic email pattern check that finds an email within the text
        String trimmedText = text.trim();
        return trimmedText.matches(".*[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}.*");
    }

    /**
     * Extracts an email address from a string if present.
     * @param text The text to extract an email from
     * @return The extracted email address or null if none found
     */
    private String extractEmail(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        // Use regex to find the email pattern
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
        java.util.regex.Matcher matcher = pattern.matcher(text.trim());

        if (matcher.find()) {
            return matcher.group();
        }

        return null;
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
