package org.example.testai.service;

import org.example.testai.constants.Constants;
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
                question = "Hello?";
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

            // Generate AI response
            String aiResponse = generateAIResponse(question, documents, conversationHistory);

            // Format response
            aiResponse = formatterService.formatResponse(aiResponse);

            // Update conversation history
            sessionManager.updateConversationHistory(session, question, aiResponse);

            // Check if AI doesn't know the answer (WhatsApp-specific handling)
            if (analyzerService.isUnknownResponse(aiResponse)) {
                // For WhatsApp, we can't collect email, so provide alternative
                aiResponse = handleUnknownResponseForWhatsApp(aiResponse, whatsappRequest.getPhoneNumber());
            }

            // Create WhatsApp response
            WhatsAppResponseDTO response = new WhatsAppResponseDTO();
            response.setRecipientPhone(whatsappRequest.getPhoneNumber());
            response.setResponseText(aiResponse);
            response.setSuccess(true);
            webhookService.sendToWhatsappMicroservice(whatsappRequest.getPhoneNumber(), aiResponse);

            return response;

        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Error processing WhatsApp request: " + e.getMessage());

            return createErrorResponse(whatsappRequest.getPhoneNumber(), e.getMessage());
        }
    }

    private String generateAIResponse(String question, String documents, String conversationHistory) {
        PromptTemplate template = new PromptTemplate(Constants.PROMPT);
        Map<String, Object> promptParameters = new HashMap<>();
        promptParameters.put("input", question);
        promptParameters.put("documents", documents);
        promptParameters.put("conversationHistory", conversationHistory != null ? conversationHistory : "No previous conversation");

        return chatModel
                .call(template.create(promptParameters))
                .getResult()
                .getOutput()
                .getText();
    }

    private String handleUnknownResponseForWhatsApp(String aiResponse, String phoneNumber) {
        // WhatsApp can't collect email, so provide helpful alternatives
        return aiResponse + "\n\n📞 For immediate assistance, please call our support line " +
                "or visit our website. You're chatting from: " + phoneNumber;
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