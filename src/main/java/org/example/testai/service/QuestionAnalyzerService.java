package org.example.testai.service;

import org.springframework.stereotype.Service;

@Service
public class QuestionAnalyzerService {
    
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
}