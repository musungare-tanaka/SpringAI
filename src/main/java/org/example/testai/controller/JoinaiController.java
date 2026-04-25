package org.example.testai.controller;

import org.example.testai.dto.QuestionRequest;
import org.example.testai.dto.TicketContextDTO;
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
import java.util.Optional;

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

    @Autowired
    private TicketContextService ticketContextService;

    @Autowired
    private TicketDetectionService ticketDetectionService;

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
            question = question == null || question.isBlank() ? "Hello" : question.trim();
            String email = request.getEmail() != null ? request.getEmail().trim() : null;

            // If we already asked for an email to open a ticket, process it first.
            String pendingQuestion = (String) session.getAttribute(Constants.SESSION_PENDING_QUESTION);
            if (pendingQuestion != null && !pendingQuestion.isBlank()) {
                String resolvedEmail = null;
                if (email != null && !email.isBlank() && EmailValidator.isValidEmail(email)) {
                    resolvedEmail = email;
                } else {
                    String extractedEmail = EmailValidator.extractEmail(question);
                    if (extractedEmail != null && EmailValidator.isValidEmail(extractedEmail)) {
                        resolvedEmail = extractedEmail;
                    }
                }

                if (resolvedEmail != null) {
                    Long pendingTimestamp = (Long) session.getAttribute(Constants.SESSION_PENDING_TIMESTAMP);
                    ticketProcessorService.processSupportTicket(
                            resolvedEmail,
                            pendingQuestion,
                            pendingTimestamp != null ? pendingTimestamp : System.currentTimeMillis(),
                            Constants.CHANNEL_WEB,
                            "Ticket opened after unknown-answer email follow-up in web chat."
                    );
                    sessionManager.clearPendingQuestion(session);
                    ticketContextService.resolveFromIdentifiers(session, resolvedEmail, resolvedEmail);

                    String responseText = "Thank you. I’ve opened a support ticket for " + resolvedEmail
                            + " and our agents will follow up.";
                    sessionManager.updateConversationHistory(session, question, responseText);

                    response.put("message", responseText);
                    response.put("type", "support_ticket_created");
                    response.put("sessionId", session.getId());
                    response.put("activeTicketId", sessionManager.getActiveTicketId(session));
                    return ResponseEntity.ok(response);
                }

                response.put("message", "Please provide a valid email address so I can open your support ticket.");
                response.put("type", "email_required");
                response.put("pendingQuestion", pendingQuestion);
                response.put("sessionId", session.getId());
                return ResponseEntity.ok(response);
            }

            boolean containsIdentifier = analyzerService.extractTicketId(question).isPresent()
                    || EmailValidator.extractEmail(question) != null
                    || (email != null && !email.isBlank() && EmailValidator.isValidEmail(email));

            Optional<TicketContextDTO> newlyDetectedTicket =
                    ticketDetectionService.detectAndBindContextSilently(session, question, email);

            // Greeting path: normal warm greeting with no ticket prompts
            if (analyzerService.isGreetingMessage(question) && !containsIdentifier) {
                String greetingResponse = "Hello! How can I help you today?";
                sessionManager.updateConversationHistory(session, question, greetingResponse);

                response.put("message", greetingResponse);
                response.put("type", "greeting");
                response.put("sessionId", session.getId());
                return ResponseEntity.ok(response);
            }

            // Live ticket status refresh request (fetch latest state from DB)
            if (ticketContextService.hasActiveTicket(session) && analyzerService.isLiveStatusRequest(question)) {
                Optional<TicketContextDTO> refreshedTicket = ticketContextService.refreshActiveTicket(session);
                if (refreshedTicket.isPresent()) {
                    String liveStatusResponse = ticketContextService.buildTicketAcknowledgement(refreshedTicket.get());
                    sessionManager.updateConversationHistory(session, question, liveStatusResponse);
                    ticketContextService.recordConversationForActiveTicket(
                            session,
                            Constants.CHANNEL_WEB,
                            question,
                            liveStatusResponse
                    );

                    response.put("message", liveStatusResponse);
                    response.put("type", "ticket_status_update");
                    response.put("ticketId", refreshedTicket.get().getTicketId());
                    response.put("sessionId", session.getId());
                    return ResponseEntity.ok(response);
                }
            }

            String conversationHistory = (String) session.getAttribute(Constants.SESSION_CONVERSATION_HISTORY);
            String ticketAwareConversationHistory =
                    ticketContextService.buildTicketAwarePromptContext(session, conversationHistory);
            String ticketContext = sessionManager.getActiveTicketContext(session);

            String lastResponse = (String) session.getAttribute(Constants.SESSION_LAST_RESPONSE);
            boolean isFollowUp = analyzerService.isFollowUpQuestion(question, lastResponse);
            if (isFollowUp) {
                System.out.println("Detected follow-up question indicating previous answer needs improvement");
            }

            String documents = vectorSearchService.findSimilarData(question);
            String aiResponse;

            if (documents == null || documents.isBlank()) {
                aiResponse = Constants.NO_KNOWLEDGE_MATCH_RESPONSE;
            } else {
                aiResponse = generateRagResponse(
                        question,
                        documents,
                        ticketAwareConversationHistory,
                        ticketContext != null ? ticketContext : "No active ticket context"
                );
            }

            aiResponse = formatterService.formatResponse(aiResponse);

            if (newlyDetectedTicket.isPresent()) {
                String acknowledgement = ticketContextService.buildTicketAcknowledgement(newlyDetectedTicket.get());
                if (analyzerService.isIdentifierOnlyMessage(question)) {
                    aiResponse = acknowledgement + " I'll continue helping while your case is being worked on.";
                } else {
                    aiResponse = acknowledgement + "\n\n" + aiResponse;
                }
            }

            sessionManager.updateConversationHistory(session, question, aiResponse);
            ticketContextService.recordConversationForActiveTicket(
                    session,
                    Constants.CHANNEL_WEB,
                    question,
                    aiResponse
            );

            if (analyzerService.isUnknownResponse(aiResponse)) {
                if (email != null && !email.isBlank() && EmailValidator.isValidEmail(email)) {
                    ticketProcessorService.processSupportTicket(
                            email,
                            question,
                            System.currentTimeMillis(),
                            Constants.CHANNEL_WEB,
                            aiResponse
                    );
                    ticketContextService.resolveFromIdentifiers(session, email, email);

                    response.put("message", aiResponse + "\n\nI've also linked this to your support ticket under " + email
                            + " so our agents can continue from this conversation without you repeating details.");
                    response.put("type", "support_ticket_created");
                } else {
                    sessionManager.storePendingQuestion(session, question);
                    response.put("message", aiResponse + "\n\nPlease share your email address so I can open a support ticket for follow-up.");
                    response.put("type", "email_required");
                    response.put("pendingQuestion", question);
                }
            } else {
                response.put("message", aiResponse);
                response.put("type", newlyDetectedTicket.isPresent() ? "ticket_context_loaded" : "answer");
            }

            response.put("sessionId", session.getId());
            response.put("activeTicketId", sessionManager.getActiveTicketId(session));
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

    private String generateRagResponse(
            String question,
            String documents,
            String conversationHistory,
            String ticketContext
    ) {
        try {
            PromptTemplate template = new PromptTemplate(Constants.PROMPT);
            Map<String, Object> promptParameters = new HashMap<>();
            promptParameters.put("input", question);
            promptParameters.put("documents", documents);
            promptParameters.put("conversationHistory", conversationHistory);
            promptParameters.put("ticketContext", ticketContext);

            return chatModel
                    .call(template.create(promptParameters))
                    .getResult()
                    .getOutput()
                    .getText();
        } catch (Exception e) {
            System.err.println("Chat model call failed. Returning document-grounded fallback response: " + e.getMessage());
            return buildDocumentGroundedFallback(documents);
        }
    }

    private String buildDocumentGroundedFallback(String documents) {
        if (documents == null || documents.isBlank()) {
            return Constants.NO_KNOWLEDGE_MATCH_RESPONSE;
        }
        String compact = documents.replaceAll("\\s+", " ").trim();
        if (compact.length() > 500) {
            compact = compact.substring(0, 500) + "...";
        }
        return "Here is what I found in the support knowledge base: " + compact;
    }
}
