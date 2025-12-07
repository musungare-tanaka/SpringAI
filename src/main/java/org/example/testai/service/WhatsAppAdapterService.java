package org.example.testai.service;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.dto.QuestionRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.HashMap;

@Service
public class WhatsAppAdapterService {
    
    @Autowired
    private SessionManagerService sessionManager;
    
    @Autowired
    private ResponseFormatterService formatterService;
    
    /**
     * Convert WhatsApp request to a format your existing system understands
     */
    public WhatsAppResponseDTO processWhatsAppMessage(WhatsAppRequestDTO whatsappRequest) {
        WhatsAppResponseDTO response = new WhatsAppResponseDTO();

        return response;
    }

}