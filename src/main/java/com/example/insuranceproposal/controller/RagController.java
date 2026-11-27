package com.example.insuranceproposal.controller;

import com.example.insuranceproposal.dto.RagSearchRequest;
import com.example.insuranceproposal.service.RagService;
import com.example.insuranceproposal.service.RagService.RagResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/search")
    public List<RagResult> search(@Valid @RequestBody RagSearchRequest request) {
        return ragService.search(request.question(), request.insuranceType(), 5);
    }
}