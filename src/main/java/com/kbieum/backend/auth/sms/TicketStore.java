package com.kbieum.backend.auth.sms;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * SMS 검증 성공 → {@code ticket} 발급. 별개 요청인 가입/로그인이 "이 번호는 방금
 * 확인됐다"를 이어받을 수 있게 한다(docs/backend/05-auth.md 6-1절). 소유 테이블 없음 —
 * OTP와 마찬가지로 인메모리다.
 *
 * <p>이 이슈(SMS 발급·검증)는 발급까지만 담당한다. 가입/로그인 이슈가 {@link #find}로
 * 전화번호·목적을 재검증하고 소비(단발성 처리)하는 방식을 정한다 — 여기서 미리 정하지 않는다.
 */
@Component
class TicketStore {

    private final Map<String, Entry> tickets = new ConcurrentHashMap<>();
    private final Duration ticketTtl;
    private final Clock clock;

    TicketStore(TicketProperties properties, Clock clock) {
        this.ticketTtl = properties.ticketTtl();
        this.clock = clock;
    }

    /** @return 새로 발급한 ticket 문자열({@code tk_...}). */
    String issue(String phoneNumber, OtpPurpose purpose) {
        String ticket = "tk_" + UUID.randomUUID().toString().replace("-", "");
        tickets.put(ticket, new Entry(phoneNumber, purpose, clock.instant().plus(ticketTtl)));
        return ticket;
    }

    /** @return 만료 전이면 발급 당시의 전화번호·목적, 없거나 만료됐으면 empty. */
    Optional<Entry> find(String ticket) {
        Entry entry = tickets.get(ticket);
        if (entry == null || clock.instant().isAfter(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    Duration ticketTtl() {
        return ticketTtl;
    }

    record Entry(String phoneNumber, OtpPurpose purpose, Instant expiresAt) {
    }
}
