package org.example.testai.service;

import org.example.testai.constants.Constants;
import org.springframework.stereotype.Service;

@Service
public class ResponseFormatterService {
    
    private static final String[] TOPIC_STARTERS = {
            "the platform", "users can", "joinai", "it offers", "features include",
            "the service", "available on", "currently", "plans to", "emphasizes"
    };
    
    public String formatResponse(String response) {
        if (response == null || response.isBlank()) {
            return response;
        }

        // Clean up the response
        String cleaned = response.trim()
                .replaceAll("\\s+", " ")
                .replaceAll("\\s*\\.\\s*", ". ");

        // Split into sentences and structure into paragraphs
        String[] sentences = cleaned.split("(?<=\\.)\\s+");
        StringBuilder formatted = new StringBuilder();

        int sentenceCount = 0;
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (sentence.isEmpty()) continue;

            formatted.append(sentence);
            sentenceCount++;

            // Add paragraph breaks at logical points
            if (i < sentences.length - 1) {
                String nextSentence = sentences[i + 1].toLowerCase().trim();

                // Check for topic transitions that warrant paragraph breaks
                if (shouldAddParagraphBreak(nextSentence, sentenceCount)) {
                    formatted.append("\n\n");
                    sentenceCount = 0; // Reset counter for new paragraph
                } else {
                    formatted.append(" ");
                }
            }
        }

        return formatted.toString().replaceAll("\\n{3,}", "\n\n");
    }
    
    private boolean shouldAddParagraphBreak(String nextSentence, int sentenceCount) {
        // Topic transition indicators
        for (String starter : TOPIC_STARTERS) {
            if (nextSentence.startsWith(starter)) {
                return true;
            }
        }

        // Add paragraph break after every 2-3 sentences
        return sentenceCount >= 2;
    }
    
    public String sanitizeInput(String input) {
        if (input == null) return null;
        return input.trim()
                .replaceAll("[\\r\\n\\t]+", " ")
                .replaceAll("\\s+", " ")
                .substring(0, Math.min(input.length(), Constants.MAX_QUESTION_LENGTH));
    }
}