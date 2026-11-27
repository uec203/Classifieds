package com.remart.repository;

import com.remart.model.PhoneOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PhoneOtpRepository extends JpaRepository<PhoneOtp, Long> {
    Optional<PhoneOtp> findTopByPhoneAndVerifiedFalseOrderByCreatedAtDesc(String phone);
}
