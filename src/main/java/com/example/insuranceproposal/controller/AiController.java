package com.example.insuranceproposal.controller;

import com.example.insuranceproposal.dto.AiRequest;
import com.example.insuranceproposal.dto.AiResponse;
import com.example.insuranceproposal.service.AiService;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/ask")
    public AiResponse ask(
            @Valid @RequestBody AiRequest request) {

        String answer =
                aiService.askQuestion(request.question(), request.insuranceType());

        return new AiResponse(answer);
    }
}