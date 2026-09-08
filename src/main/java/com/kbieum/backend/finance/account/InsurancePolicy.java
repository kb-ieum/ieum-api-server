package com.kbieum.backend.finance.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;

@Entity
@Table(name = "insurance_policy")
@Getter
public class InsurancePolicy {
    @Id @Column(name = "policy_id", columnDefinition = "text")
    private String policyId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Column(name = "insurer_name", nullable = false, columnDefinition = "text")
    private String insurerName;
    @Column(name = "product_name", nullable = false, columnDefinition = "text")
    private String productName;
    @Column(name = "premium_amount", nullable = false)
    private BigDecimal premiumAmount;
    @Column(name = "payment_status", nullable = false, columnDefinition = "text")
    private String paymentStatus;
    @Column(name = "next_payment_date", nullable = false)
    private LocalDate nextPaymentDate;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InsurancePolicy() {}
}
