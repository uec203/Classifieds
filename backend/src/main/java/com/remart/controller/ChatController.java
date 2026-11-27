package com.remart.controller;

import com.remart.model.Conversation;
import com.remart.model.Listing;
import com.remart.model.Message;
import com.remart.model.User;
import com.remart.repository.ConversationRepository;
import com.remart.repository.ListingRepository;
import com.remart.repository.MessageRepository;
import com.remart.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ListingRepository listingRepository;
    private final AuthService authService;

    public ChatController(ConversationRepository conversationRepository,
                          MessageRepository messageRepository,
                          ListingRepository listingRepository,
                          AuthService authService) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.listingRepository = listingRepository;
        this.authService = authService;
    }

    @GetMapping("/inbox")
    public ResponseEntity<?> inbox(HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Login required."));
        }
        List<Conversation> list = conversationRepository.findByBuyerIdOrSellerIdOrderByUpdatedAtDesc(user.getId(), user.getId());
        List<Map<String, Object>> result = list.stream().map(c -> {
            long unread = messageRepository.countByConversationIdAndSenderIdNotAndIsReadFalse(c.getId(), user.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("listing_id", c.getListing().getId());
            m.put("listing_title", c.getListing().getTitle());
            m.put("listing_image", c.getListing().getImageUrl());
            m.put("listing_price", c.getListing().getPrice());
            m.put("buyer_id", c.getBuyer().getId());
            m.put("buyer_name", c.getBuyer().getName());
            m.put("seller_id", c.getSeller().getId());
            m.put("seller_name", c.getSeller().getName());
            m.put("last_message", c.getLastMessage());
            m.put("buyer_area", c.getBuyerArea());
            m.put("unread_count", unread);
            m.put("updated_at", c.getUpdatedAt().toString());
            return m;
        }).toList();
        return ResponseEntity.ok(Map.of("success", true, "conversations", result));
    }

    @PostMapping("/start")
    public ResponseEntity<?> startChat(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        User buyer = authService.getUserFromRequest(request);
        if (buyer == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Sign in to chat with the seller."));
        }
        Long listingId = Long.valueOf(String.valueOf(body.get("listing_id")));
        Listing l = listingRepository.findById(listingId).orElse(null);
        if (l == null || l.getUser() == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Listing or seller account unavailable for chat."));
        }
        if (l.getUser().getId().equals(buyer.getId())) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "You cannot chat with yourself on your own listing."));
        }

        Conversation conv = conversationRepository.findByListingIdAndBuyerId(listingId, buyer.getId()).orElseGet(() -> {
            Conversation c = new Conversation();
            c.setId(UUID.randomUUID().toString());
            c.setListing(l);
            c.setBuyer(buyer);
            c.setSeller(l.getUser());
            if (body.get("buyer_lat") instanceof Number n1) c.setBuyerLat(n1.doubleValue());
            if (body.get("buyer_lng") instanceof Number n2) c.setBuyerLng(n2.doubleValue());
            if (body.get("buyer_area") != null) c.setBuyerArea(String.valueOf(body.get("buyer_area")));
            return conversationRepository.save(c);
        });
        return ResponseEntity.ok(Map.of("success", true, "conversation_id", conv.getId()));
    }

    @GetMapping("/messages")
    public ResponseEntity<?> getMessages(@RequestParam String conversation_id, HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Login required."));
        }
        Conversation conv = conversationRepository.findById(conversation_id).orElse(null);
        if (conv == null || (!conv.getBuyer().getId().equals(user.getId()) && !conv.getSeller().getId().equals(user.getId()))) {
            return ResponseEntity.status(403).body(Map.of("success", false, "error", "Access denied."));
        }
        List<Message> msgs = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversation_id);
        for (Message m : msgs) {
            if (!m.getSender().getId().equals(user.getId()) && !m.isRead()) {
                m.setRead(true);
                messageRepository.save(m);
            }
        }
        List<Map<String, Object>> out = msgs.stream().map(m -> Map.<String, Object>of(
                "id", m.getId(),
                "sender_id", m.getSender().getId(),
                "sender_name", m.getSender().getName() != null ? m.getSender().getName() : "User",
                "text", m.getText(),
                "created_at", m.getCreatedAt().toString()
        )).toList();
        return ResponseEntity.ok(Map.of("success", true, "messages", out));
    }

    @PostMapping("/messages")
    public ResponseEntity<?> sendMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        User user = authService.getUserFromRequest(request);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "error", "Login required."));
        }
        String convId = String.valueOf(body.get("conversation_id"));
        String text = String.valueOf(body.getOrDefault("text", "")).trim();
        if (text.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Message cannot be empty."));
        }
        Conversation conv = conversationRepository.findById(convId).orElse(null);
        if (conv == null || (!conv.getBuyer().getId().equals(user.getId()) && !conv.getSeller().getId().equals(user.getId()))) {
            return ResponseEntity.status(403).body(Map.of("success", false, "error", "Access denied."));
        }

        Message msg = new Message();
        msg.setConversation(conv);
        msg.setSender(user);
        msg.setText(text);
        msg.setClientIp(authService.getClientIp(request));
        messageRepository.save(msg);

        conv.setLastMessage(text);
        conv.setUpdatedAt(Instant.now());
        conversationRepository.save(conv);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", Map.of(
                        "id", msg.getId(),
                        "sender_id", user.getId(),
                        "sender_name", user.getName() != null ? user.getName() : "User",
                        "text", msg.getText(),
                        "created_at", msg.getCreatedAt().toString()
                )
        ));
    }
}
