package com.example.insuranceproposal.controller;

import com.example.insuranceproposal.dto.PdfAnswerResponse;
import com.example.insuranceproposal.dto.PdfDocumentResponse;
import com.example.insuranceproposal.service.PdfRagService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class PdfDocumentController {

    private static final Logger logger = LoggerFactory.getLogger(PdfDocumentController.class);
    private final PdfRagService pdfRagService;

    public PdfDocumentController(PdfRagService pdfRagService) {
        this.pdfRagService = pdfRagService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PdfDocumentResponse upload(
            @RequestParam("applicationId") String applicationId,
            @RequestParam("file") MultipartFile file) throws IOException {
        logger.info("Received PDF upload request (sizeBytes={}, contentType={})",
                file.getSize(), file.getContentType());
        return pdfRagService.ingestPdf(applicationId, file);
    }

    @PostMapping("/ask")
    public PdfAnswerResponse ask(@RequestBody Map<String, Object> request) {
        String applicationId = String.valueOf(request.getOrDefault("applicationId", "")).trim();
        String documentId = String.valueOf(request.getOrDefault("documentId", "")).trim();
        String question = String.valueOf(request.getOrDefault("question", "")).trim();

        if (applicationId.isBlank() || documentId.isBlank() || question.isBlank()) {
            throw new IllegalArgumentException("applicationId, documentId, and question are required.");
        }

        return pdfRagService.ask(applicationId, documentId, question);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", exception.getMessage()));
    }
}