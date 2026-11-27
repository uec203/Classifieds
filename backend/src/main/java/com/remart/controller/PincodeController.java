package com.remart.controller;

import com.remart.service.PincodeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pincode")
public class PincodeController {

    private final PincodeService pincodeService;

    public PincodeController(PincodeService pincodeService) {
        this.pincodeService = pincodeService;
    }

    @GetMapping
    public ResponseEntity<?> lookup(@RequestParam(required = false) String q,
                                    @RequestParam(required = false) String code) {
        String query = code != null && !code.isBlank() ? code : q;
        List<PincodeService.PincodeInfo> matches = pincodeService.lookup(query);
        if (matches.isEmpty() && query != null && query.trim().matches("^\\d{6}$")) {
            Map<String, Object> inferred = pincodeService.inferStateFromPrefix(query.trim());
            if (inferred != null) {
                return ResponseEntity.ok(Map.of(
                        "success", true,
                        "results", List.of(Map.of(
                                "pincode", query.trim(),
                                "office_name", inferred.get("city"),
                                "district", inferred.get("city"),
                                "state", inferred.get("state"),
                                "latitude", inferred.get("lat"),
                                "longitude", inferred.get("lng")
                        ))
                ));
            }
        }
        List<Map<String, Object>> list = matches.stream().map(p -> Map.<String, Object>of(
                "pincode", p.pincode(),
                "office_name", p.officeName(),
                "district", p.district(),
                "state", p.state(),
                "latitude", p.latitude(),
                "longitude", p.longitude()
        )).toList();
        return ResponseEntity.ok(Map.of("success", true, "results", list));
    }
}
