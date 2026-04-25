package org.example.testai.service;

import jakarta.servlet.http.HttpSession;
import org.example.testai.dto.TicketContextDTO;
import org.example.testai.dto.TicketConversationMessageDTO;
import org.example.testai.dto.TicketLookupResponse;
import org.example.testai.util.EmailValidator;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class TicketContextService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SupportTicketService supportTicketService;
    private final SessionManagerService sessionManagerService;
    private final QuestionAnalyzerService questionAnalyzerService;

    public TicketContextService(
            SupportTicketService supportTicketService,
            SessionManagerService sessionManagerService,
            QuestionAnalyzerService questionAnalyzerService
    ) {
        this.supportTicketService = supportTicketService;
        this.sessionManagerService = sessionManagerService;
        this.questionAnalyzerService = questionAnalyzerService;
    }

    public Optional<TicketContextDTO> resolveFromIdentifiers(
            HttpSession session,
            String question,
            String requestEmail
    ) {
        String extractedEmail = extractEmail(question, requestEmail);
        Optional<Long> extractedTicketId = questionAnalyzerService.extractTicketId(question);

        if (extractedTicketId.isEmpty() && (extractedEmail == null || extractedEmail.isBlank())) {
            return Optional.empty();
        }

        TicketLookupResponse lookupResponse = supportTicketService.lookupTicketContext(
                extractedEmail,
                extractedTicketId.orElse(null),
                false
        );

        if (lookupResponse == null || !lookupResponse.isFound()
                || lookupResponse.getTickets() == null
                || lookupResponse.getTickets().isEmpty()) {
            return Optional.empty();
        }

        TicketContextDTO resolvedTicket = lookupResponse.getTickets().get(0);
        storeTicketInSession(session, resolvedTicket);
        return Optional.of(resolvedTicket);
    }

    public Optional<TicketContextDTO> refreshActiveTicket(HttpSession session) {
        Long activeTicketId = sessionManagerService.getActiveTicketId(session);
        String activeTicketEmail = sessionManagerService.getActiveTicketEmail(session);

        if (activeTicketId == null && (activeTicketEmail == null || activeTicketEmail.isBlank())) {
            return Optional.empty();
        }

        TicketLookupResponse lookupResponse = supportTicketService.lookupTicketContext(
                activeTicketEmail,
                activeTicketId,
                true
        );

        if (lookupResponse == null || !lookupResponse.isFound()
                || lookupResponse.getTickets() == null
                || lookupResponse.getTickets().isEmpty()) {
            return Optional.empty();
        }

        TicketContextDTO resolvedTicket = lookupResponse.getTickets().get(0);
        storeTicketInSession(session, resolvedTicket);
        return Optional.of(resolvedTicket);
    }

    public String buildTicketAwarePromptContext(HttpSession session, String sessionConversationHistory) {
        String ticketContext = sessionManagerService.getActiveTicketContext(session);
        if (ticketContext == null || ticketContext.isBlank()) {
            return sessionConversationHistory != null ? sessionConversationHistory : "No previous conversation";
        }

        if (sessionConversationHistory == null || sessionConversationHistory.isBlank()) {
            return ticketContext;
        }

        return ticketContext + "\n\n--- Live Session Continuation ---\n" + sessionConversationHistory;
    }

    public String buildTicketAcknowledgement(TicketContextDTO ticket) {
        String base = "I found your ticket #" + ticket.getTicketId() + " (" + safe(ticket.getSubject(), "Support request")
                + "). Current status: " + safe(ticket.getStatus(), "OPEN") + ".";

        String progress = ticket.isOpenTicket()
                ? " Our agents are actively working on it."
                : " It appears this ticket is already resolved or closed.";

        String contextReference = "";
        List<TicketConversationMessageDTO> conversationHistory = ticket.getConversationHistory();
        if (conversationHistory != null && !conversationHistory.isEmpty()) {
            TicketConversationMessageDTO latest = conversationHistory.stream()
                    .filter(entry -> entry.getMessage() != null && !entry.getMessage().isBlank())
                    .max(Comparator.comparing(
                            TicketConversationMessageDTO::getTimestamp,
                            Comparator.nullsLast(Comparator.naturalOrder())
                    ))
                    .orElse(conversationHistory.get(conversationHistory.size() - 1));

            if (latest != null && latest.getMessage() != null && !latest.getMessage().isBlank()) {
                String snippet = latest.getMessage().length() > 120
                        ? latest.getMessage().substring(0, 117) + "..."
                        : latest.getMessage();
                contextReference = " Last update in history: \"" + snippet + "\"";
            }
        }

        return base + progress + contextReference;
    }

    public void recordConversationForActiveTicket(
            HttpSession session,
            String channel,
            String userMessage,
            String botMessage
    ) {
        Long activeTicketId = sessionManagerService.getActiveTicketId(session);
        String activeTicketEmail = sessionManagerService.getActiveTicketEmail(session);

        if (activeTicketId == null && (activeTicketEmail == null || activeTicketEmail.isBlank())) {
            return;
        }

        supportTicketService.appendConversationEvent(
                activeTicketId,
                activeTicketEmail,
                "USER",
                channel,
                userMessage
        );
        supportTicketService.appendConversationEvent(
                activeTicketId,
                activeTicketEmail,
                "BOT",
                channel,
                botMessage
        );
    }

    public boolean hasActiveTicket(HttpSession session) {
        return sessionManagerService.getActiveTicketId(session) != null
                || (sessionManagerService.getActiveTicketEmail(session) != null
                && !sessionManagerService.getActiveTicketEmail(session).isBlank());
    }

    private void storeTicketInSession(HttpSession session, TicketContextDTO ticket) {
        String contextSummary = buildTicketContextSummary(ticket);
        sessionManagerService.setActiveTicketContext(
                session,
                ticket.getTicketId(),
                ticket.getIssuerEmail(),
                ticket.getStatus(),
                contextSummary
        );
    }

    private String buildTicketContextSummary(TicketContextDTO ticket) {
        List<String> lines = new ArrayList<>();
        lines.add("Active Ticket Context:");
        lines.add("Ticket ID: #" + ticket.getTicketId());
        lines.add("Status: " + safe(ticket.getStatus(), "OPEN"));
        lines.add("Subject: " + safe(ticket.getSubject(), "N/A"));
        lines.add("Issue Description: " + safe(ticket.getIssueDescription(), "N/A"));
        lines.add("Assigned Agent: " + safe(ticket.getAssignedAgent(), "Unassigned"));
        lines.add("Issuer Email: " + safe(ticket.getIssuerEmail(), "N/A"));
        lines.add("Origin Channel: " + safe(ticket.getChannelOfOrigin(), "unknown"));
        if (ticket.getUpdatedAt() != null) {
            lines.add("Last Updated: " + ticket.getUpdatedAt().format(DATE_TIME_FORMATTER));
        }

        List<TicketConversationMessageDTO> conversationHistory = ticket.getConversationHistory();
        if (conversationHistory != null && !conversationHistory.isEmpty()) {
            lines.add("Chronological Ticket Conversation History:");
            List<TicketConversationMessageDTO> sorted = new ArrayList<>(conversationHistory);
            sorted.sort(Comparator.comparing(
                    TicketConversationMessageDTO::getTimestamp,
                    Comparator.nullsLast(Comparator.naturalOrder())
            ));
            for (TicketConversationMessageDTO entry : sorted) {
                String ts = entry.getTimestamp() == null ? "unknown-time" : entry.getTimestamp().format(DATE_TIME_FORMATTER);
                lines.add("[" + ts + "] [" + safe(entry.getChannel(), "unknown") + "] "
                        + safe(entry.getActorRole(), "SYSTEM") + ": " + safe(entry.getMessage(), ""));
            }
        } else {
            lines.add("No prior ticket conversation messages were found.");
        }

        return String.join("\n", lines);
    }

    private String extractEmail(String question, String requestEmail) {
        if (requestEmail != null && EmailValidator.isValidEmail(requestEmail)) {
            return requestEmail.trim();
        }

        if (question != null) {
            String extracted = EmailValidator.extractEmail(question);
            if (extracted != null && EmailValidator.isValidEmail(extracted)) {
                return extracted.trim();
            }
        }
        return null;
    }

    private String safe(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
