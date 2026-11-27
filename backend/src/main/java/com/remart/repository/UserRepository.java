package com.remart.repository;

import com.remart.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByGoogleId(String googleId);
    Optional<User> findByPhone(String phone);
    Optional<User> findByEmail(String email);
}
