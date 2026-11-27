package com.remart.repository;

import com.remart.model.Listing;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ListingRepository extends JpaRepository<Listing, Long> {
    List<Listing> findByStatusAndIsDeletedFalseOrderByCreatedAtDesc(String status);
    List<Listing> findByIsDeletedFalseOrderByCreatedAtDesc();
    List<Listing> findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(String userId);
    long countByUserIdAndIsDeletedFalse(String userId);
    long countByContactPhoneAndIsDeletedFalse(String contactPhone);
    List<Listing> findByCategoryAndIdNotAndStatusAndIsDeletedFalseOrderByCreatedAtDesc(String category, Long id, String status);
}
