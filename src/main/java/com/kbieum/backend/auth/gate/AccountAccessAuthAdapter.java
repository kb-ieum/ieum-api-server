package com.kbieum.backend.auth.gate;

import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountAccessAuthAdapter implements AccountAccessAuthPort {
    private final AuthSessionService sessionService;
    private final TicketStore ticketStore;
    private final UserRepository userRepository;

    @Override
    public String authenticate(String accessToken, String deviceId) {
        AuthenticatedUser authenticated = sessionService.authenticate(accessToken, deviceId);
        return authenticated.userId();
    }

    @Override
    public void verifyAccountLinkTicket(String ticketValue, String authenticatedUserId) {
        TicketStore.Entry ticket = ticketStore.consume(ticketValue)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 인증 ticket입니다"));
        if (ticket.purpose() != OtpPurpose.ACCOUNT_LINK) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "계좌 연동용 인증 ticket이 아닙니다");
        }
        User user = userRepository.findByPhoneNumber(ticket.phoneNumber())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "가입된 사용자가 없습니다"));
        if (!user.getUserId().equals(authenticatedUserId)) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "로그인 사용자와 인증한 전화번호가 다릅니다");
        }
    }
}
