package org.example.testai.speech_to_text;

import org.example.testai.dto.WhatsAppRequestDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class WhatsAppMediaService {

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

        return response.body();
    }
}
