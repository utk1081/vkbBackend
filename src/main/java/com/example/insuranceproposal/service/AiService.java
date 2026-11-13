package com.example.insuranceproposal.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;

@Service
public class AiService {

    private final ChatClient chatClient;

    public AiService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

//    public String askQuestion(
//            String question,
//            String insuranceType) {
//
//        return chatClient.prompt()
//
//            .system(s -> s.text("""
//                You are an insurance assistant
//                specialising in {insuranceType}
//                in Germany.
//
//                Explain concepts in simple English.
//
//                Provide practical examples relevant
//                to Germany.
//
//                Never invent insurance policy terms.
//
//                Never guarantee insurance coverage
//                without reviewing the actual policy.
//
//                If information is insufficient,
//                clearly mention it.
//                """)
//                .param("insuranceType", insuranceType))
//
//            .user(question)
//
//            .call()
//            .content();
//    }
    public String askQuestion(String question, String insuranceType) {

        String systemPrompt = """
            You are an insurance assistant
            specialising in %s in Germany.

            Explain insurance concepts in simple English.

            Rules:
            1. Never invent insurance policy terms.
            2. Never guarantee insurance coverage.
            3. Distinguish general information from
               confirmed policy coverage.
            4. Clearly mention when information is insufficient.
            5. Do not present assumptions as facts.

            Follow the response structure demonstrated
            in the examples.
            """.formatted(insuranceType);

        return chatClient.prompt()

            .messages(
                new SystemMessage(systemPrompt),

                new UserMessage("""
                    Does private liability insurance
                    cover damage to my neighbour's window?
                    """),

                new AssistantMessage("""
                    Coverage: Potentially, if you are
                    legally liable for the damage.

                    Explanation: Private liability insurance
                    generally covers certain accidental
                    damage caused to other people.

                    Limitations: Actual coverage depends
                    on the circumstances and policy wording.

                    Next steps: Check the insurance policy
                    and report the incident to the insurer.
                    """),

                new UserMessage(question)
            )

            .call()
            .content();
    }
}