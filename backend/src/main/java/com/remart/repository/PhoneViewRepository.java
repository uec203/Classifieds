package com.remart.repository;

import com.remart.model.PhoneView;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PhoneViewRepository extends JpaRepository<PhoneView, Long> {
    long countByListingId(Long listingId);
    boolean existsByListingIdAndViewerUserId(Long listingId, String viewerUserId);
    List<PhoneView> findTop5ByListingIdOrderByCreatedAtDesc(Long listingId);
}
