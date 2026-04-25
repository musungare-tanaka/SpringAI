package org.example.testai.util;




public class EmailValidator {
    
    public static boolean isValidEmail(String email) {
        return email != null && ValidationPatterns.EMAIL_PATTERN.matcher(email.trim()).matches();
    }
    
    public static boolean isLikelyEmail(String text) {
        if (text == null) return false;
        String trimmedText = text.trim();
        return ValidationPatterns.EMAIL_EXTRACT_PATTERN.matcher(trimmedText).find();
    }
    
    public static String extractEmail(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        java.util.regex.Matcher matcher = ValidationPatterns.EMAIL_EXTRACT_PATTERN.matcher(text.trim());
        return matcher.find() ? matcher.group() : null;
    }
}
