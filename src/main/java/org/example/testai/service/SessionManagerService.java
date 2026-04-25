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

    public void setExpectingTicketIdentifier(HttpSession session, boolean expecting) {
        session.setAttribute(Constants.SESSION_EXPECTING_TICKET_IDENTIFIER, expecting);
    }

    public boolean isExpectingTicketIdentifier(HttpSession session) {
        Object value = session.getAttribute(Constants.SESSION_EXPECTING_TICKET_IDENTIFIER);
        return value instanceof Boolean && (Boolean) value;
    }

    public void setActiveTicketContext(
            HttpSession session,
            Long ticketId,
            String email,
            String status,
            String contextSummary
    ) {
        session.setAttribute(Constants.SESSION_ACTIVE_TICKET_ID, ticketId);
        session.setAttribute(Constants.SESSION_ACTIVE_TICKET_EMAIL, email);
        session.setAttribute(Constants.SESSION_ACTIVE_TICKET_STATUS, status);
        session.setAttribute(Constants.SESSION_ACTIVE_TICKET_CONTEXT, contextSummary);
    }

    public void clearActiveTicketContext(HttpSession session) {
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_ID);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_EMAIL);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_STATUS);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_CONTEXT);
        session.removeAttribute(Constants.SESSION_EXPECTING_TICKET_IDENTIFIER);
    }

    public Long getActiveTicketId(HttpSession session) {
        Object value = session.getAttribute(Constants.SESSION_ACTIVE_TICKET_ID);
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof String stringValue) {
            try {
                return Long.parseLong(stringValue);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public String getActiveTicketEmail(HttpSession session) {
        Object value = session.getAttribute(Constants.SESSION_ACTIVE_TICKET_EMAIL);
        return value == null ? null : value.toString();
    }

    public String getActiveTicketContext(HttpSession session) {
        Object value = session.getAttribute(Constants.SESSION_ACTIVE_TICKET_CONTEXT);
        return value == null ? null : value.toString();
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
