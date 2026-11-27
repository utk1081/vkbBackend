package com.example.insuranceproposal.dto;

import jakarta.validation.constraints.NotBlank;

public record RagSearchRequest(
        @NotBlank String question,
        @NotBlank String insuranceType
) {}
