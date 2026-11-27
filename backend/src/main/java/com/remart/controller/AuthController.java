package com.remart.controller;

import com.remart.model.Session;
import com.remart.model.User;
import com.remart.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "user", Map.of()));
        }
        return ResponseEntity.ok(Map.of("authenticated", true, "user", toUserMap(user)));
    }

    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(@RequestBody Map<String, String> body, HttpServletRequest request) {
        try {
            String phone = body.get("phone");
            String code = authService.sendOtp(phone, request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "OTP sent successfully.",
                    "demoOtp", code
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", e.getMessage()));
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@RequestBody Map<String, String> body,
                                       HttpServletRequest request,
                                       HttpServletResponse response) {
        try {
            User user = authService.verifyOtp(body.get("phone"), body.get("otp"), body.get("name"), request);
            Session session = authService.createSession(user, request, response);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "token", session.getToken(),
                    "user", toUserMap(user)
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", e.getMessage()));
        }
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@RequestBody Map<String, String> body,
                                         HttpServletRequest request,
                                         HttpServletResponse response) {
        try {
            User user = authService.verifyGoogleCredential(body.get("credential"), request);
            Session session = authService.createSession(user, request, response);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "token", session.getToken(),
                    "user", toUserMap(user)
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", e.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(request, response);
        return ResponseEntity.ok(Map.of("success", true));
    }

    public static Map<String, Object> toUserMap(User u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("auth_provider", u.getAuthProvider());
        m.put("google_id", u.getGoogleId());
        m.put("email", u.getEmail());
        m.put("name", u.getName());
        m.put("avatar_url", u.getAvatarUrl());
        m.put("phone", u.getPhone());
        m.put("phone_verified", u.isPhoneVerified());
        return m;
    }
}
