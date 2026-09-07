package com.kbieum.backend.auth.sms;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Duration;
import net.nurigo.sdk.message.exception.NurigoMessageNotReceivedException;
import net.nurigo.sdk.message.model.Message;
import net.nurigo.sdk.message.service.DefaultMessageService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * docs/backend/05-auth.md 6절: 동기 발송, 타임아웃 5초, 실패 시 재시도 없이 502로 변환.
 * nurigo SDK는 타임아웃을 직접 설정할 수 없어 {@link SolapiClient}가 별도 스레드 +
 * {@code Future.get(timeout)}으로 강제한다 — 그 강제가 실제로 동작하는지가 이 테스트의 핵심이다.
 */
class SolapiClientTest {

    private static SmsProperties properties(Duration timeout) {
        return new SmsProperties("0212345678", "key", "secret", Duration.ofMinutes(3), 30, timeout, "");
    }

    @Test
    void 정상_발송은_예외없이_끝난다() throws Exception {
        DefaultMessageService messageService = mock(DefaultMessageService.class);
        SolapiClient client = new SolapiClient(messageService, properties(Duration.ofSeconds(5)));

        client.send("01011110001", "인증번호는 123456입니다.");

        verify(messageService).send(any(Message.class));
    }

    @Test
    void SOLAPI가_예외를_던지면_UPSTREAM_ERROR로_바뀐다() throws Exception {
        DefaultMessageService messageService = mock(DefaultMessageService.class);
        when(messageService.send(any(Message.class)))
                .thenThrow(new NurigoMessageNotReceivedException("발신번호 미등록"));
        SolapiClient client = new SolapiClient(messageService, properties(Duration.ofSeconds(5)));

        assertThatThrownBy(() -> client.send("01011110001", "text"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.UPSTREAM_ERROR));
    }

    @Test
    void 타임아웃을_넘기면_UPSTREAM_TIMEOUT이다() throws Exception {
        DefaultMessageService messageService = mock(DefaultMessageService.class);
        doAnswer(invocation -> {
            Thread.sleep(300);
            return null;
        }).when(messageService).send(any(Message.class));
        SolapiClient client = new SolapiClient(messageService, properties(Duration.ofMillis(50)));

        assertThatThrownBy(() -> client.send("01011110001", "text"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.UPSTREAM_TIMEOUT));
    }
}
