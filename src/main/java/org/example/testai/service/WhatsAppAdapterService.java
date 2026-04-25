package org.example.testai.service;

import org.example.testai.constants.Constants;
import org.example.testai.dto.TicketContextDTO;
import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.util.EmailValidator;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

@Service
public class WhatsAppAdapterService {

    @Autowired
    private SessionManagerService sessionManager;

    @Autowired
    private ResponseFormatterService formatterService;

    @Autowired
    private ChatModel chatModel;

    @Autowired
    private QuestionAnalyzerService analyzerService;

    @Autowired
    private VectorSearchService vectorSearchService;

    @Autowired
    private WebhookService webhookService;

    @Autowired
    private TicketContextService ticketContextService;

    @Autowired
    private SupportTicketProcessorService supportTicketProcessorService;

    @Autowired
    private TicketDetectionService ticketDetectionService;

    public WhatsAppResponseDTO processWhatsAppMessage(WhatsAppRequestDTO whatsappRequest, HttpSession session) {
        try {
            System.out.println("Processing WhatsApp message from: " + whatsappRequest.getPhoneNumber());

            // Rate limiting check
            if (sessionManager.isRateLimited(session)) {
                return createRateLimitResponse(whatsappRequest.getPhoneNumber());
            }

            // Sanitize input
            String question = formatterService.sanitizeInput(whatsappRequest.getMessage());

            // Handle empty question
            if (question == null || question.isBlank()) {
                question = "Hello";
            }

            // If we already asked for an email to open a ticket, process it first.
            String pendingQuestion = (String) session.getAttribute(Constants.SESSION_PENDING_QUESTION);
            if (pendingQuestion != null && !pendingQuestion.isBlank()) {
                String extractedEmail = EmailValidator.extractEmail(question);
                if (extractedEmail != null && EmailValidator.isValidEmail(extractedEmail)) {
                    Long pendingTimestamp = (Long) session.getAttribute(Constants.SESSION_PENDING_TIMESTAMP);
                    supportTicketProcessorService.processSupportTicket(
                            extractedEmail,
                            pendingQuestion,
                            pendingTimestamp != null ? pendingTimestamp : System.currentTimeMillis(),
                            Constants.CHANNEL_WHATSAPP,
                            "Ticket opened after unknown-answer email follow-up in WhatsApp chat."
                    );
                    sessionManager.clearPendingQuestion(session);
                    ticketContextService.resolveFromIdentifiers(session, extractedEmail, extractedEmail);

                    String responseText = "Thank you. I’ve opened a support ticket for " + extractedEmail
                            + " and our agents will follow up.";
                    sessionManager.updateConversationHistory(session, question, responseText);
                    webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), responseText);
                    return createSuccessResponse(whatsappRequest.getPhoneNumber(), responseText);
                }

                String invalidEmailPrompt = "Please provide a valid email address so I can open your support ticket.";
                webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), invalidEmailPrompt);
                return createSuccessResponse(whatsappRequest.getPhoneNumber(), invalidEmailPrompt);
            }

            boolean containsIdentifier = analyzerService.extractTicketId(question).isPresent()
                    || EmailValidator.extractEmail(question) != null;

            Optional<TicketContextDTO> newlyDetectedTicket =
                    ticketDetectionService.detectAndBindContextSilently(session, question, null);

            if (analyzerService.isGreetingMessage(question) && !containsIdentifier) {
                String greetingResponse = "Hi there! How can I help you today?";
                sessionManager.updateConversationHistory(session, question, greetingResponse);
                ticketContextService.recordConversationForActiveTicket(
                        session,
                        Constants.CHANNEL_WHATSAPP,
                        question,
                        greetingResponse
                );
                webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), greetingResponse);
                return createSuccessResponse(whatsappRequest.getPhoneNumber(), greetingResponse);
            }

            if (ticketContextService.hasActiveTicket(session) && analyzerService.isLiveStatusRequest(question)) {
                Optional<TicketContextDTO> refreshed = ticketContextService.refreshActiveTicket(session);
                if (refreshed.isPresent()) {
                    String liveStatusResponse = ticketContextService.buildTicketAcknowledgement(refreshed.get());
                    sessionManager.updateConversationHistory(session, question, liveStatusResponse);
                    ticketContextService.recordConversationForActiveTicket(
                            session,
                            Constants.CHANNEL_WHATSAPP,
                            question,
                            liveStatusResponse
                    );
                    webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), liveStatusResponse);
                    return createSuccessResponse(whatsappRequest.getPhoneNumber(), liveStatusResponse);
                }
            }

            // Get conversation history
            String conversationHistory = (String) session.getAttribute(
                    Constants.SESSION_CONVERSATION_HISTORY
            );
            String lastResponse = (String) session.getAttribute(
                    Constants.SESSION_LAST_RESPONSE
            );

            // Check for follow-up questions
            boolean isFollowUp = analyzerService.isFollowUpQuestion(question, lastResponse);
            if (isFollowUp) {
                System.out.println("Detected follow-up question from WhatsApp user");
            }

            // Get similar documents
            String documents = vectorSearchService.findSimilarData(question);
            String ticketAwareConversationHistory =
                    ticketContextService.buildTicketAwarePromptContext(session, conversationHistory);
            String ticketContext = sessionManager.getActiveTicketContext(session);

            // Generate AI response
            String aiResponse = generateAIResponse(question, documents, ticketAwareConversationHistory, ticketContext);

            // Format response
            aiResponse = formatterService.formatResponse(aiResponse);

            if (newlyDetectedTicket.isPresent()) {
                String acknowledgement = ticketContextService.buildTicketAcknowledgement(newlyDetectedTicket.get());
                if (analyzerService.isIdentifierOnlyMessage(question)) {
                    aiResponse = acknowledgement + " I'll continue helping while your case is being worked on.";
                } else {
                    aiResponse = acknowledgement + "\n\n" + aiResponse;
                }
            }

            // Update conversation history
            sessionManager.updateConversationHistory(session, question, aiResponse);
            ticketContextService.recordConversationForActiveTicket(
                    session,
                    Constants.CHANNEL_WHATSAPP,
                    question,
                    aiResponse
            );

            // Check if AI doesn't know the answer (WhatsApp-specific handling)
            if (analyzerService.isUnknownResponse(aiResponse)) {
                String extractedEmail = EmailValidator.extractEmail(question);
                if (extractedEmail != null && EmailValidator.isValidEmail(extractedEmail)) {
                    supportTicketProcessorService.processSupportTicket(
                            extractedEmail,
                            question,
                            System.currentTimeMillis(),
                            Constants.CHANNEL_WHATSAPP,
                            aiResponse
                    );
                    ticketContextService.resolveFromIdentifiers(session, extractedEmail, extractedEmail);
                    aiResponse = aiResponse + "\n\nI've linked this to your existing support profile under " + extractedEmail + ".";
                } else {
                    sessionManager.storePendingQuestion(session, question);
                    aiResponse = aiResponse + "\n\nPlease share your email address so I can open a support ticket for follow-up.";
                }
            }

            // Create WhatsApp response
            WhatsAppResponseDTO response = createSuccessResponse(whatsappRequest.getPhoneNumber(), aiResponse);
            webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), aiResponse);

            return response;

        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error processing WhatsApp request: " + e.getMessage());

            return createErrorResponse(whatsappRequest.getPhoneNumber(), e.getMessage());
        }
    }

    private String generateAIResponse(
            String question,
            String documents,
            String conversationHistory,
            String ticketContext
    ) {
        if (documents == null || documents.isBlank()) {
            return Constants.NO_KNOWLEDGE_MATCH_RESPONSE;
        }

        try {
            PromptTemplate template = new PromptTemplate(Constants.PROMPT);
            Map<String, Object> promptParameters = new HashMap<>();
            promptParameters.put("input", question);
            promptParameters.put("documents", documents);
            promptParameters.put("conversationHistory", conversationHistory != null ? conversationHistory : "No previous conversation");
            promptParameters.put("ticketContext", ticketContext != null ? ticketContext : "No active ticket context");

            return chatModel
                    .call(template.create(promptParameters))
                    .getResult()
                    .getOutput()
                    .getText();
        } catch (Exception e) {
            System.err.println("WhatsApp chat model call failed. Returning document-grounded fallback response: " + e.getMessage());
            return buildDocumentGroundedFallback(documents);
        }
    }

    private String buildDocumentGroundedFallback(String documents) {
        if (documents == null || documents.isBlank()) {
            return Constants.NO_KNOWLEDGE_MATCH_RESPONSE;
        }
        String compact = documents.replaceAll("\\s+", " ").trim();
        if (compact.length() > 350) {
            compact = compact.substring(0, 350) + "...";
        }
        return "From our support knowledge base: " + compact;
    }

    private String handleUnknownResponseForWhatsApp(String aiResponse, String phoneNumber) {
        // WhatsApp can't collect email, so provide helpful alternatives
        return aiResponse + "\n\n📞 For immediate assistance, please call our support line " +
                "or visit our website. You're chatting from: " + phoneNumber;
    }

    private WhatsAppResponseDTO createSuccessResponse(String phoneNumber, String message) {
        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setRecipientPhone(phoneNumber);
        response.setResponseText(message);
        response.setSuccess(true);
        return response;
    }

    private WhatsAppResponseDTO createRateLimitResponse(String phoneNumber) {
        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setRecipientPhone(phoneNumber);
        response.setResponseText("You've reached the maximum number of messages for this session. Please try again later.");
        response.setSuccess(false);
        response.setMessage("Rate limit exceeded");
        return response;
    }

    private WhatsAppResponseDTO createErrorResponse(String phoneNumber, String errorMessage) {
        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setRecipientPhone(phoneNumber);
        response.setResponseText("Sorry, I encountered an error processing your message. Please try again.");
        response.setSuccess(false);
        response.setMessage("Processing error: " + errorMessage);
        return response;
    }
}
