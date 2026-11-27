package com.example.insuranceproposal.service;

import tools.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RagService {

    private final EmbeddingModel embeddingModel;
    private final RestClient qdrant;
    private final String collection;

    public RagService(EmbeddingModel embeddingModel,
                      @Value("${qdrant.base-url}") String qdrantBaseUrl,
                      @Value("${qdrant.collection}") String collection) {
        this.embeddingModel = embeddingModel;
        this.qdrant = RestClient.builder().baseUrl(qdrantBaseUrl).build();
        this.collection = collection;
    }

    @PostConstruct
    public void initializeKnowledgeBase() {
        try {
            float[] probe = embeddingModel.embed("insurance knowledge initialization");
            Map<String, Object> collectionConfig = Map.of(
                    "vectors", Map.of("size", probe.length, "distance", "Cosine")
            );
            qdrant.put()
                    .uri("/collections/{collection}", collection)
                    .body(collectionConfig)
                    .retrieve()
                    .toBodilessEntity();

            List<Map<String, Object>> points = new ArrayList<>();
            for (KnowledgeDocument document : knowledgeDocuments()) {
                float[] vector = embeddingModel.embed(document.text());
                points.add(Map.of(
                        "id", UUID.nameUUIDFromBytes(document.id().getBytes()).toString(),
                        "vector", vector,
                        "payload", Map.of(
                                "text", document.text(),
                                "insuranceType", document.insuranceType(),
                                "source", document.source()
                        )
                ));
            }

            qdrant.put()
                    .uri("/collections/{collection}/points", collection)
                    .body(Map.of("points", points))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception exception) {
            System.err.println("RAG vector database initialization failed: " + exception.getMessage());
            System.err.println("RAG will be retried on the next application start; ensure Qdrant is reachable.");
        }
    }

    public List<RagResult> search(String question, String insuranceType, int limit) {
        float[] queryVector = embeddingModel.embed(question);

        Map<String, Object> filter = Map.of("must", List.of(Map.of(
                "key", "insuranceType",
                "match", Map.of("value", insuranceType)
        )));

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("vector", queryVector);
        request.put("limit", limit);
        request.put("with_payload", true);
        request.put("filter", filter);

        JsonNode response = qdrant.post()
                .uri("/collections/{collection}/points/search", collection)
                .body(request)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.has("result")) {
            return List.of();
        }

        List<RagResult> results = new ArrayList<>();
        for (JsonNode point : response.path("result")) {
            JsonNode payload = point.path("payload");
            results.add(new RagResult(
                    payload.path("text").asText(),
                    payload.path("source").asText(),
                    point.path("score").asDouble()
            ));
        }
        return results;
    }

    public String buildContext(List<RagResult> results) {
        if (results.isEmpty()) {
            return "No relevant knowledge-base documents were found.";
        }

        StringBuilder context = new StringBuilder();
        for (RagResult result : results) {
            context.append("Source: ").append(result.source()).append('\n');
            context.append(result.text()).append("\n\n");
        }
        return context.toString().trim();
    }

    private List<KnowledgeDocument> knowledgeDocuments() {
        return List.of(
                new KnowledgeDocument("liability-neighbour-window", "Private liability insurance may cover accidental damage to property belonging to another person if the policyholder is legally liable. Actual coverage depends on the policy wording, the circumstances, and exclusions.", "Private liability", "Knowledge base: general private liability guidance"),
                new KnowledgeDocument("liability-exclusion-intent", "Damage caused intentionally is generally not covered by private liability insurance. Accidents and negligence may be covered where the applicable policy conditions are met.", "Private liability", "Knowledge base: general private liability guidance"),
                new KnowledgeDocument("liability-report", "After a potentially covered incident, the insurer should be notified promptly and the policy wording, deductible, and claim process should be reviewed.", "Private liability", "Knowledge base: general claims guidance"),
                new KnowledgeDocument("travel-emergency", "Travel health insurance may cover medically necessary emergency treatment abroad. Coverage limits, deductibles, pre-existing-condition rules, and whether advance approval is required vary by contract.", "Travel", "Knowledge base: general travel insurance guidance"),
                new KnowledgeDocument("travel-cancellation", "Travel cancellation insurance may reimburse covered cancellation costs for listed insured events. Cancellation for an excluded reason is not covered.", "Travel", "Knowledge base: general travel insurance guidance"),
                new KnowledgeDocument("home-burglary", "Household or home insurance may cover theft, attempted burglary, and resulting damage according to the policy terms. Security requirements and the insured sum can affect a claim.", "Home", "Knowledge base: general home insurance guidance")
        );
    }

    private record KnowledgeDocument(String id, String text, String insuranceType, String source) {}

    public record RagResult(String text, String source, double score) {}
}