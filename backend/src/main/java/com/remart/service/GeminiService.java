package com.remart.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class GeminiService {

    private static final String SYSTEM_PROMPT = """
            You are an expert AI Marketplace Specialist for ReMart AI (peer-to-peer used & new goods classifieds in India).
            Based on the seller's input (item title/summary, optional category, optional image), return ONLY valid JSON with keys:
            - suggested_title (string, max 90 chars)
            - category (exactly one of: "Electronics", "Vehicles", "Property", "Furniture", "Fashion & Apparel", "Books & Education", "Sports & Hobbies", "Home & Garden", "Services", "Jobs", "Other")
            - recommended_price (integer INR)
            - price_range_min (integer INR)
            - price_range_max (integer INR)
            - price_reasoning (string, 1 sentence)
            - description (string, under 420 chars)
            - tags (array of 3-5 lowercase strings)
            """;

    private static final String MODERATION_PROMPT = """
            You are a Trust & Safety automated moderator for an Indian classifieds marketplace (ReMart AI).
            Inspect the listing title, description, price, and optional image.
            Reject items that involve tobacco/vapes, weapons/ammunition, adult/NSFW content, illegal drugs, live animals/pets, counterfeit currency, or obvious scams.
            Respond ONLY with valid JSON:
            {
              "status": "APPROVED" | "FLAGGED" | "REJECTED",
              "reasons": ["short reason if flagged/rejected"],
              "confidence_score": 0.0 to 1.0
            }
            """;

    private static final String SEARCH_PROMPT = """
            You are an intelligent marketplace search assistant for ReMart AI (an Indian peer-to-peer classifieds site).
            Given the user's natural-language search query and a JSON list of active listings (id, title, category, price, city, state),
            return ONLY valid JSON with:
            - matched_ids (array of integer listing IDs from the catalog ordered by relevance, empty array if none match)
            - keywords (array of 1-5 lowercase search keywords extracted/expanded from the query)
            - explanation (string, 1 short sentence describing what you matched, e.g. "Matched electronics under ₹50,000 in Bengaluru.")
            """;

    private final String freeKey;
    private final String paidKey;
    private final String freeModel;
    private final String paidModel;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    public GeminiService(
            @Value("${remart.gemini.free-key:}") String freeKey,
            @Value("${remart.gemini.paid-key:}") String paidKey,
            @Value("${remart.gemini.free-model:gemini-3.1-flash-lite}") String freeModel,
            @Value("${remart.gemini.paid-model:gemini-2.5-flash}") String paidModel) {
        this.freeKey = freeKey != null ? freeKey.trim() : "";
        this.paidKey = paidKey != null ? paidKey.trim() : "";
        this.freeModel = freeModel != null ? freeModel.trim() : "gemini-3.1-flash-lite";
        this.paidModel = paidModel != null ? paidModel.trim() : "gemini-2.5-flash";
    }

    public Map<String, Object> generateListing(String title, String category, String condition, String imageBase64, String imageMime) {
        String primaryKey = !freeKey.isEmpty() ? freeKey : paidKey;
        if (primaryKey.isEmpty()) {
            return Map.of(
                    "success", false,
                    "error", "CONFIG_MISSING",
                    "message", "Gemini API key is not configured on the Spring Boot server. Set GEMINI_API_KEY and restart."
            );
        }

        String userPrompt = SYSTEM_PROMPT + "\n\nItem Title / Keywords: \"" + (title != null ? title : "") + "\"\n"
                + (category != null && !category.isBlank() ? "Preferred Category: " + category + "\n" : "")
                + (condition != null && !condition.isBlank() ? "Condition: " + condition + "\n" : "");

        List<Map<String, Object>> parts = new ArrayList<>();
        parts.add(Map.of("text", userPrompt));
        if (imageBase64 != null && !imageBase64.isBlank() && imageMime != null && !imageMime.isBlank()) {
            parts.add(Map.of("inline_data", Map.of("mime_type", imageMime, "data", imageBase64)));
        }

        return callGeminiJsonWithFailover(parts, "GENERATION_FAILED", "Generation failed: No response received from Google Gemini API.");
    }

    public Map<String, Object> smartSearch(String query, List<Map<String, Object>> catalog) {
        String catalogJson;
        try {
            catalogJson = mapper.writeValueAsString(catalog);
        } catch (Exception ex) {
            catalogJson = "[]";
        }

        String userPrompt = SEARCH_PROMPT
                + "\n\nUser Search Query: \"" + (query != null ? query : "") + "\"\n"
                + "Active Listings Catalog:\n" + catalogJson;

        List<Map<String, Object>> parts = List.of(Map.of("text", userPrompt));
        return callGeminiJsonWithFailover(parts, "AI_SEARCH_FAILED", "AI search failed: No response received from Google Gemini API.");
    }

    private Map<String, Object> callGeminiJsonWithFailover(List<Map<String, Object>> parts, String errorCode, String fallbackMessage) {
        String primaryKey = !freeKey.isEmpty() ? freeKey : paidKey;
        if (primaryKey.isEmpty()) {
            return Map.of(
                    "success", false,
                    "error", "CONFIG_MISSING",
                    "message", "Gemini API key is not configured on the Spring Boot server. Set GEMINI_API_KEY and restart."
            );
        }

        String activeModel = !freeKey.isEmpty() ? freeModel : paidModel;
        String keyTier = !freeKey.isEmpty() ? "FREE" : "PAID";
        String lastError = "";
        int lastStatus = 0;

        try {
            String raw = callGeminiEndpoint(primaryKey, activeModel, parts);
            Map<String, Object> parsed = parseJsonFromGemini(raw);
            return Map.of("success", true, "data", parsed, "engine", "GEMINI (" + activeModel + " - " + keyTier + ")");
        } catch (HttpClientErrorException ex) {
            lastStatus = ex.getStatusCode().value();
            lastError = extractGoogleError(ex.getResponseBodyAsString());
        } catch (Exception ex) {
            lastError = ex.getMessage();
        }

        // Failover to paid key with paid model if free key failed
        if (!freeKey.isEmpty() && !paidKey.isEmpty() && !paidKey.equals(freeKey)) {
            try {
                String raw = callGeminiEndpoint(paidKey, paidModel, parts);
                Map<String, Object> parsed = parseJsonFromGemini(raw);
                return Map.of("success", true, "data", parsed, "engine", "GEMINI (" + paidModel + " - PAID)");
            } catch (HttpClientErrorException ex) {
                lastStatus = ex.getStatusCode().value();
                lastError = extractGoogleError(ex.getResponseBodyAsString());
            } catch (Exception ex) {
                lastError = ex.getMessage();
            }
        }

        String msg = lastError != null && !lastError.isBlank()
                ? "Google Gemini Error (" + (lastStatus > 0 ? lastStatus : 502) + "): " + lastError
                : fallbackMessage;
        return Map.of("success", false, "error", errorCode, "message", msg);
    }

    public Map<String, Object> moderateListing(String title, String description, Double price, byte[] imageBytes, String imageMime) {
        String primaryKey = !freeKey.isEmpty() ? freeKey : paidKey;
        if (primaryKey.isEmpty()) {
            return Map.of(
                    "status", "APPROVED",
                    "reasons", List.of("No moderation keys configured; skipped."),
                    "confidence_score", 0.5,
                    "tier_used", "FALLBACK"
            );
        }

        String text = MODERATION_PROMPT + "\n\nTitle: " + title + "\nDescription: " + description + "\nPrice: INR " + price;
        List<Map<String, Object>> parts = new ArrayList<>();
        parts.add(Map.of("text", text));
        if (imageBytes != null && imageBytes.length > 0) {
            String b64 = Base64.getEncoder().encodeToString(imageBytes);
            parts.add(Map.of("inline_data", Map.of("mime_type", imageMime != null ? imageMime : "image/jpeg", "data", b64)));
        }

        String activeModel = !freeKey.isEmpty() ? freeModel : paidModel;
        String tier = !freeKey.isEmpty() ? "FREE" : "PAID";

        try {
            String raw = callGeminiEndpoint(primaryKey, activeModel, parts);
            Map<String, Object> parsed = parseJsonFromGemini(raw);
            parsed.put("tier_used", tier);
            return parsed;
        } catch (Exception ex) {
            if (!freeKey.isEmpty() && !paidKey.isEmpty() && !paidKey.equals(freeKey)) {
                try {
                    String raw = callGeminiEndpoint(paidKey, paidModel, parts);
                    Map<String, Object> parsed = parseJsonFromGemini(raw);
                    parsed.put("tier_used", "PAID");
                    return parsed;
                } catch (Exception ignored) {}
            }
        }

        return Map.of(
                "status", "APPROVED",
                "reasons", List.of("Moderation fallback approval."),
                "confidence_score", 0.5,
                "tier_used", "FALLBACK"
        );
    }

    private String callGeminiEndpoint(String apiKey, String model, List<Map<String, Object>> parts) throws Exception {
        String cleanModel = model.replaceFirst("^models/", "");
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + cleanModel + ":generateContent?key=" + apiKey;

        Map<String, Object> payload = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", parts)),
                "generationConfig", Map.of("temperature", 0.2, "responseMimeType", "application/json")
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);
        ResponseEntity<String> resp = restTemplate.postForEntity(url, entity, String.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonFromGemini(String responseBody) throws Exception {
        JsonNode root = mapper.readTree(responseBody);
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new IllegalStateException("Google Gemini returned empty candidates.");
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        String text = null;
        for (JsonNode p : parts) {
            if (p.has("text")) {
                text = p.get("text").asText();
            }
        }
        if (text == null || text.isBlank()) {
            throw new IllegalStateException("Google Gemini returned empty text.");
        }
        String cleaned = text.replaceFirst("^```json\\s*", "").replaceFirst("```\\s*$", "").trim();
        return mapper.readValue(cleaned, Map.class);
    }

    private String extractGoogleError(String body) {
        try {
            JsonNode root = mapper.readTree(body);
            JsonNode err = root.path("error");
            if (err.has("message")) return err.get("message").asText();
            if (err.has("status")) return err.get("status").asText();
        } catch (Exception ignored) {}
        return body;
    }
}
