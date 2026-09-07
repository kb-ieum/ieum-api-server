package com.kbieum.backend.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRepository extends JpaRepository<User, String> {
    // No single-result assumption until phone-number uniqueness is agreed.
    List<User> findAllByPhoneNumber(String phoneNumber);
}
