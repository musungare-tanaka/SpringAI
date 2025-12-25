package org.example.testai.speech_to_text;

import org.apache.tomcat.util.http.fileupload.ByteArrayOutputStream;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class WhisperService {

    @Value("${spring.ai.openai.api-key}")    private String apiKey;
    private static final String WHISPER_URL =
            "https://api.openai.com/v1/audio/transcriptions";

    public String transcribe(MultipartFile audioFile) throws Exception {

        HttpClient client = HttpClient.newHttpClient();

        String boundary = "----WhisperBoundary";

        byte[] fileBytes = audioFile.getBytes();

        var body = new ByteArrayOutputStream();

        body.write(("--" + boundary + "\r\n").getBytes());
        body.write(
            ("Content-Disposition: form-data; name=\"model\"\r\n\r\nwhisper-1\r\n")
            .getBytes()
        );

        body.write(("--" + boundary + "\r\n").getBytes());
        body.write(
            ("Content-Disposition: form-data; name=\"file\"; filename=\"" +
             audioFile.getOriginalFilename() + "\"\r\n" +
             "Content-Type: application/octet-stream\r\n\r\n")
            .getBytes()
        );

        body.write(fileBytes);
        body.write(("\r\n--" + boundary + "--").getBytes());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(WHISPER_URL))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();

        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());

        return response.body();
    }
}
