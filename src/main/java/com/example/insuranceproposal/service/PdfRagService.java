package com.example.insuranceproposal.service;

import com.example.insuranceproposal.dto.PdfAnswerResponse;
import com.example.insuranceproposal.dto.PdfDocumentResponse;
import com.example.insuranceproposal.dto.PdfSourceResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PdfRagService {

    private static final Logger logger = LoggerFactory.getLogger(PdfRagService.class);
    private static final int CHUNK_SIZE = 900;
    private static final int CHUNK_OVERLAP = 150;
    private static final int EMBEDDING_BATCH_SIZE = 32;

    private final EmbeddingModel embeddingModel;
    private final ChatClient chatClient;
    private final org.springframework.web.client.RestClient qdrant;
    private final String collection;

    public PdfRagService(EmbeddingModel embeddingModel,
                         ChatClient.Builder chatClientBuilder,
                         @Value("${qdrant.base-url}") String qdrantBaseUrl,
                         @Value("${qdrant.collection}") String collection) {
        this.embeddingModel = embeddingModel;
        this.chatClient = chatClientBuilder.build();
        this.qdrant = org.springframework.web.client.RestClient.builder().baseUrl(qdrantBaseUrl).build();
        this.collection = collection;
    }

    public PdfDocumentResponse ingestPdf(String applicationId, MultipartFile file) throws IOException {
        if (file.isEmpty() || !"application/pdf".equalsIgnoreCase(file.getContentType())) {
            logger.warn("Rejecting PDF upload: empty file or unsupported content type (sizeBytes={}, contentType={})",
                    file.getSize(), file.getContentType());
            throw new IllegalArgumentException("Only a non-empty PDF file is supported.");
        }

        String documentId = UUID.randomUUID().toString();
        long startedAt = System.nanoTime();
        String stage = "PDF parsing";
        int pageCount;
        List<PdfChunk> chunks = new ArrayList<>();

        logger.info("Starting PDF ingestion (documentId={}, sizeBytes={})", documentId, file.getSize());
        try {
            try (PDDocument document = Loader.loadPDF(file.getBytes())) {
                pageCount = document.getNumberOfPages();
                logger.info("PDF parsed (documentId={}, pageCount={})", documentId, pageCount);
                for (int page = 1; page <= pageCount; page++) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    stripper.setStartPage(page);
                    stripper.setEndPage(page);
                    String pageText = stripper.getText(document).replaceAll("\\s+", " ").trim();

                    for (String chunk : chunkText(pageText)) {
                        if (chunk.isBlank()) {
                            continue;
                        }

                        chunks.add(new PdfChunk(chunk, page));
                    }
                }
            }

            if (chunks.isEmpty()) {
                throw new IllegalArgumentException("The PDF contains no extractable text.");
            }

            logger.info("PDF text extracted (documentId={}, pageCount={}, chunkCount={})",
                    documentId, pageCount, chunks.size());
            stage = "Qdrant collection check";
            logger.info("Checking Qdrant collection (documentId={}, collection={})", documentId, collection);
            ensureCollection();
            logger.info("Qdrant collection ready (documentId={}, collection={})", documentId, collection);
            List<Map<String, Object>> points = new ArrayList<>(chunks.size());
            String fileName = file.getOriginalFilename() == null ? "document.pdf" : file.getOriginalFilename();
            for (int start = 0; start < chunks.size(); start += EMBEDDING_BATCH_SIZE) {
                List<PdfChunk> batch = chunks.subList(
                        start,
                        Math.min(start + EMBEDDING_BATCH_SIZE, chunks.size())
                );
                int batchNumber = start / EMBEDDING_BATCH_SIZE + 1;
                int batchCount = (chunks.size() + EMBEDDING_BATCH_SIZE - 1) / EMBEDDING_BATCH_SIZE;
                stage = "OpenAI embedding batch " + batchNumber + "/" + batchCount;
                long batchStartedAt = System.nanoTime();
                logger.info("Embedding PDF chunks (documentId={}, batch={}/{}, chunkCount={})",
                        documentId, batchNumber, batchCount, batch.size());
                List<float[]> vectors = embeddingModel.embed(
                        batch.stream().map(PdfChunk::text).toList()
                );
                logger.info("PDF chunks embedded (documentId={}, batch={}/{}, durationMs={})",
                        documentId, batchNumber, batchCount, elapsedMillis(batchStartedAt));
                if (vectors.size() != batch.size()) {
                    throw new IllegalStateException("Embedding response count did not match the PDF chunk count.");
                }

                for (int index = 0; index < batch.size(); index++) {
                    PdfChunk chunk = batch.get(index);
                    int chunkIndex = start + index;
                    String pointId = UUID.nameUUIDFromBytes(
                            (applicationId + documentId + chunk.page() + chunkIndex).getBytes()).toString();

                    points.add(Map.of(
                            "id", pointId,
                            "vector", vectors.get(index),
                            "payload", Map.of(
                                    "text", chunk.text(),
                                    "applicationId", applicationId,
                                    "documentId", documentId,
                                    "fileName", fileName,
                                    "page", chunk.page()
                            )
                    ));
                }
            }

            stage = "Qdrant point upsert";
            logger.info("Storing PDF vectors in Qdrant (documentId={}, pointCount={})", documentId, points.size());
            qdrant.put()
                    .uri("/collections/{collection}/points", collection)
                    .body(Map.of("points", points))
                    .retrieve()
                    .toBodilessEntity();

            logger.info("PDF ingestion completed (documentId={}, pageCount={}, chunkCount={}, durationMs={})",
                    documentId, pageCount, chunks.size(), elapsedMillis(startedAt));
            return new PdfDocumentResponse(
                    documentId,
                    fileName,
                    pageCount,
                    chunks.size()
            );
        } catch (IOException | RuntimeException exception) {
            logger.error("PDF ingestion failed (documentId={}, stage={}, durationMs={})",
                    documentId, stage, elapsedMillis(startedAt), exception);
            throw exception;
        }
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private record PdfChunk(String text, int page) {}

    public PdfAnswerResponse ask(String applicationId, String documentId, String question) {
        float[] queryVector = embeddingModel.embed(question);

        Map<String, Object> documentFilter = Map.of("must", List.of(
                Map.of("key", "applicationId", "match", Map.of("value", applicationId)),
                Map.of("key", "documentId", "match", Map.of("value", documentId))
        ));

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("vector", queryVector);
        request.put("limit", 5);
        request.put("with_payload", true);
        request.put("filter", documentFilter);

        JsonNode response = qdrant.post()
                .uri("/collections/{collection}/points/search", collection)
                .body(request)
                .retrieve()
                .body(JsonNode.class);

        List<PdfSourceResponse> sources = new ArrayList<>();
        StringBuilder context = new StringBuilder();

        if (response != null) {
            for (JsonNode point : response.path("result")) {
                JsonNode payload = point.path("payload");
                String text = payload.path("text").asText();
                String fileName = payload.path("fileName").asText("document.pdf");
                int page = payload.path("page").asInt(1);
                double score = point.path("score").asDouble(0.0);

                sources.add(new PdfSourceResponse(fileName, page, score, text));
                context.append("Source: ").append(fileName).append(" page ").append(page).append('\n');
                context.append(text).append("\n\n");
            }
        }

        if (sources.isEmpty()) {
            return new PdfAnswerResponse(
                    ChatbotGreeting.prefix("I could not find relevant information in the uploaded PDF for this question."),
                    List.of()
            );
        }

        String answer = chatClient.prompt()
                .system("""
                        You answer questions about an insurance PDF.
                        Begin every answer with exactly "Hi Utkarsh,".
                        Use only the supplied PDF context. Do not invent information.
                        Clearly state if the PDF does not contain enough information.
                        Keep the answer concise and useful.
                        """)
                .user("PDF context:\n" + context + "\nQuestion: " + question)
                .call()
                .content();

        return new PdfAnswerResponse(ChatbotGreeting.prefix(answer), sources);
    }

    private void ensureCollection() {
        try {
            qdrant.get()
                    .uri("/collections/{collection}", collection)
                    .retrieve()
                    .toBodilessEntity();
            return;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() != 404) {
                throw exception;
            }
        }

        float[] probe = embeddingModel.embed("insurance PDF initialization");
        Map<String, Object> collectionConfig = Map.of(
                "vectors", Map.of("size", probe.length, "distance", "Cosine")
        );

        qdrant.put()
                .uri("/collections/{collection}", collection)
                .body(collectionConfig)
                .retrieve()
                .toBodilessEntity();
    }

    private List<String> chunkText(String text) {
        List<String> chunks = new ArrayList<>();
        if (text.isBlank()) {
            return chunks;
        }

        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + CHUNK_SIZE, text.length());
            chunks.add(text.substring(start, end).trim());
            if (end == text.length()) {
                break;
            }
            start = Math.max(0, end - CHUNK_OVERLAP);
        }
        return chunks;
    }
}