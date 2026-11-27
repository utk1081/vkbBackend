package com.example.insuranceproposal.service;

final class ChatbotGreeting {

    private static final String GREETING = "Hi Utkarsh,";

    private ChatbotGreeting() {}

    static String prefix(String answer) {
        if (answer == null || answer.isBlank()) {
            return GREETING;
        }

        String trimmedAnswer = answer.strip();
        if (trimmedAnswer.regionMatches(true, 0, GREETING, 0, GREETING.length())) {
            return GREETING + trimmedAnswer.substring(GREETING.length());
        }

        return GREETING + "\n\n" + trimmedAnswer;
    }
}
