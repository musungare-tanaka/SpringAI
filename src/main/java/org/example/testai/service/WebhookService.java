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

    @Value("${whatsapp.services.backend.url}")
    private String whatsapp_microservice_url;

    // to send WhatsApp message to the WhatsApp microservice
    public void sendToWhatsappMicroservice(String from, String message) {

        System.out.println("Chat bot reply ........");
        System.out.println("Message for whatsapp microservice: " +  message);


        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setMessage(message);
        response.setResponseText(message);  // If your receiver expects this field
        response.setTimestamp(String.valueOf(LocalDateTime.now()));
        response.setRecipientPhone(from);
        try {
            RestTemplate restTemplate = new RestTemplate();

            String url = whatsapp_microservice_url + "reply";
            System.out.println(url);
            restTemplate.postForObject(url, response, String.class);

        } catch (Exception e) {
           // log.error("e: ", e);


        }
    }
}
