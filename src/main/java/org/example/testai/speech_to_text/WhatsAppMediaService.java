package org.example.testai.speech_to_text;

import org.example.testai.dto.WhatsAppRequestDTO;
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

    public byte[] downloadFromMediaUrl(WhatsAppRequestDTO requestDTO) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(requestDTO.getMediaUrl()))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<byte[]> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

        HandleRequest(response.body(), requestDTO);

        return response.body();
    }


    //method to send the audio bytes to WhisperService for transcription

    public void HandleRequest(byte[] audioBytes, WhatsAppRequestDTO requestDTO) throws Exception {

        String transcribed_text = whisperService.transcribe(audioBytes);

        System.out.println("Transcribed text: " + transcribed_text);

        requestDTO.setMessage(transcribed_text);
        whatsAppAdapterService.processWhatsAppMessage(requestDTO, null);

    }
}
