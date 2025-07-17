package org.example.testai;

import lombok.Data;

@Data
public class QuestionRequest {
    private String question;
    private String email;
    private String originalQuestion;
}
