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
 * <p>가입·로그인 같은 후속 요청은 {@link #consume(String)}으로 ticket을 한 번만 사용한다.
 */
@Component
public class TicketStore {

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

    /**
     * ticket을 조회와 동시에 제거한다. 동시 요청이 와도 {@link ConcurrentHashMap#remove(Object)}에서
     * 하나만 값을 얻으므로 같은 ticket으로 가입을 두 번 수행할 수 없다.
     *
     * @return 만료 전이면 발급 당시의 전화번호·목적, 없거나 이미 소비됐거나 만료됐으면 empty
     */
    public Optional<Entry> consume(String ticket) {
        if (ticket == null) {
            return Optional.empty();
        }
        Entry entry = tickets.remove(ticket);
        if (entry == null || !clock.instant().isBefore(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    Duration ticketTtl() {
        return ticketTtl;
    }

    public record Entry(String phoneNumber, OtpPurpose purpose, Instant expiresAt) {
    }
}
