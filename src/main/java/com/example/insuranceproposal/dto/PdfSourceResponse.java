package com.example.insuranceproposal.dto;

public record PdfSourceResponse(
        String fileName,
        int page,
        double score,
        String text
) {}
