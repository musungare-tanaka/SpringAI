package org.example.testai.controller;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.service.WhatsAppAdapterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/whatsapp")
public class WhatsAppController {

    @Autowired
    private WhatsAppAdapterService whatsAppAdapterService;

    /**
     * Endpoint that receives WhatsApp messages from your integration service
     */
    @PostMapping("/process-message")
    public ResponseEntity<WhatsAppResponseDTO> processMessage(
            @Valid @RequestBody WhatsAppRequestDTO request) {

        System.out.println("📱 Received WhatsApp message from: " + request.getPhoneNumber());
        System.out.println("💬 Message: " + request.getMessage());

        // Process through adapter
        WhatsAppResponseDTO response = whatsAppAdapterService.processWhatsAppMessage(request);

        System.out.println("✅ Response ready for: " + request.getPhoneNumber());
        System.out.println("📤 Success: " + response.isSuccess());

        return ResponseEntity.ok(response);
    }

    /**
     * Simple health check
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "chatbot-whatsapp");
        health.put("timestamp", java.time.LocalDateTime.now().toString());
        return ResponseEntity.ok(health);
    }
}