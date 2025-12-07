package org.example.testai.controller;

import org.example.testai.dto.QuestionRequest;
import org.example.testai.constants.Constants;
import org.example.testai.service.*;
import org.example.testai.util.EmailValidator;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@RestController
@Validated
public class JoinaiController {

    @Autowired
    private ChatModel chatModel;

    @Autowired
    private VectorStore vectorStore;

    @Autowired
    private SupportTicketService supportTicketService;

    @Autowired
    private ResponseFormatterService formatterService;

    @Autowired
    private QuestionAnalyzerService analyzerService;

    @Autowired
    private SessionManagerService sessionManager;

    @Autowired
    private VectorSearchService vectorSearchService;

    @Autowired
    private SupportTicketProcessorService ticketProcessorService;

    @PostMapping("/simplify-question")
    public ResponseEntity<Map<String, Object>> simplify(@RequestBody QuestionRequest request,
                                                        HttpServletRequest httpRequest,
                                                        HttpSession session) {
        Map<String, Object> response = new HashMap<>();

        try {
            // Rate limiting check
            if (sessionManager.isRateLimited(session)) {
                response.put("message", "You have reached the maximum number of messages for this session. Please start a new session.");
                response.put("type", "error");
                response.put("sessionId", session.getId());
                return ResponseEntity.badRequest().body(response);
            }

            // Sanitize inputs
            String question = formatterService.sanitizeInput(request.getQuestion());
            String email = request.getEmail() != null ? request.getEmail().trim() : null;

            // STEP 1: Check if this looks like an email submission
            if (question != null && !question.isBlank() &&
                    EmailValidator.isLikelyEmail(question) &&
                    (email == null || email.isBlank())) {

                String extractedEmail = EmailValidator.extractEmail(question);
                if (extractedEmail == null) {
                    extractedEmail = question.trim();
                }

                // Validate extracted email
                if (!EmailValidator.isValidEmail(extractedEmail)) {
                    response.put("message", "Please provide a valid email address.");
                    response.put("type", "error");
                    response.put("sessionId", session.getId());
                    return ResponseEntity.badRequest().body(response);
                }

                // STEP 2: Retrieve the original question from session
                String originalQuestion = (String) session.getAttribute(Constants.SESSION_PENDING_QUESTION);
                Long timestamp = (Long) session.getAttribute(Constants.SESSION_PENDING_TIMESTAMP);

                if (originalQuestion != null && !originalQuestion.isBlank()) {
                    // STEP 3: Process the support ticket
                    ticketProcessorService.processSupportTicket(extractedEmail, originalQuestion, timestamp);

                    // STEP 4: Clean up session
                    sessionManager.clearPendingQuestion(session);

                    String responseText = "Thank you! We've received your email address (" + extractedEmail +
                            ") and our support team will contact you soon regarding your question: \"" +
                            originalQuestion + "\"";

                    response.put("message", responseText);
                    response.put("type", "success");
                    response.put("sessionId", session.getId());
                    return ResponseEntity.ok(response);
                } else {
                    // Fallback: Still create a support ticket with just the email
                    ticketProcessorService.processSupportTicket(extractedEmail,
                            "User provided email but no original question found",
                            System.currentTimeMillis());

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
            String conversationHistory = (String) session.getAttribute(
                    Constants.SESSION_CONVERSATION_HISTORY
            );
            String lastResponse = (String) session.getAttribute(
                    Constants.SESSION_LAST_RESPONSE
            );

            // Check if this is a follow-up question
            boolean isFollowUp = analyzerService.isFollowUpQuestion(question, lastResponse);
            if (isFollowUp) {
                System.out.println("Detected follow-up question indicating previous answer needs improvement");
            }

            // Get AI response
            String documents = vectorSearchService.findSimilarData(question);
            PromptTemplate template = new PromptTemplate(Constants.PROMPT);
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
            aiResponse = formatterService.formatResponse(aiResponse);

            // Update conversation history
            sessionManager.updateConversationHistory(session, question, aiResponse);

            // STEP 6: Check if AI doesn't know the answer
            if (analyzerService.isUnknownResponse(aiResponse)) {
                if (email != null && !email.isBlank() && EmailValidator.isValidEmail(email)) {
                    // User provided email immediately
                    ticketProcessorService.processSupportTicket(email, question, System.currentTimeMillis());

                    response.put("message", aiResponse + "\n\nWe've also forwarded your question to our support team at " + email);
                    response.put("type", "support_ticket_created");
                } else {
                    // STEP 7: Store question in session and ask for email
                    sessionManager.storePendingQuestion(session, question);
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
}