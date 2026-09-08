package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SelfAuthActionHandler implements ActionHandler {
    private static final Pattern PIN = Pattern.compile("^[0-9]{4}$");

    private final AuthCredentialRepository credentials;
    private final BiometricChallengeStore challenges;
    private final BCryptPasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    public ActionId supports() {
        return ActionId.SELF_AUTH;
    }

    @Override
    @Transactional
    public ActionOutcome complete(ActionRequest request) {
        Map<String, Object> input = request.transientFields();
        String method = string(input.get("method"));
        AuthCredential credential = switch (method) {
            case "PIN" -> verifyPin(request, string(input.get("secret")));
            case "BIOMETRIC" -> verifyBiometric(request, string(input.get("challenge_id")),
                    string(input.get("signature")));
            default -> throw failed("인증 방법이 올바르지 않습니다");
        };
        credential.recordUsage(clock.instant());
        return new ActionOutcome(ActionOutcome.Status.COMPLETED, "확인됐어요.", null, List.of());
    }

    private AuthCredential verifyPin(ActionRequest request, String pin) {
        if (pin == null || !PIN.matcher(pin).matches()) throw failed("PIN은 숫자 4자리여야 합니다");
        AuthCredential credential = credential(request, CredentialType.PIN);
        if (!passwordEncoder.matches(pin, credential.getCredentialKey())) throw failed("PIN이 일치하지 않습니다");
        return credential;
    }

    private AuthCredential verifyBiometric(ActionRequest request, String challengeId, String signature) {
        if (challengeId == null || signature == null) throw failed("생체 인증 정보가 필요합니다");
        BiometricChallengeStore.Entry challenge = challenges.consume(challengeId)
                .orElseThrow(() -> failed("유효하지 않은 challenge입니다"));
        if (challenge.purpose() != BiometricChallengePurpose.SELF_AUTH
                || !challenge.userId().equals(request.userId())
                || !challenge.deviceId().equals(request.deviceId())
                || request.actionProgressId() == null
                || !request.actionProgressId().value().equals(challenge.actionProgressId())) {
            throw failed("현재 업무와 일치하지 않는 challenge입니다");
        }
        AuthCredential credential = credential(request, CredentialType.BIOMETRIC);
        if (!BiometricService.verifySignature(credential.getCredentialKey(), challenge.bytes(), signature)) {
            throw failed("생체 인증 서명이 올바르지 않습니다");
        }
        return credential;
    }

    private AuthCredential credential(ActionRequest request, CredentialType type) {
        return credentials.findByUserIdAndDeviceIdAndCredentialType(request.userId(), request.deviceId(), type)
                .orElseThrow(() -> failed("등록된 인증 정보가 없습니다"));
    }

    private static String string(Object value) {
        return value instanceof String text && !text.isBlank() ? text : null;
    }

    private static ApiException failed(String message) {
        return new ApiException(ErrorCode.AUTH_FAILED, message);
    }
}
