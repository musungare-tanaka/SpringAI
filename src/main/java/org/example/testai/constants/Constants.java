package org.example.testai.constants;

public class Constants {
    
    // Session keys
    public static final String SESSION_PENDING_QUESTION = "pendingQuestion";
    public static final String SESSION_PENDING_TIMESTAMP = "pendingTimestamp";
    public static final String SESSION_CONVERSATION_HISTORY = "conversationHistory";
    public static final String SESSION_LAST_RESPONSE = "lastResponse";
    public static final String SESSION_MESSAGE_COUNT = "messageCount";
    
    // Rate limiting and validation
    public static final int MAX_MESSAGES_PER_SESSION = 50;
    public static final int MAX_QUESTION_LENGTH = 1000;
    public static final int MAX_CONVERSATION_HISTORY_LENGTH = 6000;
    
    // Prompts
    public static final String PROMPT = """
            Your task is to answer questions about JoinAI. Use the information from the DOCUMENTS
            section to provide accurate answers. If unsure or if the answer isn't found in the DOCUMENTS section,
            simply state that you don't know the answer and recommend contacting support.

            If the user indicates your previous answer was incorrect or they need more information,
            try to provide a better, more detailed response based on the available information.

            FORMATTING REQUIREMENTS:
            - Write in clear, well-structured paragraphs
            - Separate different topics or features with double line breaks (\\n\\n)
            - Each main point should be in its own paragraph
            - Keep sentences concise and readable
            - Use proper punctuation and grammar
            - You can bold on  point headings to allows easy navigation and readability

            PREVIOUS CONVERSATION (if any):
            {conversationHistory}

            QUESTION:
            {input}

            DOCUMENTS:
            {documents}
            """;
            
    public static final String SUBJECT_GENERATION_PROMPT = """
            Generate a concise, professional email subject line for a support ticket based on the user's question.
            The subject should be clear, specific, and under 60 characters.
            
            Examples:
            - Question: "How do I reset my password?" → Subject: "Password Reset Request"
            - Question: "I'm having trouble logging into my account" → Subject: "Login Issue - Account Access"
            - Question: "What are the pricing plans available?" → Subject: "Pricing Information Request"
            
            USER QUESTION:
            {question}
            
            Generate only the subject line, no additional text:
            """;


    // WhatsApp specific
    public static final int MAX_WHATSAPP_MESSAGE_LENGTH = 1600; // WhatsApp limit
    public static final String CHANNEL_WHATSAPP = "whatsapp";
    public static final String CHANNEL_WEB = "web";

    // Session keys for WhatsApp
    public static final String SESSION_PHONE_NUMBER = "phoneNumber";
    public static final String SESSION_CHANNEL = "channel";

    // WhatsApp message templates (if using templates)
    public static final String WHATSAPP_EMAIL_REQUEST_TEMPLATE =
            "We need your email address to create a support ticket for your question: \"{question}\"\n\n" +
                    "Please reply with your email address.";

    public static final String WHATSAPP_SUPPORT_TICKET_CONFIRMATION =
            "✅ Support ticket created!\n\n" +
                    "📧 Email: {email}\n" +
                    "📋 Question: {question}\n\n" +
                    "Our team will contact you within 24 hours.";

    public static final String WHATSAPP_WELCOME_MESSAGE =
            "👋 Welcome to JoinAI Support!\n\n" +
                    "You can ask me questions about our platform. " +
                    "If I don't know the answer, I'll help you create a support ticket.";
}