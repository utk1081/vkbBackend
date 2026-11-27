package com.example.insuranceproposal.dto;

import jakarta.validation.constraints.NotBlank;

public class PdfQuestionRequest {
    @NotBlank
    private String question;

    @NotBlank
    private String documentId;

    @NotBlank
    private String applicationId;

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
}