package org.example.testai.controller;

import jakarta.servlet.http.HttpSession;
import org.example.testai.constants.Constants;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.Map;


@RestController
@RequestMapping("/session")
public class SessionController {
    
    /**
     * Check session status endpoint (for debugging)
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSessionStatus(HttpSession session) {
        Map<String, Object> status = new HashMap<>();
        status.put("sessionId", session.getId());
        status.put("isNew", session.isNew());
        status.put("creationTime", new java.util.Date(session.getCreationTime()));
        status.put("lastAccessedTime", new java.util.Date(session.getLastAccessedTime()));
        status.put("maxInactiveInterval", session.getMaxInactiveInterval());
        status.put("messageCount", session.getAttribute(Constants.SESSION_MESSAGE_COUNT));
        status.put("pendingQuestion", session.getAttribute(Constants.SESSION_PENDING_QUESTION));
        status.put("pendingTimestamp", session.getAttribute(Constants.SESSION_PENDING_TIMESTAMP));
        status.put("activeTicketId", session.getAttribute(Constants.SESSION_ACTIVE_TICKET_ID));
        status.put("activeTicketEmail", session.getAttribute(Constants.SESSION_ACTIVE_TICKET_EMAIL));
        status.put("activeTicketStatus", session.getAttribute(Constants.SESSION_ACTIVE_TICKET_STATUS));
        status.put("expectingTicketIdentifier", session.getAttribute(Constants.SESSION_EXPECTING_TICKET_IDENTIFIER));

        return ResponseEntity.ok(status);
    }

    /**
     * Clear session endpoint (for debugging)
     */
    @PostMapping("/clear")
    public ResponseEntity<Map<String, Object>> clearSession(HttpSession session) {
        session.removeAttribute(Constants.SESSION_PENDING_QUESTION);
        session.removeAttribute(Constants.SESSION_PENDING_TIMESTAMP);
        session.removeAttribute(Constants.SESSION_CONVERSATION_HISTORY);
        session.removeAttribute(Constants.SESSION_LAST_RESPONSE);
        session.removeAttribute(Constants.SESSION_MESSAGE_COUNT);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_ID);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_EMAIL);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_STATUS);
        session.removeAttribute(Constants.SESSION_ACTIVE_TICKET_CONTEXT);
        session.removeAttribute(Constants.SESSION_EXPECTING_TICKET_IDENTIFIER);

        Map<String, Object> result = new HashMap<>();
        result.put("message", "Session cleared");
        result.put("sessionId", session.getId());
        return ResponseEntity.ok(result);
    }
}
