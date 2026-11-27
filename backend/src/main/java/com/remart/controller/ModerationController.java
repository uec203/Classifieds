package com.remart.controller;

import com.remart.model.Listing;
import com.remart.model.Report;
import com.remart.repository.ListingRepository;
import com.remart.repository.ReportRepository;
import com.remart.service.GeminiService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/moderation")
public class ModerationController {

    private final ListingRepository listingRepository;
    private final ReportRepository reportRepository;
    private final GeminiService geminiService;
    private final String adminSecret;

    public ModerationController(ListingRepository listingRepository,
                                ReportRepository reportRepository,
                                GeminiService geminiService,
                                @Value("${remart.admin-key:poco-admin-2026}") String adminSecret) {
        this.listingRepository = listingRepository;
        this.reportRepository = reportRepository;
        this.geminiService = geminiService;
        this.adminSecret = adminSecret;
    }

    private boolean isAdmin(HttpServletRequest req, String bodyKey) {
        String key = req.getHeader("x-admin-key");
        if (key == null || key.isBlank()) key = req.getParameter("key");
        if ((key == null || key.isBlank()) && bodyKey != null) key = bodyKey;
        return key != null && key.equals(adminSecret);
    }

    @GetMapping("/list")
    public ResponseEntity<?> list(HttpServletRequest request) {
        if (!isAdmin(request, null)) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Unauthorized: Invalid Admin Key"));
        }
        List<Listing> all = listingRepository.findByIsDeletedFalseOrderByCreatedAtDesc();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "listings", all.stream().map(l -> ListingController.toListingMap(l, null)).toList()
        ));
    }

    @PostMapping("/action")
    public ResponseEntity<?> action(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (!isAdmin(request, body.get("key") != null ? String.valueOf(body.get("key")) : null)) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Unauthorized: Invalid Admin Key"));
        }
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        String action = String.valueOf(body.getOrDefault("action", "APPROVE")).toUpperCase();
        String reason = body.get("reason") != null ? String.valueOf(body.get("reason")) : null;

        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null) return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));

        switch (action) {
            case "APPROVE" -> l.setStatus("APPROVED");
            case "REJECT" -> l.setStatus("REJECTED");
            case "DELETE" -> { l.setStatus("DELETED"); l.setDeleted(true); }
            default -> l.setStatus("PENDING");
        }
        if (reason != null) l.setModerationReason(reason);
        l.setUpdatedAt(Instant.now());
        listingRepository.save(l);
        return ResponseEntity.ok(Map.of("success", true, "status", l.getStatus()));
    }

    @PostMapping("/inspect")
    public ResponseEntity<?> inspect(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (!isAdmin(request, body.get("key") != null ? String.valueOf(body.get("key")) : null)) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Unauthorized: Invalid Admin Key"));
        }
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null) return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));

        Map<String, Object> verdict = geminiService.moderateListing(l.getTitle(), l.getDescription(), l.getPrice(), null, null);
        return ResponseEntity.ok(Map.of("success", true, "verdict", verdict));
    }

    @GetMapping("/reports")
    public ResponseEntity<?> reports(HttpServletRequest request) {
        if (!isAdmin(request, null)) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Unauthorized: Invalid Admin Key"));
        }
        List<Report> all = reportRepository.findAllByOrderByCreatedAtDesc();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "reports", all.stream().map(r -> Map.of(
                        "id", r.getId(),
                        "listing_id", r.getListing().getId(),
                        "listing_title", r.getListing().getTitle(),
                        "reason", r.getReason(),
                        "details", r.getDetails() != null ? r.getDetails() : "",
                        "status", r.getStatus(),
                        "created_at", r.getCreatedAt().toString()
                )).toList()
        ));
    }
}
