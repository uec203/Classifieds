package com.remart.service;

import com.remart.model.PhoneOtp;
import com.remart.model.Session;
import com.remart.model.User;
import com.remart.repository.PhoneOtpRepository;
import com.remart.repository.SessionRepository;
import com.remart.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    public static final String SESSION_COOKIE = "rh_session";
    private static final long SESSION_TTL_SECONDS = 30L * 24 * 60 * 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final PhoneOtpRepository phoneOtpRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    public AuthService(UserRepository userRepository,
                       SessionRepository sessionRepository,
                       PhoneOtpRepository phoneOtpRepository) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.phoneOtpRepository = phoneOtpRepository;
    }

    public String cleanIndianPhone(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().replaceAll("^(\\+91|91|0)", "").replaceAll("[^0-9]", "");
        return cleaned;
    }

    public boolean isValidIndianPhone(String phone) {
        return phone != null && phone.matches("^[6-9]\\d{9}$");
    }

    public String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public User getUserFromRequest(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null || token.isBlank()) return null;
        long nowSec = Instant.now().getEpochSecond();
        return sessionRepository.findByTokenAndExpiresAtGreaterThan(token, nowSec)
                .map(Session::getUser)
                .orElse(null);
    }

    public String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (SESSION_COOKIE.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue();
                }
            }
        }
        return null;
    }

    public Session createSession(User user, HttpServletRequest request, HttpServletResponse response) {
        Session session = new Session();
        session.setToken(UUID.randomUUID().toString() + "-" + UUID.randomUUID());
        session.setUser(user);
        session.setClientIp(getClientIp(request));
        session.setUserAgent(request.getHeader("User-Agent"));
        session.setExpiresAt(Instant.now().getEpochSecond() + SESSION_TTL_SECONDS);
        sessionRepository.save(session);

        Cookie cookie = new Cookie(SESSION_COOKIE, session.getToken());
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge((int) SESSION_TTL_SECONDS);
        response.addCookie(cookie);
        return session;
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String token = extractToken(request);
        if (token != null) {
            sessionRepository.deleteById(token);
        }
        Cookie cookie = new Cookie(SESSION_COOKIE, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    public String sendOtp(String rawPhone, HttpServletRequest request) {
        String phone = cleanIndianPhone(rawPhone);
        if (!isValidIndianPhone(phone)) {
            throw new IllegalArgumentException("Please enter a valid 10-digit Indian mobile number.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        PhoneOtp otp = new PhoneOtp();
        otp.setPhone(phone);
        otp.setOtpCode(code);
        otp.setClientIp(getClientIp(request));
        otp.setExpiresAt(Instant.now().getEpochSecond() + 600); // 10 minutes
        phoneOtpRepository.save(otp);
        return code;
    }

    public User verifyOtp(String rawPhone, String otpCode, String name, HttpServletRequest request) {
        String phone = cleanIndianPhone(rawPhone);
        if (!isValidIndianPhone(phone)) {
            throw new IllegalArgumentException("Invalid 10-digit Indian mobile number.");
        }
        Optional<PhoneOtp> latest = phoneOtpRepository.findTopByPhoneAndVerifiedFalseOrderByCreatedAtDesc(phone);
        if (latest.isEmpty()) {
            throw new IllegalArgumentException("No active OTP found for this number. Please request a new OTP.");
        }
        PhoneOtp otp = latest.get();
        if (otp.getExpiresAt() < Instant.now().getEpochSecond()) {
            throw new IllegalArgumentException("OTP has expired. Please request a new one.");
        }
        if (!otp.getOtpCode().equals(otpCode != null ? otpCode.trim() : "")) {
            throw new IllegalArgumentException("Invalid OTP code. Please check and try again.");
        }
        otp.setVerified(true);
        phoneOtpRepository.save(otp);

        User user = userRepository.findByPhone(phone).orElseGet(() -> {
            User u = new User();
            u.setId("phone_" + UUID.randomUUID());
            u.setAuthProvider("phone");
            u.setPhone(phone);
            u.setName(name != null && !name.isBlank() ? name.trim() : "Verified Seller");
            return u;
        });
        user.setPhoneVerified(true);
        user.setLastLoginIp(getClientIp(request));
        user.setLastLoginAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    @SuppressWarnings("unchecked")
    public User verifyGoogleCredential(String credential, HttpServletRequest request) {
        if (credential == null || credential.isBlank()) {
            throw new IllegalArgumentException("Google credential token is required.");
        }
        Map<String, Object> tokenInfo = restTemplate.getForObject(
                "https://oauth2.googleapis.com/tokeninfo?id_token=" + credential,
                Map.class
        );
        if (tokenInfo == null || tokenInfo.get("sub") == null) {
            throw new IllegalArgumentException("Google token verification failed.");
        }
        String googleId = String.valueOf(tokenInfo.get("sub"));
        String email = tokenInfo.get("email") != null ? String.valueOf(tokenInfo.get("email")) : null;
        String name = tokenInfo.get("name") != null ? String.valueOf(tokenInfo.get("name")) : "Google User";
        String picture = tokenInfo.get("picture") != null ? String.valueOf(tokenInfo.get("picture")) : null;

        User user = userRepository.findByGoogleId(googleId).orElseGet(() -> {
            User u = new User();
            u.setId("google_" + googleId);
            u.setAuthProvider("google");
            u.setGoogleId(googleId);
            return u;
        });
        user.setEmail(email);
        user.setName(name);
        user.setAvatarUrl(picture);
        user.setLastLoginIp(getClientIp(request));
        user.setLastLoginAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }
}
