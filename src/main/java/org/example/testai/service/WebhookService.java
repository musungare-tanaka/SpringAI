package org.example.testai.service;

import lombok.extern.slf4j.Slf4j;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.time.LocalDateTime;

@Slf4j
@Service
public class WebhookService {

    @Value("${whatsapp.services.backend.url:http://localhost:8081/api/whatsapp/}")
    private String whatsapp_microservice_url;

    // to send WhatsApp message to the WhatsApp microservice
    public void sendToWhatsappMicroservice(String from, String message) {

        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setMessage(message);
        response.setResponseText(message);
        response.setTimestamp(String.valueOf(LocalDateTime.now()));
        response.setRecipientPhone(from);
        try {
            RestTemplate restTemplate = new RestTemplate();

            String url = whatsapp_microservice_url.endsWith("/")
                    ? whatsapp_microservice_url + "reply"
                    : whatsapp_microservice_url + "/reply";

            restTemplate.postForObject(url, response, String.class);

        } catch (Exception e) {
            log.warn("Failed to forward reply to WhatsApp microservice", e);


        }
    }
}
