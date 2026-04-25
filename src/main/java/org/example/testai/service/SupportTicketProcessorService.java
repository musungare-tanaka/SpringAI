package org.example.testai.service;

import org.example.testai.constants.Constants;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class SupportTicketProcessorService {
    
    @Autowired
    private ChatModel chatModel;
    
    @Autowired
    private SupportTicketService supportTicketService;
    
    public void processSupportTicket(String email, String question, Long timestamp) {
        processSupportTicket(email, question, timestamp, "web", null);
    }

    public void processSupportTicket(
            String email,
            String question,
            Long timestamp,
            String channel,
            String botResponseContext
    ) {
        try {
            String aiGeneratedSubject = generateSubjectLine(question);
            supportTicketService.sendTicket(email, aiGeneratedSubject, question, channel);
            supportTicketService.appendConversationEvent(
                    null,
                    email,
                    "USER",
                    channel,
                    question
            );
            if (botResponseContext != null && !botResponseContext.isBlank()) {
                supportTicketService.appendConversationEvent(
                        null,
                        email,
                        "BOT",
                        channel,
                        botResponseContext
                );
            }
        } catch (Exception e) {
            System.err.println("Error processing support ticket: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private String generateSubjectLine(String question) {
        try {
            PromptTemplate subjectTemplate = new PromptTemplate(
                Constants.SUBJECT_GENERATION_PROMPT
            );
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
}
