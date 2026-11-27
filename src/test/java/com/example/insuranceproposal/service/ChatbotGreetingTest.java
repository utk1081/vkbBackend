package com.example.insuranceproposal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChatbotGreetingTest {

    @Test
    void prefixAddsGreetingToAnswer() {
        assertEquals("Hi Utkarsh,\n\nAnswer", ChatbotGreeting.prefix("Answer"));
    }

    @Test
    void prefixDoesNotDuplicateGreeting() {
        assertEquals("Hi Utkarsh,\n\nAnswer", ChatbotGreeting.prefix("Hi Utkarsh,\n\nAnswer"));
    }

    @Test
    void prefixNormalizesGreetingCapitalization() {
        assertEquals("Hi Utkarsh,\n\nAnswer", ChatbotGreeting.prefix("hi utkarsh,\n\nAnswer"));
    }

    @Test
    void prefixReturnsGreetingForEmptyAnswer() {
        assertEquals("Hi Utkarsh,", ChatbotGreeting.prefix(" "));
    }
}
