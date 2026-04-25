package org.example.testai.speech_to_text;

import jakarta.servlet.http.HttpSession;
import org.example.testai.dto.WhatsAppRequestDTO;
import org.example.testai.dto.WhatsAppResponseDTO;
import org.example.testai.service.WhatsAppAdapterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class WhatsAppMediaService {

    @Autowired
    private WhisperService whisperService;

    @Autowired
    private WhatsAppAdapterService whatsAppAdapterService;

    @Value("${whatsapp.access-token}")
    private String accessToken;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public WhatsAppResponseDTO downloadFromMediaUrl(WhatsAppRequestDTO requestDTO, HttpSession session) throws Exception {
        if (requestDTO.getMediaUrl() == null || requestDTO.getMediaUrl().isBlank()) {
            return createErrorResponse(requestDTO.getPhoneNumber(), "Media URL missing for voice note");
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(requestDTO.getMediaUrl()))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<byte[]> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

        return handleRequest(response.body(), requestDTO, session);
    }


    //method to send the audio bytes to WhisperService for transcription

    public WhatsAppResponseDTO handleRequest(byte[] audioBytes, WhatsAppRequestDTO requestDTO, HttpSession session) throws Exception {

        String transcribed_text = whisperService.transcribe(audioBytes);
        if (transcribed_text == null || transcribed_text.isBlank()) {
            return createErrorResponse(requestDTO.getPhoneNumber(), "Failed to transcribe voice note");
        }

        requestDTO.setMessage(transcribed_text);
        return whatsAppAdapterService.processWhatsAppMessage(requestDTO, session);

    }

    private WhatsAppResponseDTO createErrorResponse(String phoneNumber, String errorMessage) {
        WhatsAppResponseDTO response = new WhatsAppResponseDTO();
        response.setRecipientPhone(phoneNumber);
        response.setResponseText("Sorry, I couldn't process that voice note. Please try again.");
        response.setSuccess(false);
        response.setMessage(errorMessage);
        return response;
    }
}
