package org.example.testai;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.*;
import org.springframework.ai.vectorstore.SearchRequest;

import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@CrossOrigin("*")
public class JoinaiController {

    private final ChatModel chatModel;
    private final VectorStore vectorStore;

    // Session keys for storing data
    private static final String SESSION_PENDING_QUESTION = "pendingQuestion";
    private static final String SESSION_PENDING_TIMESTAMP = "pendingTimestamp";

    private static final String PROMPT = """
            Your task is to answer the questions about the Joinai. Use the information from the DOCUMENTS
            section to provide accurate answers. If unsure or if the answer isn't found in the DOCUMENTS section,
            simply state that you don't know the answer, I recommend you should contact support.

            QUESTION:
            {input}

            DOCUMENTS:
            {documents}
            """;

    public JoinaiController(ChatModel chatModel, VectorStore vectorStore) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
    }

    /**
     * Get client IP address for logging/debugging
     */
    private String getClientIpAddress(QuestionRequest request) {
        // This is a simplified version - in a real web app you'd get this from HttpServletRequest
        return "Unknown IP";
    }

    @PostMapping("/simplify-question")
    public String simplify(@RequestBody QuestionRequest request, HttpSession session) {
        String question = request.getQuestion();
        String email = request.getEmail();

        System.out.println("=== NEW REQUEST ===");
        System.out.println("Session ID: " + session.getId());
        System.out.println("User IP: " + getClientIpAddress(request));
        System.out.println("Question: " + question);
        System.out.println("Email: " + email);
        System.out.println("Session Creation Time: " + new java.util.Date(session.getCreationTime()));
        System.out.println("Session Last Accessed: " + new java.util.Date(session.getLastAccessedTime()));

        // STEP 1: Check if this looks like an email submission
        if (question != null && !question.isBlank() &&
                isLikelyEmail(question) &&
                (email == null || email.isBlank())) {

            System.out.println("Detected email submission in question field");

            // Extract the email from the question
            String extractedEmail = extractEmail(question);
            if (extractedEmail == null) {
                extractedEmail = question.trim();
            }

            System.out.println("Extracted email: " + extractedEmail);

            // STEP 2: Retrieve the original question from session
            String originalQuestion = (String) session.getAttribute(SESSION_PENDING_QUESTION);
            Long timestamp = (Long) session.getAttribute(SESSION_PENDING_TIMESTAMP);

            System.out.println("Original question from session: " + originalQuestion);

            if (originalQuestion != null && !originalQuestion.isBlank()) {
                System.out.println("✅ SUCCESS: Found original question in session");

                // STEP 3: Process the support ticket
                processSupportTicket(extractedEmail, originalQuestion, timestamp);

                // STEP 4: Clean up session
                session.removeAttribute(SESSION_PENDING_QUESTION);
                session.removeAttribute(SESSION_PENDING_TIMESTAMP);

                return "Thank you! We've received your email address (" + extractedEmail +
                        ") and our support team will contact you soon regarding your question: \"" +
                        originalQuestion + "\"";
            } else {
                System.out.println("⚠️ WARNING: No original question found in session");
                return "Thank you! We've received your email address (" + extractedEmail +
                        ") and our support team will contact you soon.";
            }
        }

        // STEP 5: Handle regular questions
        if (question == null || question.isBlank()) {
            question = "What is joinai";
        }

        try {
            // Get AI response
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

            System.out.println("AI Response: " + response);

            // STEP 6: Check if AI doesn't know the answer
            if (isUnknownResponse(response)) {
                System.out.println("🔍 AI doesn't know the answer - preparing for email collection");

                if (email != null && !email.isBlank()) {
                    // User provided email immediately
                    System.out.println("Email provided with question - processing support ticket");
                    processSupportTicket(email, question, System.currentTimeMillis());
                } else {
                    // STEP 7: Store question in session and ask for email
                    session.setAttribute(SESSION_PENDING_QUESTION, question);
                    session.setAttribute(SESSION_PENDING_TIMESTAMP, System.currentTimeMillis());

                    System.out.println("📝 Stored question in session: " + question);
                    System.out.println("Session will expire in: " + session.getMaxInactiveInterval() + " seconds");

                    response += "\n\nPlease provide your email address so our support team can follow up with you directly.";
                }
            }

            return response;

        } catch (Exception e) {
            System.err.println("Error processing request: " + e.getMessage());
            e.printStackTrace();
            return "An error occurred while processing your request. Please try again.";
        }
    }

    /**
     * Check if the AI response indicates it doesn't know the answer
     */
    private boolean isUnknownResponse(String response) {
        String lowerResponse = response.toLowerCase();
        return lowerResponse.contains("don't know") ||
                lowerResponse.contains("don't have") ||
                lowerResponse.contains("contact support") ||
                lowerResponse.contains("unsure");
    }

    /**
     * Process and store the support ticket
     */
    private void processSupportTicket(String email, String question, Long timestamp) {
        System.out.println("🎫 CREATING SUPPORT TICKET:");
        System.out.println("   Email: " + email);
        System.out.println("   Question: " + question);
        System.out.println("   Timestamp: " + new java.util.Date(timestamp != null ? timestamp : System.currentTimeMillis()));

        // TODO: Implement your actual support ticket creation logic here
        // Examples:
        // - Send email to support team
        // - Save to database
        // - Add to support queue
        // - Send to external ticketing system

        // For now, just log it
        System.out.println("✅ Support ticket created successfully");
    }

    /**
     * Optional: Add endpoint to check session status (for debugging)
     */
    @GetMapping("/session-status")
    public Map<String, Object> getSessionStatus(HttpSession session) {
        Map<String, Object> status = new HashMap<>();
        status.put("sessionId", session.getId());
        status.put("pendingQuestion", session.getAttribute(SESSION_PENDING_QUESTION));
        status.put("pendingTimestamp", session.getAttribute(SESSION_PENDING_TIMESTAMP));
        status.put("maxInactiveInterval", session.getMaxInactiveInterval());
        return status;
    }

    /**
     * Optional: Add endpoint to clear session (for debugging)
     */
    @PostMapping("/clear-session")
    public String clearSession(HttpSession session) {
        session.removeAttribute(SESSION_PENDING_QUESTION);
        session.removeAttribute(SESSION_PENDING_TIMESTAMP);
        return "Session cleared";
    }

    /**
     * Check if a string contains an email address
     */
    private boolean isLikelyEmail(String text) {
        String trimmedText = text.trim();
        return trimmedText.matches(".*[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}.*");
    }

    /**
     * Extract email address from text
     */
    private String extractEmail(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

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
                if (e.getMessage() != null &&
                        (e.getMessage().contains("type \"vector\" does not exist") ||
                                e.getMessage().contains("Unknown type vector"))) {
                    System.err.println("Error: The pgvector extension is not properly enabled in the database.");
                    return "The database is not properly configured for vector similarity search. " +
                            "Please contact the administrator to enable the pgvector extension.";
                } else {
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
