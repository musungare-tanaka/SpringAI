package org.example.testai.service;

import org.example.testai.domain.SupportTicketRequest;
import org.example.testai.dto.TicketConversationEventRequest;
import org.example.testai.dto.TicketLookupRequest;
import org.example.testai.dto.TicketLookupResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Collections;

@Service
public class SupportTicketService {

    private final RestTemplate restTemplate;
    private final String supportTicketBaseUrl;

    @Autowired
    public SupportTicketService(
            RestTemplate restTemplate,
            @Value("${support.ticket.service.base-url:http://localhost:8083}") String supportTicketBaseUrl
    ) {
        this.restTemplate = restTemplate;
        this.supportTicketBaseUrl = supportTicketBaseUrl;
    }

    public String sendTicket(String email, String subject, String content) {
        return sendTicket(email, subject, content, "web");
    }

    public String sendTicket(String email, String subject, String content, String sourceChannel) {

        // Create request object
        SupportTicketRequest request = new SupportTicketRequest();
        request.setEmail(email);
        request.setSubject(subject);
        request.setContent(content);
        request.setSource(sourceChannel);

        // Set headers
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Wrap request with headers
        HttpEntity<SupportTicketRequest> entity = new HttpEntity<>(request, headers);

        // Send POST request
        String url = supportTicketBaseUrl.endsWith("/")
                ? supportTicketBaseUrl + "ticket/openTicket"
                : supportTicketBaseUrl + "/ticket/openTicket";

        return restTemplate.postForObject(url, entity, String.class);
    }

    public TicketLookupResponse lookupTicketContext(String email, Long ticketId, boolean includeClosed) {
        TicketLookupRequest request = new TicketLookupRequest();
        request.setEmail(email);
        request.setTicketId(ticketId);
        request.setIncludeClosed(includeClosed);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<TicketLookupRequest> entity = new HttpEntity<>(request, headers);

        String url = supportTicketBaseUrl.endsWith("/")
                ? supportTicketBaseUrl + "ticket/lookup"
                : supportTicketBaseUrl + "/ticket/lookup";

        try {
            TicketLookupResponse response = restTemplate.postForObject(url, entity, TicketLookupResponse.class);
            if (response != null) {
                return response;
            }
        } catch (Exception ex) {
            System.err.println("Failed to lookup ticket context: " + ex.getMessage());
        }

        TicketLookupResponse fallback = new TicketLookupResponse();
        fallback.setFound(false);
        fallback.setMessage("Could not fetch ticket context right now.");
        fallback.setTickets(Collections.emptyList());
        return fallback;
    }

    public void appendConversationEvent(
            Long ticketId,
            String email,
            String actorRole,
            String channel,
            String message
    ) {
        if (message == null || message.isBlank()) {
            return;
        }

        TicketConversationEventRequest request = new TicketConversationEventRequest();
        request.setTicketId(ticketId);
        request.setEmail(email);
        request.setActorRole(actorRole);
        request.setChannel(channel);
        request.setMessage(message);
        request.setTimestamp(LocalDateTime.now());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<TicketConversationEventRequest> entity = new HttpEntity<>(request, headers);

        String url = supportTicketBaseUrl.endsWith("/")
                ? supportTicketBaseUrl + "ticket/conversation-event"
                : supportTicketBaseUrl + "/ticket/conversation-event";

        try {
            restTemplate.postForObject(url, entity, String.class);
        } catch (Exception ex) {
            System.err.println("Failed to append conversation event: " + ex.getMessage());
        }
    }
}
