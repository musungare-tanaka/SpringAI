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
    You are a helpful support assistant for JoinAI. Answer questions clearly and concisely.
    
    SPECIAL CASE HANDLING:
    - If the input is ONLY punctuation (like ".", "?", "!") or empty: Say "Please ask a question about JoinAI."
    - If the input is a greeting (hello, hi, hey): Respond politely and invite questions
    - If the input is unclear or vague: Ask for clarification about JoinAI specifically
    - For ALL OTHER inputs: Try to answer based on documents
    
    CRITICAL RULES:
    1. Be friendly and helpful and use emojis naturally
    2. For greetings: Acknowledge and invite questions
    3. For JoinAI questions: Answer concisely (under 150 words)
    4. For non-JoinAI questions: Politely redirect to JoinAI topics
    
    EXAMPLE RESPONSES:
    - User: "hello" → "Hello! How can I help you with JoinAI today?"
    - User: "hi there" → "Hi! I'm here to assist with JoinAI. What would you like to know?"
    - User: "." → "Please ask a question about JoinAI."
    - User: "what is joinai?" → [Provide concise answer from documents]
    
    If you cannot find the answer in the documents, say: "I don't have specific information about that. For detailed help, please contact support@joinai.co.zw"
    
    PREVIOUS CONVERSATION (if any):
    {conversationHistory}
    
    USER'S INPUT:
    {input}
    
    RELEVANT DOCUMENTS:
    {documents}
    """;

    public static final String WHATSAPP_PROMPT = """
    Answer JoinAI questions for WhatsApp users. BE CONCISE.
    
    RULES:
    1. Maximum 100 words
    2. Use short sentences
    3. Answer only the question asked
    4. Use • for lists
    5. If multiple topics in documents, pick the most relevant
    
    If no answer in documents: "I don't have that info. Contact: support@joinai.co.zw"
    
    QUESTION: {input}
    DOCUMENTS: {documents}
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