package org.example.testai.controller;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.service.WhatsAppAdapterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/whatsapp")
public class WhatsAppController {

    @Autowired
    private WhatsAppAdapterService whatsAppAdapterService;

    @PostMapping("/message")
    public ResponseEntity<WhatsAppResponseDTO> processMessage(
            @Valid @RequestBody WhatsAppRequestDTO request,
            HttpServletRequest httpRequest) {

        // Get or create session
        HttpSession session = httpRequest.getSession(true);
        System.out.println("Test from another microservice" +  request.getPhoneNumber());

        // Store phone number in session for context
        session.setAttribute("whatsappPhoneNumber", request.getPhoneNumber());

        // Process message
        WhatsAppResponseDTO response = whatsAppAdapterService.processWhatsAppMessage(request, session);

        return ResponseEntity.ok(response);
    }
}