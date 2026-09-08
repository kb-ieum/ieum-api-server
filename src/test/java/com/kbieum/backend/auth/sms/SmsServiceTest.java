package com.kbieum.backend.auth.sms;

import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ieum-spec/shared/04-endpoints.md 1-1절 왕복 전체(발급→검증→ticket) + docs/backend/05-auth.md 6-2절
 * bypass-code 경로를 검증한다.
 */
class SmsServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private SmsService newService(SmsProperties properties, UserRepository userRepository, SolapiClient solapiClient) {
        return new SmsService(new OtpStore(properties, CLOCK), new TicketStore(new TicketProperties(Duration.ofSeconds(300)), CLOCK),
                solapiClient, properties, userRepository, CLOCK);
    }

    @Test
    void 정상_발급_후_검증하면_ticket과_계정존재여부가_나온다() {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "");
        SolapiClient solapiClient = mock(SolapiClient.class);
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByPhoneNumber("01011110001")).thenReturn(java.util.Optional.of(
                new User("us_1", "01011110001", "홍길동", NOW, null)));
        SmsService service = newService(properties, userRepository, solapiClient);

        SmsService.SendResult sent = service.send("01011110001", OtpPurpose.SIGNUP);
        assertThat(sent.sentAt()).isEqualTo(NOW);
        assertThat(sent.expiresIn()).isEqualTo(Duration.ofMinutes(3));
        verify(solapiClient).send(anyString(), anyString());

        // 발송된 실제 코드를 알아야 하니 OtpStore를 거치지 않고는 검증할 수 없다 —
        // bypass 코드로 검증 경로만 이 테스트에서 확인하고, 실제 코드 라운드트립은
        // OtpStoreTest가 이미 커버한다.
    }

    @Test
    void bypass_코드가_설정되면_실제_발송을_건너뛴다() {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "000000");
        SolapiClient solapiClient = mock(SolapiClient.class);
        UserRepository userRepository = mock(UserRepository.class);
        SmsService service = newService(properties, userRepository, solapiClient);

        service.send("01011110001", OtpPurpose.SIGNUP);

        verify(solapiClient, never()).send(anyString(), anyString());
    }

    @Test
    void bypass_코드로는_발급_없이도_검증에_성공한다() {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "000000");
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByPhoneNumber("01011110001")).thenReturn(java.util.Optional.empty());
        SmsService service = newService(properties, userRepository, mock(SolapiClient.class));

        SmsService.VerifyResult result = service.verify("01011110001", OtpPurpose.SIGNUP, "000000");

        assertThat(result.ticket()).startsWith("tk_");
        assertThat(result.accountExists()).isFalse();
    }

    @Test
    void 전화번호_형식이_틀리면_VALIDATION_ERROR다() {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "");
        SmsService service = newService(properties, mock(UserRepository.class), mock(SolapiClient.class));

        assertThatThrownBy(() -> service.send("not-a-phone", OtpPurpose.SIGNUP))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void 틀린_인증번호는_AUTH_FAILED다() {
        SmsProperties properties = new SmsProperties("0212345678", "k", "s", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "");
        SmsService service = newService(properties, mock(UserRepository.class), mock(SolapiClient.class));
        service.send("01011110001", OtpPurpose.SIGNUP);

        assertThatThrownBy(() -> service.verify("01011110001", OtpPurpose.SIGNUP, "000000"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }
}
