package com.kbieum.backend.auth.gate;

import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.RepresentativeAccountPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RepresentativeAccountAdapter implements RepresentativeAccountPort {
    private final UserRepository userRepository;

    @Override
    public void setRepresentativeAccount(String userId, String accountId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "가입된 사용자가 없습니다"));
        user.changeRepresentativeAccount(accountId);
    }
}
