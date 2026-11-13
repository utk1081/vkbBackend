package com.example.insuranceproposal.dto;

import jakarta.validation.constraints.NotBlank;

public record AiRequest(

    @NotBlank
    String question,

    @NotBlank
    String insuranceType

) {}