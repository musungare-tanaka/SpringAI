package org.example.testai.service;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.time.LocalDateTime;

@Service
public class WebhookService {

    @Value("${whatsapp.services.backend.url}")
    private String whatsapp_microservice_url;


    // to send whatsapp message to the chatbot micro-service
    public void forwardIncomingMessage(String from, String message) {

        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setMessage(message);
        response.setTimestamp(String.valueOf(LocalDateTime.now()));
        response.setRecipientPhone(from);
        try {
            RestTemplate restTemplate = new RestTemplate();

            String url = whatsapp_microservice_url + "whatsapp/reply";
            restTemplate.postForObject(url, response, String.class);


        } catch (Exception e) {

        }
    }
}
