package com.remart.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.remart.model.Listing;
import com.remart.model.PhoneView;
import com.remart.model.Report;
import com.remart.model.User;
import com.remart.repository.ListingRepository;
import com.remart.repository.PhoneViewRepository;
import com.remart.repository.ReportRepository;
import com.remart.service.AuthService;
import com.remart.service.GeminiService;
import com.remart.service.PincodeService;
import com.remart.service.StorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
public class ListingController {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ListingRepository listingRepository;
    private final ReportRepository reportRepository;
    private final PhoneViewRepository phoneViewRepository;
    private final AuthService authService;
    private final PincodeService pincodeService;
    private final StorageService storageService;
    private final GeminiService geminiService;
    private final String adminSecret;
    private final boolean moderationRequired;

    public ListingController(
            ListingRepository listingRepository,
            ReportRepository reportRepository,
            PhoneViewRepository phoneViewRepository,
            AuthService authService,
            PincodeService pincodeService,
            StorageService storageService,
            GeminiService geminiService,
            @Value("${remart.admin-key:poco-admin-2026}") String adminSecret,
            @Value("${remart.moderation-required:false}") boolean moderationRequired) {
        this.listingRepository = listingRepository;
        this.reportRepository = reportRepository;
        this.phoneViewRepository = phoneViewRepository;
        this.authService = authService;
        this.pincodeService = pincodeService;
        this.storageService = storageService;
        this.geminiService = geminiService;
        this.adminSecret = adminSecret;
        this.moderationRequired = moderationRequired;
    }

    @GetMapping("/api/listings")
    public ResponseEntity<?> getListings(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String cat,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String pincode,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double km) {

        List<Listing> all = listingRepository.findByStatusAndIsDeletedFalseOrderByCreatedAtDesc("APPROVED");

        Double originLat = lat;
        Double originLng = lng;
        if ((originLat == null || originLng == null) && pincode != null && !pincode.isBlank()) {
            var pin = pincodeService.findExact(pincode);
            if (pin != null) {
                originLat = pin.latitude();
                originLng = pin.longitude();
            }
        }

        List<Listing> baseFiltered = new ArrayList<>();
        Map<Long, Double> distMap = new HashMap<>();
        for (Listing l : all) {
            if (cat != null && !cat.isBlank() && !cat.equalsIgnoreCase("All")) {
                if (l.getCategory() == null || !l.getCategory().equalsIgnoreCase(cat.trim())) continue;
            }
            if (state != null && !state.isBlank() && !state.equalsIgnoreCase("All India")) {
                if (!l.getState().equalsIgnoreCase(state.trim())) continue;
            }
            if (city != null && !city.isBlank()) {
                if (!l.getCity().toLowerCase().contains(city.trim().toLowerCase())) continue;
            }
            if (minPrice != null && l.getPrice() < minPrice) continue;
            if (maxPrice != null && l.getPrice() > maxPrice) continue;

            Double distKm = null;
            if (originLat != null && originLng != null) {
                Double tLat = l.getDetectedLat() != null ? l.getDetectedLat() : l.getLatitude();
                Double tLng = l.getDetectedLng() != null ? l.getDetectedLng() : l.getLongitude();
                if (tLat != null && tLng != null) {
                    distKm = pincodeService.calculateDistanceKm(originLat, originLng, tLat, tLng);
                    if (km != null && km > 0 && distKm > km) continue;
                }
            }
            baseFiltered.add(l);
            if (distKm != null) distMap.put(l.getId(), distKm);
        }

        if (q == null || q.isBlank()) {
            List<Map<String, Object>> results = new ArrayList<>();
            for (Listing l : baseFiltered) {
                results.add(toListingMap(l, distMap.get(l.getId())));
            }
            return ResponseEntity.ok(Map.of("success", true, "listings", results));
        }

        // Database token matching
        String[] tokens = q.trim().toLowerCase().split("\\s+");
        List<Listing> dbMatches = new ArrayList<>();
        for (Listing l : baseFiltered) {
            String text = (
                    Objects.toString(l.getTitle(), "") + " " +
                    Objects.toString(l.getDescription(), "") + " " +
                    Objects.toString(l.getCategory(), "") + " " +
                    Objects.toString(l.getCity(), "") + " " +
                    Objects.toString(l.getState(), "") + " " +
                    Objects.toString(l.getPincode(), "")
            ).toLowerCase();
            boolean matchesAll = true;
            for (String token : tokens) {
                if (!text.contains(token)) {
                    matchesAll = false;
                    break;
                }
            }
            if (matchesAll) dbMatches.add(l);
        }

        // AI smart search over baseFiltered catalog (capped at 50 items for prompt size)
        List<Map<String, Object>> catalog = new ArrayList<>();
        Map<Long, Listing> byId = new LinkedHashMap<>();
        for (Listing l : baseFiltered) {
            byId.put(l.getId(), l);
            if (catalog.size() < 50) {
                catalog.add(Map.of(
                        "id", l.getId(),
                        "title", Objects.toString(l.getTitle(), ""),
                        "category", Objects.toString(l.getCategory(), ""),
                        "price", l.getPrice() != null ? l.getPrice() : 0,
                        "city", Objects.toString(l.getCity(), ""),
                        "state", Objects.toString(l.getState(), "")
                ));
            }
        }

        Map<String, Object> aiResp = geminiService.smartSearch(q.trim(), catalog);
        boolean aiOk = Boolean.TRUE.equals(aiResp.get("success"));
        List<Map<String, Object>> merged = new ArrayList<>();
        Set<Long> seen = new HashSet<>();

        if (aiOk && aiResp.get("data") instanceof Map<?, ?> data) {
            Object rawIds = data.get("matched_ids");
            if (rawIds instanceof List<?> idList) {
                for (Object item : idList) {
                    if (item instanceof Number num) {
                        Long id = num.longValue();
                        Listing match = byId.get(id);
                        if (match != null && seen.add(id)) {
                            Map<String, Object> m = toListingMap(match, distMap.get(id));
                            m.put("ai_matched", true);
                            merged.add(m);
                        }
                    }
                }
            }
        }

        for (Listing l : dbMatches) {
            if (seen.add(l.getId())) {
                merged.add(toListingMap(l, distMap.get(l.getId())));
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("listings", merged);
        body.put("ai_status", aiOk ? "OK" : "ERROR");
        if (aiOk) {
            body.put("ai_engine", aiResp.get("engine"));
            if (aiResp.get("data") instanceof Map<?, ?> data && data.get("explanation") != null) {
                body.put("ai_summary", String.valueOf(data.get("explanation")));
            }
        } else {
            body.put("ai_error", Objects.toString(aiResp.get("message"), "AI search unavailable."));
        }
        return ResponseEntity.ok(body);
    }

    @GetMapping("/api/listings/{id}")
    public ResponseEntity<?> getListingDetail(@PathVariable Long id, HttpServletRequest request) {
        Optional<Listing> opt = listingRepository.findById(id);
        if (opt.isEmpty() || opt.get().isDeleted() || "DELETED".equals(opt.get().getStatus())) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));
        }
        Listing l = opt.get();
        User currentUser = authService.getUserFromRequest(request);
        boolean isOwner = isOwner(l, currentUser);
        long phoneViews = phoneViewRepository.countByListingId(l.getId());

        List<Listing> related = l.getCategory() != null
                ? listingRepository.findByCategoryAndIdNotAndStatusAndIsDeletedFalseOrderByCreatedAtDesc(l.getCategory(), l.getId(), "APPROVED")
                : List.of();

        Map<String, Object> data = toListingMap(l, null);
        data.put("is_owner", isOwner);
        data.put("phone_views_count", phoneViews);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "listing", data,
                "related", related.stream().limit(8).map(r -> toListingMap(r, null)).toList()
        ));
    }

    @GetMapping("/api/my-ads")
    public ResponseEntity<?> myAds(HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Login required."));
        }
        List<Listing> mine = listingRepository.findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(user.getId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "listings", mine.stream().map(l -> toListingMap(l, null)).toList()
        ));
    }

    @GetMapping("/api/check-quota")
    public ResponseEntity<?> checkQuota(@RequestParam(required = false) String phone, HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user != null) {
            long used = listingRepository.countByUserIdAndIsDeletedFalse(user.getId());
            int max = 15;
            return ResponseEntity.ok(Map.of("success", true, "is_guest", false, "used", used, "max", max, "remaining", Math.max(0, max - used)));
        }
        String cleanPhone = authService.cleanIndianPhone(phone);
        long used = !cleanPhone.isEmpty() ? listingRepository.countByContactPhoneAndIsDeletedFalse(cleanPhone) : 0;
        int max = 2;
        return ResponseEntity.ok(Map.of("success", true, "is_guest", true, "used", used, "max", max, "remaining", Math.max(0, max - used)));
    }

    @PostMapping("/api/submit-listing")
    public ResponseEntity<?> submitListing(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Double price,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String pincode,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String contact_phone,
            @RequestParam(required = false) String hide_phone,
            @RequestParam(required = false) Double detected_lat,
            @RequestParam(required = false) Double detected_lng,
            @RequestParam(required = false) String detected_location,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            HttpServletRequest request) {

        if (title == null || title.trim().length() < 3) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Title must be at least 3 characters."));
        }
        if (description == null || description.trim().length() < 10) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Description must be at least 10 characters."));
        }
        if (price == null || price < 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Valid price is required."));
        }
        if ("Pets".equalsIgnoreCase(category)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Sale of live animals/pets is prohibited."));
        }

        String pin = pincode != null ? pincode.trim() : "";
        if (!pin.matches("^\\d{6}$")) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "A valid 6-digit Indian Postal Pincode is required."));
        }

        String resolvedState = (state != null && !state.isBlank()) ? state.trim() : "";
        String resolvedCity = (city != null && !city.isBlank()) ? city.trim() : "";
        if (resolvedState.isEmpty() || resolvedCity.isEmpty()) {
            var pinInfo = pincodeService.findExact(pin);
            if (pinInfo != null) {
                resolvedState = pinInfo.state();
                resolvedCity = pinInfo.district();
            } else {
                var inferred = pincodeService.inferStateFromPrefix(pin);
                resolvedState = String.valueOf(inferred.get("state"));
                resolvedCity = String.valueOf(inferred.get("city"));
            }
        }

        User sessionUser = authService.getUserFromRequest(request);
        String cleanPhone = authService.cleanIndianPhone(contact_phone);
        if (cleanPhone.isEmpty() && sessionUser != null && sessionUser.getPhone() != null) {
            cleanPhone = authService.cleanIndianPhone(sessionUser.getPhone());
        }
        if (!authService.isValidIndianPhone(cleanPhone)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "A valid 10-digit Indian mobile number is required."));
        }

        // Handle uploaded images
        List<String> savedUrls = new ArrayList<>();
        byte[] firstImageBytes = null;
        String firstImageMime = "image/jpeg";
        if (images != null) {
            for (MultipartFile file : images) {
                if (file != null && !file.isEmpty()) {
                    try {
                        if (firstImageBytes == null) {
                            firstImageBytes = file.getBytes();
                            firstImageMime = file.getContentType();
                        }
                        savedUrls.add(storageService.saveFile(file));
                    } catch (Exception e) {
                        return ResponseEntity.internalServerError().body(Map.of("success", false, "error", "Failed to save image: " + e.getMessage()));
                    }
                }
            }
        }

        String status = "APPROVED";
        String modReason = null;
        Double modConf = null;

        Map<String, Object> mod = geminiService.moderateListing(title.trim(), description.trim(), price, firstImageBytes, firstImageMime);
        String modStatus = String.valueOf(mod.getOrDefault("status", "APPROVED"));
        if ("REJECTED".equalsIgnoreCase(modStatus)) {
            status = "REJECTED";
        } else if ("FLAGGED".equalsIgnoreCase(modStatus) || moderationRequired) {
            status = "PENDING";
        }
        Object reasonsObj = mod.get("reasons");
        if (reasonsObj instanceof List<?> list && !list.isEmpty()) {
            modReason = String.join(" | ", list.stream().map(String::valueOf).toList());
        }
        if (mod.get("confidence_score") instanceof Number num) {
            modConf = num.doubleValue();
        }

        Listing l = new Listing();
        l.setUser(sessionUser);
        l.setContactPhone(cleanPhone);
        l.setTitle(title.trim());
        l.setDescription(description.trim());
        l.setPrice(price);
        l.setCategory(category != null ? category.trim() : "Other");
        l.setState(resolvedState);
        l.setCity(resolvedCity);
        l.setPincode(pin);
        l.setArea(area != null ? area.trim() : resolvedCity);
        l.setDetectedLat(detected_lat);
        l.setDetectedLng(detected_lng);
        l.setDetectedLocation(detected_location != null ? detected_location : (resolvedCity + ", " + resolvedState));
        var pinInfo = pincodeService.findExact(pin);
        if (pinInfo != null) {
            l.setLatitude(pinInfo.latitude());
            l.setLongitude(pinInfo.longitude());
        } else {
            l.setLatitude(detected_lat);
            l.setLongitude(detected_lng);
        }

        l.setHidePhone("1".equals(hide_phone) || "true".equalsIgnoreCase(hide_phone));
        l.setClientIp(authService.getClientIp(request));
        l.setStatus(status);
        l.setModerationReason(modReason);
        l.setModerationConfidence(modConf);

        if (!savedUrls.isEmpty()) {
            l.setImageUrl(savedUrls.get(0));
            try {
                l.setImageUrls(MAPPER.writeValueAsString(savedUrls));
            } catch (Exception ignored) {}
        }

        Listing saved = listingRepository.save(l);

        boolean isVerified = sessionUser != null && (sessionUser.getGoogleId() != null || sessionUser.isPhoneVerified());
        String msg = "APPROVED".equals(status)
                ? (isVerified ? "Listing published! Verified account: Permanent active." : "Listing published! Guest ad: Auto-deleted in 10 days.")
                : ("REJECTED".equals(status) ? "Listing rejected by automated safety moderation." : "Listing submitted for moderation review.");

        return ResponseEntity.ok(Map.of(
                "success", true,
                "status", status,
                "message", msg,
                "listing", toListingMap(saved, null)
        ));
    }

    @PostMapping("/api/listings/edit")
    public ResponseEntity<?> editListing(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Authentication required."));
        }
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null || l.isDeleted()) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));
        }
        if (!isOwner(l, user)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "error", "Not authorized to edit this listing."));
        }
        if (l.getEditCount() >= 3) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Maximum 3 edits reached for this listing."));
        }
        if (body.get("title") != null) l.setTitle(String.valueOf(body.get("title")).trim());
        if (body.get("description") != null) l.setDescription(String.valueOf(body.get("description")).trim());
        if (body.get("price") != null) l.setPrice(Double.valueOf(String.valueOf(body.get("price"))));
        l.setEditCount(l.getEditCount() + 1);
        l.setUpdatedAt(Instant.now());
        listingRepository.save(l);
        return ResponseEntity.ok(Map.of("success", true, "listing", toListingMap(l, null)));
    }

    @PostMapping("/api/listings/delete")
    public ResponseEntity<?> deleteListing(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        String authKey = request.getHeader("x-admin-key");
        boolean isAdmin = authKey != null && authKey.equals(adminSecret);

        Long id = Long.valueOf(String.valueOf(body.get("id")));
        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));
        }
        if (!isAdmin && !isOwner(l, user)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "error", "Not authorized to delete this listing."));
        }
        l.setDeleted(true);
        l.setStatus("DELETED");
        l.setUpdatedAt(Instant.now());
        listingRepository.save(l);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/api/listings/reveal-phone")
    public ResponseEntity<?> revealPhone(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Long id = Long.valueOf(String.valueOf(body.get("listing_id")));
        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null || l.isDeleted()) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));
        }
        if (l.isHidePhone()) {
            return ResponseEntity.status(403).body(Map.of("success", false, "error", "Seller has enabled Chat Only mode."));
        }
        User viewer = authService.getUserFromRequest(request);
        PhoneView pv = new PhoneView();
        pv.setListing(l);
        pv.setSellerId(l.getUser() != null ? l.getUser().getId() : null);
        pv.setViewerUserId(viewer != null ? viewer.getId() : "guest_" + authService.getClientIp(request));
        pv.setViewerName(viewer != null ? viewer.getName() : "Guest Buyer");
        pv.setViewerPhone(viewer != null ? viewer.getPhone() : null);
        pv.setClientIp(authService.getClientIp(request));
        phoneViewRepository.save(pv);

        return ResponseEntity.ok(Map.of("success", true, "phone", l.getContactPhone() != null ? l.getContactPhone() : ""));
    }

    @PostMapping("/api/listings/report")
    public ResponseEntity<?> reportListing(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Long id = Long.valueOf(String.valueOf(body.get("listing_id")));
        Listing l = listingRepository.findById(id).orElse(null);
        if (l == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", "Listing not found."));
        }
        User reporter = authService.getUserFromRequest(request);
        Report r = new Report();
        r.setListing(l);
        r.setReporterUserId(reporter != null ? reporter.getId() : null);
        r.setReason(String.valueOf(body.getOrDefault("reason", "Spam or Fraud")));
        r.setDetails(body.get("details") != null ? String.valueOf(body.get("details")) : null);
        r.setClientIp(authService.getClientIp(request));
        reportRepository.save(r);
        return ResponseEntity.ok(Map.of("success", true, "message", "Report submitted successfully."));
    }

    private boolean isOwner(Listing l, User user) {
        if (user == null) return false;
        if (l.getUser() != null && l.getUser().getId().equals(user.getId())) return true;
        if (l.getContactPhone() != null && user.getPhone() != null && l.getContactPhone().equals(user.getPhone())) return true;
        return false;
    }

    public static Map<String, Object> toListingMap(Listing l, Double distKm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", l.getId());
        m.put("user_id", l.getUser() != null ? l.getUser().getId() : null);
        m.put("seller_name", l.getUser() != null ? l.getUser().getName() : "Verified Seller");
        m.put("seller_google_id", l.getUser() != null ? l.getUser().getGoogleId() : null);
        m.put("seller_verified", l.getUser() != null && (l.getUser().isPhoneVerified() || l.getUser().getGoogleId() != null));
        m.put("title", l.getTitle());
        m.put("description", l.getDescription());
        m.put("price", l.getPrice());
        m.put("category", l.getCategory());
        m.put("state", l.getState());
        m.put("city", l.getCity());
        m.put("pincode", l.getPincode());
        m.put("area", l.getArea());
        m.put("latitude", l.getLatitude());
        m.put("longitude", l.getLongitude());
        m.put("detected_location", l.getDetectedLocation());
        m.put("image_url", l.getImageUrl());
        m.put("image_urls", l.getImageUrls());
        m.put("hide_phone", l.isHidePhone());
        m.put("status", l.getStatus());
        m.put("moderation_reason", l.getModerationReason());
        m.put("edit_count", l.getEditCount());
        m.put("created_at", l.getCreatedAt().toString());
        if (distKm != null) m.put("distKm", distKm);

        boolean permanent = l.getUser() != null && (l.getUser().getGoogleId() != null || l.getUser().isPhoneVerified());
        m.put("is_permanent", permanent);
        if (!permanent) {
            long daysLeft = Math.max(0, 10 - ChronoUnit.DAYS.between(l.getCreatedAt(), Instant.now()));
            m.put("remaining_days", daysLeft);
        }
        return m;
    }
}
