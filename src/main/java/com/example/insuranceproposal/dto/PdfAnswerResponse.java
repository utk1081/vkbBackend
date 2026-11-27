package com.example.insuranceproposal.dto;

import java.util.List;

public record PdfAnswerResponse(
        String answer,
        List<PdfSourceResponse> sources
) {}
