package org.example.testai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockHttpSession;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;

@ExtendWith(MockitoExtension.class)
class JoinaiControllerTest {

    @Mock
    private ChatModel chatModel;

    @Mock
    private VectorStore vectorStore;

    @InjectMocks
    private JoinaiController controller;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        session = new MockHttpSession();

        // Setup mock response from ChatModel using Answer to bypass the complex chain
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            // Create a mock that will return "This is a test response" at the end of the chain
            ChatResponse mockResponse = mock(ChatResponse.class, RETURNS_DEEP_STUBS);
            when(mockResponse.getResult().getOutput().getText()).thenReturn("This is a test response");
            return mockResponse;
        });

        // Setup mock response from VectorStore
        Document mockDocument = new Document("Test document content");
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(Collections.singletonList(mockDocument));
    }

    @Test
    void testSimplifyWithBasicQuestion() {
        // Create a basic question request
        QuestionRequest request = new QuestionRequest();
        request.setQuestion("What is Spring AI?");

        // Call the controller method
        String response = controller.simplify(request, session);

        // Verify the response
        assertEquals("This is a test response", response);

        // Verify that conversation history was stored in session
        assertNotNull(session.getAttribute("conversationHistory"));
        assertNotNull(session.getAttribute("lastResponse"));

        // Verify interactions with mocks
        verify(chatModel).call(any(Prompt.class));
        verify(vectorStore).similaritySearch(any(SearchRequest.class));
    }

    @Test
    void testEmailDetection() {
        // Test the private isLikelyEmail method using reflection
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("isLikelyEmail", String.class);
            method.setAccessible(true);

            assertTrue((Boolean) method.invoke(controller, "test@example.com"));
            assertTrue((Boolean) method.invoke(controller, "My email is test@example.com"));
            assertFalse((Boolean) method.invoke(controller, "This is not an email"));

        } catch (Exception e) {
            fail("Failed to test isLikelyEmail method: " + e.getMessage());
        }
    }

    @Test
    void testFollowUpQuestionDetection() {
        // Test the private isFollowUpQuestion method using reflection
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("isFollowUpQuestion", String.class, String.class);
            method.setAccessible(true);

            assertTrue((Boolean) method.invoke(controller, "That's not correct", "Previous response"));
            assertTrue((Boolean) method.invoke(controller, "Your answer is wrong", "Previous response"));
            assertFalse((Boolean) method.invoke(controller, "Tell me more", "Previous response"));

        } catch (Exception e) {
            fail("Failed to test isFollowUpQuestion method: " + e.getMessage());
        }
    }

    @Test
    void testConversationHistoryManagement() {
        // Test the private updateConversationHistory method using reflection
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("updateConversationHistory", 
                    String.class, String.class, String.class);
            method.setAccessible(true);

            String existingHistory = "User: Previous question\nAI: Previous answer";
            String newQuestion = "New question";
            String newResponse = "New answer";

            String updatedHistory = (String) method.invoke(controller, existingHistory, newQuestion, newResponse);

            assertTrue(updatedHistory.contains(existingHistory));
            assertTrue(updatedHistory.contains("User: New question"));
            assertTrue(updatedHistory.contains("AI: New answer"));

        } catch (Exception e) {
            fail("Failed to test updateConversationHistory method: " + e.getMessage());
        }
    }

    @Test
    void testUnknownResponseDetection() {
        // Test the private isUnknownResponse method using reflection
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("isUnknownResponse", String.class);
            method.setAccessible(true);

            assertTrue((Boolean) method.invoke(controller, "I don't know the answer"));
            assertTrue((Boolean) method.invoke(controller, "I'm unsure about that"));
            assertTrue((Boolean) method.invoke(controller, "Please contact support for more information"));
            assertFalse((Boolean) method.invoke(controller, "The answer is 42"));

        } catch (Exception e) {
            fail("Failed to test isUnknownResponse method: " + e.getMessage());
        }
    }

    @Test
    void testEmailSubmissionInQuestionField() {
        // Setup session with a pending question
        session.setAttribute("pendingQuestion", "What is the meaning of life?");
        session.setAttribute("pendingTimestamp", System.currentTimeMillis());

        // Create a request with an email in the question field
        QuestionRequest request = new QuestionRequest();
        request.setQuestion("test@example.com");

        // Call the controller method
        String response = controller.simplify(request, session);

        // Verify the response indicates the email was received
        assertTrue(response.contains("We've received your email address"));
        assertTrue(response.contains("test@example.com"));
        assertTrue(response.contains("What is the meaning of life?"));

        // Verify session attributes were cleared
        assertNull(session.getAttribute("pendingQuestion"));
        assertNull(session.getAttribute("pendingTimestamp"));
    }

    @Test
    void testSessionStatusEndpoint() {
        // Setup session with test data
        session.setAttribute("pendingQuestion", "Test question");
        session.setAttribute("pendingTimestamp", 123456789L);

        // Call the controller method
        Map<String, Object> status = controller.getSessionStatus(session);

        // Verify the response
        assertEquals(session.getId(), status.get("sessionId"));
        assertEquals("Test question", status.get("pendingQuestion"));
        assertEquals(123456789L, status.get("pendingTimestamp"));
        assertEquals(session.getMaxInactiveInterval(), status.get("maxInactiveInterval"));
    }

    @Test
    void testClearSessionEndpoint() {
        // Setup session with test data
        session.setAttribute("pendingQuestion", "Test question");
        session.setAttribute("pendingTimestamp", 123456789L);

        // Call the controller method
        String response = controller.clearSession(session);

        // Verify the response
        assertEquals("Session cleared", response);

        // Verify session attributes were cleared
        assertNull(session.getAttribute("pendingQuestion"));
        assertNull(session.getAttribute("pendingTimestamp"));
    }

    @Test
    void testExtractEmail() {
        // Test the private extractEmail method using reflection
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("extractEmail", String.class);
            method.setAccessible(true);

            assertEquals("test@example.com", method.invoke(controller, "test@example.com"));
            assertEquals("test@example.com", method.invoke(controller, "My email is test@example.com"));
            assertEquals("user.name@domain.co.uk", method.invoke(controller, "Contact me at user.name@domain.co.uk for more info"));
            assertNull(method.invoke(controller, "This is not an email"));
            assertNull(method.invoke(controller, null));
            assertNull(method.invoke(controller, ""));

        } catch (Exception e) {
            fail("Failed to test extractEmail method: " + e.getMessage());
        }
    }

    @Test
    void testFindSimilarData() {
        // Test the findSimilarData method
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod("findSimilarData", String.class);
            method.setAccessible(true);

            String result = (String) method.invoke(controller, "Test question");

            // Verify the result contains the mock document content
            assertEquals("Test document content", result);

            // Verify the vectorStore was called with the correct parameters
            verify(vectorStore).similaritySearch(any(SearchRequest.class));

        } catch (Exception e) {
            fail("Failed to test findSimilarData method: " + e.getMessage());
        }
    }

    @Test
    void testProcessSupportTicket() {
        // Test the processSupportTicket method
        try {
            java.lang.reflect.Method method = JoinaiController.class.getDeclaredMethod(
                "processSupportTicket", String.class, String.class, Long.class);
            method.setAccessible(true);

            // This is mostly a void method that logs information, so we're just verifying it doesn't throw exceptions
            method.invoke(controller, "test@example.com", "Test question", System.currentTimeMillis());

            // Test with null timestamp (should use current time)
            method.invoke(controller, "test@example.com", "Test question", null);

        } catch (Exception e) {
            fail("Failed to test processSupportTicket method: " + e.getMessage());
        }
    }

    @Test
    void testSimplifyWithNoVectorData() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(Collections.emptyList()); // simulate no similar docs

        QuestionRequest request = new QuestionRequest();
        request.setQuestion("Unrelated question");

        String response = controller.simplify(request, session);

        // The AI will still answer, but vector section should be empty
        assertEquals("This is a test response", response);
    }

}
