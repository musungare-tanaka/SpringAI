package org.example.testai.service;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class QuestionAnalyzerService {

    private static final Pattern TICKET_ID_PATTERN = Pattern.compile(
            "(?i)(?:ticket(?:\\s*(?:number|no\\.?|id))?\\s*(?:is|:|#|-)?\\s*#?\\s*(\\d{1,12}))"
                    + "|(?:#(\\d{1,12}))"
                    + "|(?:\\b(?:reference|ref)\\s*(?:is|:)?\\s*#?\\s*(\\d{1,12})\\b)"
                    + "|(?:\\btkt\\s*[-:]?\\s*(\\d{1,12})\\b)"
    );
    
    public boolean isUnknownResponse(String response) {
        if (response == null) return true;
        
        String lowerResponse = response.toLowerCase();
        return lowerResponse.contains("don't know") ||
                lowerResponse.contains("don't have") ||
                lowerResponse.contains("contact support") ||
                lowerResponse.contains("unsure") ||
                lowerResponse.contains("not sure") ||
                lowerResponse.contains("unable to find") ||
                lowerResponse.contains("no information");
    }
    
    public boolean isFollowUpQuestion(String question, String lastResponse) {
        if (question == null || question.isBlank() || lastResponse == null || lastResponse.isBlank()) {
            return false;
        }

        String lowerQuestion = question.toLowerCase();
        String[] indicators = {
                "wrong", "incorrect", "not right", "that's not", "that is not", "that isn't",
                "that's incorrect", "not true", "false", "try again", "not what i",
                "not what i'm asking", "not what i am asking", "not what i asked",
                "not what i meant", "not what i was asking", "can you clarify",
                "that doesn't help", "still confused", "not clear"
        };

        for (String indicator : indicators) {
            if (lowerQuestion.contains(indicator)) {
                return true;
            }
        }

        return false;
    }

    public boolean isGreetingMessage(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }

        String normalized = normalize(question);
        String[] greetings = {
                "hi", "hello", "hey", "good morning", "good afternoon", "good evening",
                "morning", "afternoon", "evening", "hola", "howdy"
        };

        for (String greeting : greetings) {
            if (normalized.equals(greeting) || normalized.startsWith(greeting + " ")) {
                return true;
            }
        }

        return false;
    }

    public Optional<Long> extractTicketId(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }

        Matcher matcher = TICKET_ID_PATTERN.matcher(text);
        if (!matcher.find()) {
            return Optional.empty();
        }

        String first = matcher.group(1);
        String second = matcher.group(2);
        String third = matcher.group(3);
        String fourth = matcher.group(4);
        String value = first != null
                ? first
                : (second != null ? second : (third != null ? third : fourth));

        if (value == null || value.isBlank()) {
            return Optional.empty();
        }

        try {
            return Optional.of(Long.parseLong(value));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    public boolean isTicketLookupIntent(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }

        String normalized = normalize(question);
        return normalized.contains("ticket")
                || normalized.contains("status")
                || normalized.contains("update")
                || normalized.contains("progress")
                || normalized.contains("working on")
                || normalized.contains("follow up")
                || normalized.contains("follow-up");
    }

    public boolean isLiveStatusRequest(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }

        String normalized = normalize(question);
        return normalized.contains("status")
                || normalized.contains("update")
                || normalized.contains("latest")
                || normalized.contains("progress")
                || normalized.contains("still open")
                || normalized.contains("still being worked")
                || normalized.contains("any update");
    }

    public boolean isIdentifierOnlyMessage(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String normalized = normalize(question);
        return normalized.matches("#?\\d{1,12}")
                || normalized.matches("tkt[-:]?\\d{1,12}")
                || normalized.matches("tkt\\s+\\d{1,12}")
                || normalized.matches("[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}");
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
