package com.kbieum.backend.contract.port;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.value.ActionProgressId;

/**
 * {@code conversation}(레인 A)이 구현한다.
 *
 * <p>다른 레인이 소유한 엔드포인트(예: {@code POST /actions/{id}/complete}의 검증 주체)가
 * 검증을 마친 뒤 "이제 대화 응답을 만들어 달라"고 넘기는 지점.
 *
 * <p>★ <b>엔드포인트는 검증 주체가 소유한다.</b> 컨트롤러를 최상위 {@code controller/}에
 * 모으면 그 폴더가 세 명의 공용 충돌 지점이 된다.
 *
 * @return {@code request_id} — 호출자가 {@code 202 { "request_id", "poll_after_ms" }}로
 *         돌려줄 수 있도록.
 */
public interface TurnResumePort {

    String resume(String sessionId, ActionProgressId actionProgressId, ActionOutcome outcome);
}
