package com.remart.controller;

import com.remart.model.AiDailyUsage;
import com.remart.model.Listing;
import com.remart.model.User;
import com.remart.repository.AiDailyUsageRepository;
import com.remart.repository.ListingRepository;
import com.remart.service.AuthService;
import com.remart.service.GeminiService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
public class AiController {

    private static final int MAX_DAILY_GENERATIONS = 15;

    private final GeminiService geminiService;
    private final AuthService authService;
    private final AiDailyUsageRepository aiDailyUsageRepository;
    private final ListingRepository listingRepository;

    public AiController(GeminiService geminiService,
                        AuthService authService,
                        AiDailyUsageRepository aiDailyUsageRepository,
                        ListingRepository listingRepository) {
        this.geminiService = geminiService;
        this.authService = authService;
        this.aiDailyUsageRepository = aiDailyUsageRepository;
        this.listingRepository = listingRepository;
    }

    @PostMapping("/api/ai/generate-listing")
    public ResponseEntity<?> generateListing(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String title = body.getOrDefault("title", "").trim();
        String category = body.getOrDefault("category", "").trim();
        String condition = body.getOrDefault("condition", "").trim();
        String imageBase64 = body.get("imageBase64");
        String imageMime = body.get("imageMime");

        if (title.isEmpty() && (imageBase64 == null || imageBase64.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Please enter an item title or upload a photo to generate listing details."
            ));
        }

        User user = authService.getUserFromRequest(request);
        String identifier = user != null ? user.getId() : "ip_" + authService.getClientIp(request);
        String today = LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();

        AiDailyUsage usage = aiDailyUsageRepository.findByIdentifierAndUsageDate(identifier, today).orElse(null);
        int currentCount = usage != null ? usage.getCount() : 0;
        if (currentCount >= MAX_DAILY_GENERATIONS) {
            return ResponseEntity.status(429).body(Map.of(
                    "success", false,
                    "error", "DAILY_LIMIT_EXCEEDED",
                    "message", "Generation limit exceeded (" + MAX_DAILY_GENERATIONS + "/" + MAX_DAILY_GENERATIONS + " used today). Please try again tomorrow."
            ));
        }

        Map<String, Object> result = geminiService.generateListing(title, category, condition, imageBase64, imageMime);
        if (Boolean.TRUE.equals(result.get("success"))) {
            if (usage == null) {
                usage = new AiDailyUsage();
                usage.setIdentifier(identifier);
                usage.setUsageDate(today);
                usage.setCount(1);
            } else {
                usage.setCount(usage.getCount() + 1);
            }
            aiDailyUsageRepository.save(usage);
        }

        // Always return 200 with structured success/error JSON
        return ResponseEntity.ok(result);
    }

    @GetMapping("/api/ai-search")
    public ResponseEntity<?> aiSearch(@RequestParam(defaultValue = "") String q) {
        String query = q.trim().toLowerCase();
        if (query.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Search query is required."));
        }
        List<Listing> approved = listingRepository.findByStatusAndIsDeletedFalseOrderByCreatedAtDesc("APPROVED");
        String[] tokens = query.split("\\s+");

        List<Map<String, Object>> scored = new ArrayList<>();
        for (Listing l : approved) {
            String haystack = (l.getTitle() + " " + l.getDescription() + " " + l.getCategory() + " " + l.getCity() + " " + l.getState()).toLowerCase();
            int score = 0;
            for (String t : tokens) {
                if (t.length() > 1 && haystack.contains(t)) score += 10;
            }
            if (score > 0) {
                Map<String, Object> item = ListingController.toListingMap(l, null);
                item.put("_score", score);
                scored.add(item);
            }
        }
        scored.sort((a, b) -> Integer.compare((int) b.get("_score"), (int) a.get("_score")));

        List<Map<String, Object>> aiPicks = scored.stream().limit(4).toList();
        List<Map<String, Object>> moreResults = scored.size() > 4 ? scored.subList(4, scored.size()) : List.of();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "query", q,
                "aiPicks", aiPicks,
                "moreResults", moreResults
        ));
    }
}
