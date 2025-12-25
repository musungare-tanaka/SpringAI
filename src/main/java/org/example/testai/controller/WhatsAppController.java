package org.example.testai.controller;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.service.WhatsAppAdapterService;
import org.example.testai.speech_to_text.WhatsAppMediaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import java.util.Objects;

@RestController
@RequestMapping("/api/whatsapp")
public class WhatsAppController {

    @Autowired
    private WhatsAppAdapterService whatsAppAdapterService;

    @Autowired
    private WhatsAppMediaService whatsAppMediaService;

    @PostMapping("/message")
    public ResponseEntity<WhatsAppResponseDTO> processMessage(
            @Valid @RequestBody WhatsAppRequestDTO request,
            HttpServletRequest httpRequest) throws Exception {
        // Get or create session
        HttpSession session = httpRequest.getSession(true);
        System.out.println("Test from another microservice" +  request.getPhoneNumber());
        // Store phone number in session for context
        session.setAttribute("whatsappPhoneNumber", request.getPhoneNumber());
        // Process message

        if (Objects.equals(request.getMessage(), "[VOICE_NOTE]"))
        {
            whatsAppMediaService.downloadFromMediaUrl(request);
            System.out.println("***An audio is received ****");
            System.out.println(request.getMediaUrl());
            System.out.println(request.getMediaType());


        }
        WhatsAppResponseDTO response = whatsAppAdapterService.processWhatsAppMessage(request, session);
        return ResponseEntity.ok(response);
    }
}