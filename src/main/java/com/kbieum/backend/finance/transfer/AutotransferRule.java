package com.kbieum.backend.finance.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "autotransfer_rule")
@Getter
public class AutotransferRule {
    @Id @Column(name = "rule_id", columnDefinition = "text")
    private String ruleId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Column(name = "target_org", nullable = false, columnDefinition = "text")
    private String targetOrganization;
    @Column(name = "amount", nullable = false)
    private BigDecimal amount;
    @Column(name = "cycle", nullable = false, columnDefinition = "text")
    private String cycle;
    @Column(name = "status", nullable = false, columnDefinition = "text")
    private String status;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AutotransferRule() {}
}
