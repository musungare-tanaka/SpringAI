package org.example.testai.domain;

import lombok.Data;

@Data
public class SupportTicketRequest {
    private String email;
    private String subject;
    private String content;
}
