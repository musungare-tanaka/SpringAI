package org.example.testai;

import org.example.testai.service.SupportTicketService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

@RestController
@Validated
public class JoinaiController {

    private final ChatModel chatModel;
    private final VectorStore vectorStore;
    private final SupportTicketService supportTicketService;

    // Session keys for storing data
    private static final String SESSION_PENDING_QUESTION = "pendingQuestion";
    private static final String SESSION_PENDING_TIMESTAMP = "pendingTimestamp";
    private static final String SESSION_CONVERSATION_HISTORY = "conversationHistory";
    private static final String SESSION_LAST_RESPONSE = "lastResponse";
    private static final String SESSION_MESSAGE_COUNT = "messageCount";

    // Constants for rate limiting and validation
    private static final int MAX_MESSAGES_PER_SESSION = 50;
    private static final int MAX_QUESTION_LENGTH = 1000;
    private static final int MAX_CONVERSATION_HISTORY_LENGTH = 6000;

    // Email validation pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    // Enhanced prompt with better formatting instructions
    private static final String PROMPT = """
            Your task is to answer questions about JoinAI. Use the information from the DOCUMENTS
            section to provide accurate answers. If unsure or if the answer isn't found in the DOCUMENTS section,
            simply state that you don't know the answer and recommend contacting support.

            If the user indicates your previous answer was incorrect or they need more information,
            try to provide a better, more detailed response based on the available information.

            FORMATTING REQUIREMENTS:
            - Write in clear, well-structured paragraphs
            - Separate different topics or features with double line breaks (\\n\\n)
            - Each main point should be in its own paragraph
            - Keep sentences concise and readable
            - Use proper punctuation and grammar
            - You can bold on  point headings to allows easy navigation and readability

            PREVIOUS CONVERSATION (if any):
            {conversationHistory}

            QUESTION:
            {input}

            DOCUMENTS:
            {documents}
            """;

    private static final String SUBJECT_GENERATION_PROMPT = """
            Generate a concise, professional email subject line for a support ticket based on the user's question.
            The subject should be clear, specific, and under 60 characters.
            
            Examples:
            - Question: "How do I reset my password?" → Subject: "Password Reset Request"
            - Question: "I'm having trouble logging into my account" → Subject: "Login Issue - Account Access"
            - Question: "What are the pricing plans available?" → Subject: "Pricing Information Request"
            
            USER QUESTION:
            {question}
            
            Generate only the subject line, no additional text:
            """;

    @Autowired
    public JoinaiController(ChatModel chatModel, VectorStore vectorStore, SupportTicketService supportTicketService) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
        this.supportTicketService = supportTicketService;
    }

    /**
     * Enhanced text formatting method for better readability
     */
    private String formatResponse(String response) {
        if (response == null || response.isBlank()) {
            return response;
        }

        // Clean up the response
        String cleaned = response.trim()
                .replaceAll("\\s+", " ")
                .replaceAll("\\s*\\.\\s*", ". ");

        // Split into sentences and structure into paragraphs
        String[] sentences = cleaned.split("(?<=\\.)\\s+");
        StringBuilder formatted = new StringBuilder();

        int sentenceCount = 0;
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (sentence.isEmpty()) continue;

            formatted.append(sentence);
            sentenceCount++;

            // Add paragraph breaks at logical points
            if (i < sentences.length - 1) {
                String nextSentence = sentences[i + 1].toLowerCase().trim();

                // Check for topic transitions that warrant paragraph breaks
                if (shouldAddParagraphBreak(nextSentence, sentenceCount)) {
                    formatted.append("\n\n");
                    sentenceCount = 0; // Reset counter for new paragraph
                } else {
                    formatted.append(" ");
                }
            }
        }

        return formatted.toString().replaceAll("\\n{3,}", "\n\n");
    }

    /**
     * Determine if a paragraph break should be added
     */
    private boolean shouldAddParagraphBreak(String nextSentence, int sentenceCount) {
        // Topic transition indicators
        String[] topicStarters = {
                "the platform", "users can", "joinai", "it offers", "features include",
                "the service", "available on", "currently", "plans to", "emphasizes"
        };

        for (String starter : topicStarters) {
            if (nextSentence.startsWith(starter)) {
                return true;
            }
        }

        // Add paragraph break after every 2-3 sentences
        return sentenceCount >= 2;
    }

    /**
     * Validate and sanitize input
     */
    private String sanitizeInput(String input) {
        if (input == null) return null;

        return input.trim()
                .replaceAll("[\\r\\n\\t]+", " ")
                .replaceAll("\\s+", " ")
                .substring(0, Math.min(input.length(), MAX_QUESTION_LENGTH));
    }

    /**
     * Check rate limiting per session
     */
    private boolean isRateLimited(HttpSession session) {
        Integer messageCount = (Integer) session.getAttribute(SESSION_MESSAGE_COUNT);
        if (messageCount == null) {
            messageCount = 0;
        }

        if (messageCount >= MAX_MESSAGES_PER_SESSION) {
            return true;
        }

        session.setAttribute(SESSION_MESSAGE_COUNT, messageCount + 1);
        return false;
    }

    /**
     * Enhanced email validation
     */
    private boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    @PostMapping("/simplify-question")
    public ResponseEntity<Map<String, Object>> simplify( @RequestBody QuestionRequest request,
                                                        HttpServletRequest httpRequest,
                                                        HttpSession session) {
        Map<String, Object> response = new HashMap<>();

        try {
            // Rate limiting check
            if (isRateLimited(session)) {
                response.put("message", "You have reached the maximum number of messages for this session. Please start a new session.");
                response.put("type", "error");
                response.put("sessionId", session.getId());
                return ResponseEntity.badRequest().body(response);
            }

            // Sanitize inputs
            String question = sanitizeInput(request.getQuestion());
            String email = request.getEmail() != null ? request.getEmail().trim() : null;

            // STEP 1: Check if this looks like an email submission
            if (question != null && !question.isBlank() &&
                    isLikelyEmail(question) &&
                    (email == null || email.isBlank())) {

                String extractedEmail = extractEmail(question);
                if (extractedEmail == null) {
                    extractedEmail = question.trim();
                }

                // Validate extracted email
                if (!isValidEmail(extractedEmail)) {
                    response.put("message", "Please provide a valid email address.");
                    response.put("type", "error");
                    response.put("sessionId", session.getId());
                    return ResponseEntity.badRequest().body(response);
                }

                // STEP 2: Retrieve the original question from session
                String originalQuestion = (String) session.getAttribute(SESSION_PENDING_QUESTION);
                Long timestamp = (Long) session.getAttribute(SESSION_PENDING_TIMESTAMP);

                if (originalQuestion != null && !originalQuestion.isBlank()) {
                    // STEP 3: Process the support ticket
                    processSupportTicket(extractedEmail, originalQuestion, timestamp);

                    // STEP 4: Clean up session
                    session.removeAttribute(SESSION_PENDING_QUESTION);
                    session.removeAttribute(SESSION_PENDING_TIMESTAMP);

                    String responseText = "Thank you! We've received your email address (" + extractedEmail +
                            ") and our support team will contact you soon regarding your question: \"" +
                            originalQuestion + "\"";

                    response.put("message", responseText);
                    response.put("type", "success");
                    response.put("sessionId", session.getId());
                    return ResponseEntity.ok(response);
                } else {
                    // Fallback: Still create a support ticket with just the email
                    processSupportTicket(extractedEmail, "User provided email but no original question found", System.currentTimeMillis());
                    String responseText = "Thank you! We've received your email address (" + extractedEmail +
                            ") and our support team will contact you soon.";

                    response.put("message", responseText);
                    response.put("type", "warning");
                    response.put("sessionId", session.getId());
                    response.put("warning", "Original question not found in session");
                    return ResponseEntity.ok(response);
                }
            }

            // STEP 5: Handle regular questions
            if (question == null || question.isBlank()) {
                question = "What is JoinAI?";
            }

            // Get conversation history from session
            String conversationHistory = (String) session.getAttribute(SESSION_CONVERSATION_HISTORY);
            String lastResponse = (String) session.getAttribute(SESSION_LAST_RESPONSE);

            // Check if this is a follow-up question indicating the previous answer was incorrect
            boolean isFollowUp = isFollowUpQuestion(question, lastResponse);
            if (isFollowUp) {
                System.out.println("Detected follow-up question indicating previous answer needs improvement");
            }

            // Get AI response
            String documents = findSimilarData(question);
            PromptTemplate template = new PromptTemplate(PROMPT);
            Map<String, Object> promptParameters = new HashMap<>();
            promptParameters.put("input", question);
            promptParameters.put("documents", documents);
            promptParameters.put("conversationHistory", conversationHistory != null ? conversationHistory : "No previous conversation");

            String aiResponse = chatModel
                    .call(template.create(promptParameters))
                    .getResult()
                    .getOutput()
                    .getText();

            // Format the AI response for better readability
            aiResponse = formatResponse(aiResponse);

            // Update conversation history
            String updatedHistory = updateConversationHistory(conversationHistory, question, aiResponse);
            session.setAttribute(SESSION_CONVERSATION_HISTORY, updatedHistory);
            session.setAttribute(SESSION_LAST_RESPONSE, aiResponse);

            // STEP 6: Check if AI doesn't know the answer
            if (isUnknownResponse(aiResponse)) {
                if (email != null && !email.isBlank() && isValidEmail(email)) {
                    // User provided email immediately
                    processSupportTicket(email, question, System.currentTimeMillis());

                    response.put("message", aiResponse + "\n\nWe've also forwarded your question to our support team at " + email);
                    response.put("type", "support_ticket_created");
                } else {
                    // STEP 7: Store question in session and ask for email
                    session.setAttribute(SESSION_PENDING_QUESTION, question);
                    session.setAttribute(SESSION_PENDING_TIMESTAMP, System.currentTimeMillis());
                    aiResponse += "\n\nPlease provide your email address so our support team can follow up with you directly.";

                    response.put("message", aiResponse);
                    response.put("type", "email_required");
                    response.put("pendingQuestion", question);
                }
            } else {
                response.put("message", aiResponse);
                response.put("type", "answer");
            }

            response.put("sessionId", session.getId());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error processing request: " + e.getMessage());

            response.put("message", "An error occurred while processing your request. Please try again.");
            response.put("type", "error");
            response.put("sessionId", session.getId());
            return ResponseEntity.internalServerError().body(response);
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
                lowerResponse.contains("unsure") ||
                lowerResponse.contains("not sure") ||
                lowerResponse.contains("unable to find") ||
                lowerResponse.contains("no information");
    }

    /**
     * Generate AI-powered subject line based on the question content
     */
    private String generateSubjectLine(String question) {
        try {
            PromptTemplate subjectTemplate = new PromptTemplate(SUBJECT_GENERATION_PROMPT);
            Map<String, Object> subjectParameters = new HashMap<>();
            subjectParameters.put("question", question);

            String generatedSubject = chatModel
                    .call(subjectTemplate.create(subjectParameters))
                    .getResult()
                    .getOutput()
                    .getText()
                    .trim();

            // Clean up the generated subject
            generatedSubject = generatedSubject.replaceAll("^\"|\"$", "").trim();

            // Ensure subject isn't too long
            if (generatedSubject.length() > 80) {
                generatedSubject = generatedSubject.substring(0, 77) + "...";
            }

            // Fallback for unusual responses
            if (generatedSubject.isEmpty() || generatedSubject.length() < 5) {
                generatedSubject = "Support Request - JoinAI";
            }

            return generatedSubject;

        } catch (Exception e) {
            System.err.println("Error generating subject line: " + e.getMessage());
            return "Support Request - JoinAI";
        }
    }

    /**
     * Process and store the support ticket with AI-generated subject
     */
    private void processSupportTicket(String email, String question, Long timestamp) {
        try {
            String aiGeneratedSubject = generateSubjectLine(question);
            supportTicketService.sendTicket(email, aiGeneratedSubject, question);
        } catch (Exception e) {
            System.err.println("Error processing support ticket: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Check session status endpoint (for debugging)
     */
    @GetMapping("/session-status")
    public ResponseEntity<Map<String, Object>> getSessionStatus(HttpSession session) {
        Map<String, Object> status = new HashMap<>();
        status.put("sessionId", session.getId());
        status.put("isNew", session.isNew());
        status.put("creationTime", new java.util.Date(session.getCreationTime()));
        status.put("lastAccessedTime", new java.util.Date(session.getLastAccessedTime()));
        status.put("maxInactiveInterval", session.getMaxInactiveInterval());
        status.put("messageCount", session.getAttribute(SESSION_MESSAGE_COUNT));
        status.put("pendingQuestion", session.getAttribute(SESSION_PENDING_QUESTION));
        status.put("pendingTimestamp", session.getAttribute(SESSION_PENDING_TIMESTAMP));

        return ResponseEntity.ok(status);
    }

    /**
     * Clear session endpoint (for debugging)
     */
    @PostMapping("/clear-session")
    public ResponseEntity<Map<String, Object>> clearSession(HttpSession session) {
        session.removeAttribute(SESSION_PENDING_QUESTION);
        session.removeAttribute(SESSION_PENDING_TIMESTAMP);
        session.removeAttribute(SESSION_CONVERSATION_HISTORY);
        session.removeAttribute(SESSION_LAST_RESPONSE);
        session.removeAttribute(SESSION_MESSAGE_COUNT);

        Map<String, Object> result = new HashMap<>();
        result.put("message", "Session cleared");
        result.put("sessionId", session.getId());
        return ResponseEntity.ok(result);
    }

    /**
     * Check if a string contains an email address
     */
    private boolean isLikelyEmail(String text) {
        String trimmedText = text.trim();
        return EMAIL_PATTERN.matcher(trimmedText).find();
    }

    /**
     * Extract email address from text
     */
    private String extractEmail(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        java.util.regex.Matcher matcher = EMAIL_PATTERN.matcher(text.trim());
        return matcher.find() ? matcher.group() : null;
    }

    /**
     * Check if the question indicates the previous answer was incorrect
     */
    private boolean isFollowUpQuestion(String question, String lastResponse) {
        if (question == null || question.isBlank() || lastResponse == null || lastResponse.isBlank()) {
            return false;
        }

        String lowerQuestion = question.toLowerCase();
        String[] indicators = {
                "wrong", "incorrect", "not right", "that's not", "that is not", "that isn't",
                "that's incorrect", "not true", "false", "try again", "not what i",
                "not what i'm asking", "not what i am asking", "not what i asked",
                "not what i meant", "not what i was asking", "can you clarify",
                "that doesn't help", "still confused", "not clear"
        };

        for (String indicator : indicators) {
            if (lowerQuestion.contains(indicator)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Update conversation history with new question and response
     */
    private String updateConversationHistory(String existingHistory, String question, String response) {
        StringBuilder history = new StringBuilder();

        // Add existing history if available
        if (existingHistory != null && !existingHistory.isBlank()) {
            history.append(existingHistory).append("\n\n");
        }

        // Add new question and response
        history.append("User: ").append(question).append("\n");
        history.append("AI: ").append(response);

        // Limit history length to prevent token overflow
        String result = history.toString();
        if (result.length() > MAX_CONVERSATION_HISTORY_LENGTH) {
            // Keep only the most recent part
            return result.substring(result.length() - MAX_CONVERSATION_HISTORY_LENGTH);
        }

        return result;
    }

    /**
     * Enhanced similarity search with better error handling
     */
    private String findSimilarData(String question) {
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