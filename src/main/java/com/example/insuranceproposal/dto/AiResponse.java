
package com.example.insuranceproposal.dto;

public record AiResponse(
    String coverage,
    String explanation,
    String limitations,
    String nextSteps
) {}