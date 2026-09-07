package com.kbieum.backend.auth.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

/** 사용자 영속 엔티티. 다른 모듈은 엔티티 연관관계 없이 식별자 값으로만 참조한다. */
@Entity(name = "AuthUser")
@Table(name = "\"user\"")
@Getter
public class User {
    @Id
    @Column(name = "user_id", columnDefinition = "text")
    private String userId;

    @Column(name = "phone_number", nullable = false, columnDefinition = "text")
    private String phoneNumber;

    @Column(name = "name", columnDefinition = "text")
    private String name;

    @Column(name = "signup_at", nullable = false)
    private Instant signupAt;

    @Column(name = "representative_account_id", columnDefinition = "text")
    private String representativeAccountId;

    @Column(name = "home_address_id", columnDefinition = "text")
    private String homeAddressId;

    protected User() {
    }

    public User(String userId, String phoneNumber, String name, Instant signupAt, String homeAddressId) {
        this.userId = userId;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.signupAt = signupAt;
        this.homeAddressId = homeAddressId;
    }

    public void changeRepresentativeAccount(String accountId) {
        this.representativeAccountId = accountId;
    }

    public void changeHomeAddress(String addressId) {
        this.homeAddressId = addressId;
    }
}
