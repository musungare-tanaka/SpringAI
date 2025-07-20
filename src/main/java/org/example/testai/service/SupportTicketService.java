package org.example.testai.service;

import org.example.testai.domain.SupportTicketRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class SupportTicketService {

    private final RestTemplate restTemplate;

    @Autowired
    public SupportTicketService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public String sendTicket(String email, String subject, String content) {
        System.out.println("******Data to send to rest endpoint *****");
        System.out.println(email);
        System.out.println(content);
        // Create request object
        SupportTicketRequest request = new SupportTicketRequest();
        request.setEmail(email);
        request.setSubject(subject);
        request.setContent(content);

        // Set headers
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Wrap request with headers
        HttpEntity<SupportTicketRequest> entity = new HttpEntity<>(request, headers);

        // Send POST request
        String url = "https://support.thetalisman.co.zw/ticket/openTicket";
        return restTemplate.postForObject(url, entity, String.class);
    }
}
