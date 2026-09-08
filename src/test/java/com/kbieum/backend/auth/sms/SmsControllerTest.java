package com.kbieum.backend.auth.sms;

import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code conversation.turn.ActionControllerTest}와 같은 방식 — Spring 컨텍스트 없이 실제
 * 협력 객체를 조립해 왕복(발송→검증)이 문서(ieum-spec/shared/04-endpoints.md 1-1절)대로 동작하는지 확인한다.
 */
class SmsControllerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    private SmsController newController(String bypassCode) {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), bypassCode);
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByPhoneNumber("01011110001")).thenReturn(Optional.empty());
        SmsService service = new SmsService(new OtpStore(properties, CLOCK),
                new TicketStore(new TicketProperties(Duration.ofSeconds(300)), CLOCK),
                mock(SolapiClient.class), properties, userRepository, CLOCK);
        return new SmsController(service);
    }

    @Test
    void 발송_후_bypass_코드로_검증하면_ticket이_나온다() {
        SmsController controller = newController("000000");

        SmsSendResponse sendResponse = controller.send("dev_1", new SmsSendRequest("01011110001", OtpPurpose.SIGNUP));
        assertThat(sendResponse.expiresIn()).isEqualTo(180);
        assertThat(sendResponse.resendAfterSec()).isEqualTo(30);

        SmsVerifyResponse verifyResponse = controller.verify("dev_1",
                new SmsVerifyRequest("01011110001", "000000", OtpPurpose.SIGNUP));
        assertThat(verifyResponse.ticket()).startsWith("tk_");
        assertThat(verifyResponse.expiresIn()).isEqualTo(300);
        assertThat(verifyResponse.accountExists()).isFalse();
    }

    @Test
    void 틀린_코드는_동기_401_AUTH_FAILED다() {
        SmsController controller = newController("");
        controller.send("dev_1", new SmsSendRequest("01011110001", OtpPurpose.SIGNUP));

        assertThatThrownBy(() -> controller.verify("dev_1", new SmsVerifyRequest("01011110001", "000000", OtpPurpose.SIGNUP)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 예외_핸들러가_ApiException을_문서화된_형태로_바꾼다() {
        SmsController controller = newController("");
        ApiException ex = new ApiException(ErrorCode.VALIDATION_ERROR, "전화번호 형식이 올바르지 않습니다");

        ResponseEntity<Map<String, Object>> response = controller.handleApiException(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        @SuppressWarnings("unchecked")
        Map<String, Object> error = (Map<String, Object>) response.getBody().get("error");
        assertThat(error.get("code")).isEqualTo("VALIDATION_ERROR");
    }
}
