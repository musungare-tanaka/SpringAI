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
import java.util.Map;

@Service
public class WhisperService {

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    private static final String WHISPER_URL =
            "https://api.openai.com/v1/audio/transcriptions";
    private static final Map<String, String> MEDIA_EXTENSIONS = Map.ofEntries(
            Map.entry("audio/ogg", "ogg"),
            Map.entry("audio/opus", "opus"),
            Map.entry("audio/mpeg", "mp3"),
            Map.entry("audio/mp3", "mp3"),
            Map.entry("audio/mp4", "m4a"),
            Map.entry("audio/x-m4a", "m4a"),
            Map.entry("audio/wav", "wav"),
            Map.entry("audio/x-wav", "wav"),
            Map.entry("audio/webm", "webm"),
            Map.entry("audio/aac", "aac")
    );

    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sends audio bytes (OGG / Opus) to OpenAI Whisper
     * and returns clean transcribed text.
     */
    public String transcribe(byte[] audioBytes) throws Exception {
        return transcribe(audioBytes, null);
    }

    public String transcribe(byte[] audioBytes, String mediaType) throws Exception {

        String boundary = "----WhisperBoundary";
        String safeMediaType = normalizeMediaType(mediaType);
        String fileName = "audio." + fileExtensionFor(safeMediaType);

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
                ("Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n" +
                        "Content-Type: " + safeMediaType + "\r\n\r\n").getBytes()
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

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Whisper transcription failed. HTTP status: " + response.statusCode());
        }

        // --- Parse JSON and extract transcription ---
        JsonNode json = objectMapper.readTree(response.body());
        JsonNode textNode = json.get("text");
        if (textNode == null || textNode.asText().isBlank()) {
            throw new IllegalStateException("Whisper response did not include a transcription text field.");
        }

        return textNode.asText();
    }

    private String normalizeMediaType(String mediaType) {
        if (mediaType == null || mediaType.isBlank()) {
            return "audio/ogg";
        }
        String normalized = mediaType.trim().toLowerCase();
        if (!normalized.startsWith("audio/")) {
            return "audio/ogg";
        }
        int separator = normalized.indexOf(';');
        return separator >= 0 ? normalized.substring(0, separator).trim() : normalized;
    }

    private String fileExtensionFor(String mediaType) {
        return MEDIA_EXTENSIONS.getOrDefault(mediaType, "ogg");
    }
}
