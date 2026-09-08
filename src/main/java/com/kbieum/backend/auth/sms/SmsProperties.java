package com.kbieum.backend.auth.sms;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.sms.*} — ieum-spec/shared/07-constants.md 6·7절. 값을 고칠 때 코드를 열지 않는다.
 *
 * @param senderNumber   SOLAPI에 사전 등록된 발신번호. 등록 안 돼 있으면 발송 자체가 실패한다.
 * @param apiKey         SOLAPI API key.
 * @param apiSecret      SOLAPI API secret.
 * @param codeTtl        인증번호 유효시간(3분).
 * @param resendAfterSec 재발송 대기(30초) — 양쪽(클라이언트 UI + 서버 검증)에서 지킨다.
 * @param timeout        SOLAPI 발송 타임아웃(5초). 초과 시 재시도 없이 즉시 실패로 안내한다.
 * @param bypassCode     ★ local·demo 프로파일 전용 고정 코드. 비어 있으면(운영) 완전히 꺼진다 —
 *                       이 값이 곧 프로파일 게이트라 별도 {@code @Profile} 분기를 두지 않는다.
 */
@ConfigurationProperties("app.sms")
public record SmsProperties(
        String senderNumber,
        String apiKey,
        String apiSecret,
        Duration codeTtl,
        int resendAfterSec,
        Duration timeout,
        String bypassCode
) {

    boolean bypassActive() {
        return bypassCode != null && !bypassCode.isBlank();
    }
}
