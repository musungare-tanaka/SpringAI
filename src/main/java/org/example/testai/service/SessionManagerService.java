package org.example.testai.service;

import jakarta.servlet.http.HttpSession;
import org.example.testai.constants.Constants;
import org.springframework.stereotype.Service;


@Service
public class SessionManagerService {
    
    public boolean isRateLimited(HttpSession session) {
        Integer messageCount = (Integer) session.getAttribute(Constants.SESSION_MESSAGE_COUNT);
        if (messageCount == null) {
            messageCount = 0;
        }

        if (messageCount >= Constants.MAX_MESSAGES_PER_SESSION) {
            return true;
        }

        session.setAttribute(Constants.SESSION_MESSAGE_COUNT, messageCount + 1);
        return false;
    }
    
    public void storePendingQuestion(HttpSession session, String question) {
        session.setAttribute(Constants.SESSION_PENDING_QUESTION, question);
        session.setAttribute(Constants.SESSION_PENDING_TIMESTAMP, System.currentTimeMillis());
    }
    
    public void clearPendingQuestion(HttpSession session) {
        session.removeAttribute(Constants.SESSION_PENDING_QUESTION);
        session.removeAttribute(Constants.SESSION_PENDING_TIMESTAMP);
    }
    
    public void updateConversationHistory(HttpSession session, String question, String response) {
        String existingHistory = (String) session.getAttribute(Constants.SESSION_CONVERSATION_HISTORY);
        String updatedHistory = updateConversationHistory(existingHistory, question, response);
        session.setAttribute(Constants.SESSION_CONVERSATION_HISTORY, updatedHistory);
        session.setAttribute(Constants.SESSION_LAST_RESPONSE, response);
    }
    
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
        if (result.length() > Constants.MAX_CONVERSATION_HISTORY_LENGTH) {
            // Keep only the most recent part
            return result.substring(result.length() - Constants.MAX_CONVERSATION_HISTORY_LENGTH);
        }

        return result;
    }
}