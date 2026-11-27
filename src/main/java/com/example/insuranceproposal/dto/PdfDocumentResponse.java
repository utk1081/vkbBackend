package com.example.insuranceproposal.dto;

public record PdfDocumentResponse(
        String documentId,
        String fileName,
        int pageCount,
        int chunkCount
) {}
