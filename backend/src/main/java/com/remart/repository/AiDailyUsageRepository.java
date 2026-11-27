package com.remart.repository;

import com.remart.model.AiDailyUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AiDailyUsageRepository extends JpaRepository<AiDailyUsage, Long> {
    Optional<AiDailyUsage> findByIdentifierAndUsageDate(String identifier, String usageDate);
}
