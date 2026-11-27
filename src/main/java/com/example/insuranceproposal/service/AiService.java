package com.example.insuranceproposal.service;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Service;

import com.example.insuranceproposal.dto.AiResponse;
import com.example.insuranceproposal.service.RagService.RagResult;
import tools.jackson.databind.ObjectMapper;

@Service
public class AiService {

    private final ChatClient chatClient;
    private final RagService ragService;
    private final ObjectMapper objectMapper;

    public AiService(ChatClient.Builder builder, RagService ragService, ObjectMapper objectMapper) {
        this.chatClient = builder.build();
        this.ragService = ragService;
        this.objectMapper = objectMapper;
    }

    public AiResponse askQuestion(
            String question,
            String insuranceType) {

        List<RagResult> ragResults;
        try {
            ragResults = ragService.search(question, insuranceType, 3);
        } catch (Exception exception) {
            ragResults = List.of();
        }
        String ragContext = ragService.buildContext(ragResults);

        String systemPrompt = """
            You are an insurance assistant
            specialising in %s in Germany.

            Explain insurance concepts in simple English.
            Begin the coverage field with exactly "Hi Utkarsh,".

            Use only the supplied knowledge-base context for factual grounding.
            If the context is insufficient, say that clearly instead of inventing details.

            Knowledge-base context:
            %s

            Rules:
            1. Never invent insurance policy terms.
            2. Never guarantee insurance coverage.
            3. Distinguish general information from confirmed policy coverage.
            4. Clearly mention when information is insufficient.
            5. Do not present assumptions as facts.

            Return the answer using the requested structured output format.
            """.formatted(insuranceType, ragContext);

        String content = chatClient.prompt()

            .messages(
                new SystemMessage(systemPrompt),

                new UserMessage("""
                    Does private liability insurance
                    cover damage to my neighbour's window?
                    """),

                new AssistantMessage("""
                    {
                      "coverage": "Potentially covered, if you are legally liable.",
                      "explanation": "Private liability insurance generally covers certain accidental damage caused to other people.",
                      "limitations": "Actual coverage depends on the circumstances and policy wording.",
                      "nextSteps": "Check the insurance policy and report the incident to the insurer."
                    }
                    """),

                new UserMessage(question)
            )

            .call()
            .content();

        if (content == null || content.isBlank()) {
            return new AiResponse(
                    ChatbotGreeting.prefix("Coverage could not be confirmed."),
                    "The AI service did not return an answer.",
                    "Coverage depends on the actual policy wording.",
                    "Review the policy or contact the insurer."
            );
        }

        String json = content.trim();
        if (json.startsWith("```")) {
            int firstLine = json.indexOf('\n');
            int lastFence = json.lastIndexOf("```");
            if (firstLine >= 0 && lastFence > firstLine) {
                json = json.substring(firstLine + 1, lastFence).trim();
            }
        }

        try {
            AiResponse response = objectMapper.readValue(json, AiResponse.class);
            return new AiResponse(
                    ChatbotGreeting.prefix(response.coverage()),
                    response.explanation(),
                    response.limitations(),
                    response.nextSteps()
            );
        } catch (Exception exception) {
            return new AiResponse(
                    ChatbotGreeting.prefix("Coverage could not be confirmed."),
                    ChatbotGreeting.prefix(content),
                    "The answer could not be verified against a specific policy.",
                    "Review the policy wording or contact the insurer."
            );
        }
    }
}