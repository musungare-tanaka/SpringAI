package org.example.testai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestionRequestTest {

    @Test
    void testGettersAndSetters() {
        // Create a new QuestionRequest
        QuestionRequest request = new QuestionRequest();
        
        // Set values
        request.setQuestion("What is Spring AI?");
        request.setEmail("test@example.com");
        request.setOriginalQuestion("Original question");
        
        // Verify getters return the expected values
        assertEquals("What is Spring AI?", request.getQuestion());
        assertEquals("test@example.com", request.getEmail());
        assertEquals("Original question", request.getOriginalQuestion());
    }
    
    @Test
    void testEqualsAndHashCode() {
        // Create two identical QuestionRequest objects
        QuestionRequest request1 = new QuestionRequest();
        request1.setQuestion("What is Spring AI?");
        request1.setEmail("test@example.com");
        request1.setOriginalQuestion("Original question");
        
        QuestionRequest request2 = new QuestionRequest();
        request2.setQuestion("What is Spring AI?");
        request2.setEmail("test@example.com");
        request2.setOriginalQuestion("Original question");
        
        // Create a different QuestionRequest
        QuestionRequest request3 = new QuestionRequest();
        request3.setQuestion("Different question");
        request3.setEmail("other@example.com");
        request3.setOriginalQuestion("Different original");
        
        // Test equals
        assertEquals(request1, request2);
        assertNotEquals(request1, request3);
        
        // Test hashCode
        assertEquals(request1.hashCode(), request2.hashCode());
        assertNotEquals(request1.hashCode(), request3.hashCode());
    }
    
    @Test
    void testToString() {
        QuestionRequest request = new QuestionRequest();
        request.setQuestion("What is Spring AI?");
        request.setEmail("test@example.com");
        request.setOriginalQuestion("Original question");
        
        String toString = request.toString();
        
        // Verify toString contains all fields
        assertTrue(toString.contains("question=What is Spring AI?"));
        assertTrue(toString.contains("email=test@example.com"));
        assertTrue(toString.contains("originalQuestion=Original question"));
    }
}