package com.kbieum.backend.auth.sms;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.extern.slf4j.Slf4j;
import net.nurigo.sdk.message.model.Message;
import net.nurigo.sdk.message.service.DefaultMessageService;
import org.springframework.stereotype.Component;

/**
 * SOLAPI 동기 발송 — {@code messageService.send(...)}만 안다(docs/backend/05-auth.md 6절).
 * OTP 생성·보관·검증은 이 클래스의 책임이 아니다.
 *
 * <p>★ nurigo SDK는 자체 타임아웃을 설정하는 API를 노출하지 않는다({@code OkHttpClient}가
 * SDK 내부에서 만들어진다) — {@code app.sms.timeout}(5초)을 지키기 위해 별도 스레드에서
 * 호출하고 {@link Future#get(long, TimeUnit)}으로 바깥에서 시간을 강제한다.
 *
 * <p>실패는 재시도 없이 바로 던진다 — 재시도는 auth/sms 정책상 존재하지 않는다.
 */
@Slf4j
@Component
class SolapiClient {

    private final DefaultMessageService messageService;
    private final SmsProperties properties;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    SolapiClient(DefaultMessageService messageService, SmsProperties properties) {
        this.messageService = messageService;
        this.properties = properties;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    /**
     * @throws ApiException {@code UPSTREAM_TIMEOUT} — {@code app.sms.timeout} 초과.
     *                      {@code UPSTREAM_ERROR} — 그 외 SOLAPI 실패(미등록 발신번호,
     *                      잘못된 요청, 메시지 접수 실패 등).
     */
    void send(String phoneNumber, String text) {
        Message message = new Message();
        message.setFrom(properties.senderNumber());
        message.setTo(phoneNumber);
        message.setText(text);

        Future<?> future = executor.submit((Callable<?>) () -> messageService.send(message));
        try {
            future.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.warn("SOLAPI 발송 타임아웃({}ms 초과)", properties.timeout().toMillis());
            throw new ApiException(ErrorCode.UPSTREAM_TIMEOUT, "SMS 발송 시간 초과");
        } catch (ExecutionException e) {
            log.warn("SOLAPI 발송 실패: {}", e.getCause() != null ? e.getCause().toString() : e.toString());
            throw new ApiException(ErrorCode.UPSTREAM_ERROR, "SMS 발송 실패", null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(ErrorCode.UPSTREAM_ERROR, "SMS 발송 중단됨", null);
        }
    }
}
