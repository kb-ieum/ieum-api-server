package com.kbieum.backend.auth.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

/** User persistence; external modules are referenced by ID only. */
@Entity(name = "AuthUser")
@Table(name = "\"user\"")
@Getter
public class User {
    @Id
    @Column(name = "user_id", columnDefinition = "text")
    private String userId;

    @Column(name = "phone_number", nullable = false, columnDefinition = "text")
    private String phoneNumber;

    @Column(name = "signup_at", nullable = false)
    private Instant signupAt;

    @Column(name = "representative_account_id", columnDefinition = "text")
    private String representativeAccountId;

    @Column(name = "home_address_id", columnDefinition = "text")
    private String homeAddressId;

    protected User() {
    }

    public User(String userId, String phoneNumber, Instant signupAt) {
        this.userId = userId;
        this.phoneNumber = phoneNumber;
        this.signupAt = signupAt;
    }

    public void changeRepresentativeAccount(String accountId) {
        this.representativeAccountId = accountId;
    }

    public void changeHomeAddress(String addressId) {
        this.homeAddressId = addressId;
    }
}
