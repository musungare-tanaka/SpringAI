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
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
public class WhatsAppMediaService {

    @Autowired
    private WhisperService whisperService;

    @Autowired
    private WhatsAppAdapterService whatsAppAdapterService;

    @Value("${whatsapp.access-token}")
    private String accessToken;

    @Value("${twilio.account-sid:}")
    private String twilioAccountSid;

    @Value("${twilio.auth-token:}")
    private String twilioAuthToken;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public WhatsAppResponseDTO downloadFromMediaUrl(WhatsAppRequestDTO requestDTO, HttpSession session) throws Exception {
        if (requestDTO.getMediaUrl() == null || requestDTO.getMediaUrl().isBlank()) {
            return createErrorResponse(requestDTO.getPhoneNumber(), "Media URL missing for voice note");
        }

        HttpRequest request = buildMediaRequest(requestDTO.getMediaUrl());

        HttpResponse<byte[]> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            return createErrorResponse(
                    requestDTO.getPhoneNumber(),
                    "Failed to download media. HTTP status: " + response.statusCode()
            );
        }

        if (response.body() == null || response.body().length == 0) {
            return createErrorResponse(requestDTO.getPhoneNumber(), "Downloaded media is empty");
        }

        String responseMediaType = response.headers()
                .firstValue("Content-Type")
                .orElse(requestDTO.getMediaType());
        requestDTO.setMediaType(responseMediaType);

        return handleRequest(response.body(), requestDTO, session);
    }


    //method to send the audio bytes to WhisperService for transcription

    public WhatsAppResponseDTO handleRequest(byte[] audioBytes, WhatsAppRequestDTO requestDTO, HttpSession session) throws Exception {

        String transcribed_text = whisperService.transcribe(audioBytes, requestDTO.getMediaType());
        if (transcribed_text == null || transcribed_text.isBlank()) {
            return createErrorResponse(requestDTO.getPhoneNumber(), "Failed to transcribe voice note");
        }

        requestDTO.setMessage(transcribed_text);
        return whatsAppAdapterService.processWhatsAppMessage(requestDTO, session);

    }

    private HttpRequest buildMediaRequest(String mediaUrl) {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(mediaUrl))
                .GET();

        if (isTwilioMediaUrl(mediaUrl)) {
            if (twilioAccountSid == null || twilioAccountSid.isBlank() || twilioAuthToken == null || twilioAuthToken.isBlank()) {
                throw new IllegalStateException("Twilio credentials are missing. Set twilio.account-sid and twilio.auth-token.");
            }
            String credentials = twilioAccountSid + ":" + twilioAuthToken;
            String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
            requestBuilder.header("Authorization", "Basic " + encoded);
        } else {
            requestBuilder.header("Authorization", "Bearer " + accessToken);
        }

        return requestBuilder.build();
    }

    private boolean isTwilioMediaUrl(String mediaUrl) {
        return mediaUrl != null && mediaUrl.toLowerCase().contains("twilio.com");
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
