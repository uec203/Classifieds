package com.remart.repository;

import com.remart.model.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, String> {
    List<Conversation> findByBuyerIdOrSellerIdOrderByUpdatedAtDesc(String buyerId, String sellerId);
    Optional<Conversation> findByListingIdAndBuyerId(Long listingId, String buyerId);
}
