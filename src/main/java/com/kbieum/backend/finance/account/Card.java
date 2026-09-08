package com.kbieum.backend.finance.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "card")
@Getter
public class Card {
    @Id @Column(name = "card_id", columnDefinition = "text")
    private String cardId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Column(name = "card_company", nullable = false, columnDefinition = "text")
    private String cardCompany;
    @Column(name = "card_name", nullable = false, columnDefinition = "text")
    private String cardName;
    @Column(name = "card_number_masked", nullable = false, columnDefinition = "text")
    private String cardNumberMasked;
    @Column(name = "payment_due_day", nullable = false)
    private int paymentDueDay;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Card() {}
}
