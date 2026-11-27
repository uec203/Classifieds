package com.remart.repository;

import com.remart.model.Session;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SessionRepository extends JpaRepository<Session, String> {
    Optional<Session> findByTokenAndExpiresAtGreaterThan(String token, long nowSeconds);
}
