package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.envelope.TurnContext;
import com.kbieum.backend.contract.port.TurnResumePort;
import com.kbieum.backend.contract.value.ActionProgressId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * {@code conversation}(레인 A) 소유 구현. docs/backend/02-contract.md 4절.
 *
 * <p>다른 레인이 소유한 엔드포인트(예: finance의 송금 검증)가 검증을 마친 뒤 "대화 응답을
 * 만들어 달라"고 넘기는 지점이다. 이 이슈에서는 {@link ActionController}도 같은 프로세스
 * 안에서 이 포트를 호출한다 — 나중에 다른 모듈이 진짜 핸들러를 등록해도 같은 경로를 탄다.
 */
@Component
@RequiredArgsConstructor
public class TurnResumePortImpl implements TurnResumePort {

    private final TurnResultRegistry turnResultRegistry;

    @Override
    public String resume(String sessionId, ActionProgressId actionProgressId, ActionOutcome outcome) {
        String requestId = "rq_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        // ★ 완료 결과를 표시하는 state가 있더라도 action 자체는 끝났으므로 context를 비운다 —
        //   앱은 context가 빠진 것을 "업무 입력 화면을 닫아도 된다"는 신호로 읽는다.
        boolean noMoreProgress = outcome.status() == ActionOutcome.Status.COMPLETED;
        TurnContext context = noMoreProgress ? null : new TurnContext(actionProgressId);

        Envelope envelope = new Envelope(outcome.message(), null, outcome.next(), context);
        turnResultRegistry.put(requestId, envelope);
        return requestId;
    }
}
