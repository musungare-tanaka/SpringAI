package org.example.testai.domain;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;


public class SupportTicketRequest {
    private String email;
    private String subject;
    private String content;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
