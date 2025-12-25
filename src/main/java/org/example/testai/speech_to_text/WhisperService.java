package org.example.testai.speech_to_text;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.tomcat.util.http.fileupload.ByteArrayOutputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class WhisperService {

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    private static final String WHISPER_URL =
            "https://api.openai.com/v1/audio/transcriptions";

    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sends audio bytes (OGG / Opus) to OpenAI Whisper
     * and returns clean transcribed text.
     */
    public String transcribe(byte[] audioBytes) throws Exception {

        String boundary = "----WhisperBoundary";

        ByteArrayOutputStream body = new ByteArrayOutputStream();

        // --- model field ---
        body.write(("--" + boundary + "\r\n").getBytes());
        body.write(
                ("Content-Disposition: form-data; name=\"model\"\r\n\r\n" +
                        "whisper-1\r\n").getBytes()
        );

        // --- audio file field ---
        body.write(("--" + boundary + "\r\n").getBytes());
        body.write(
                ("Content-Disposition: form-data; name=\"file\"; filename=\"audio.ogg\"\r\n" +
                        "Content-Type: audio/ogg\r\n\r\n").getBytes()
        );

        body.write(audioBytes);

        body.write(("\r\n--" + boundary + "--").getBytes());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(WHISPER_URL))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();

        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());

        // --- Parse JSON and extract transcription ---
        JsonNode json = objectMapper.readTree(response.body());

        return json.get("text").asText();
    }
}
