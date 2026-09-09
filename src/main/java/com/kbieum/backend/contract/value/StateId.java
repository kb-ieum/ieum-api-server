package com.kbieum.backend.contract.value;

/**
 * {@code next{kind:"state"}}의 {@code id} — 업무 진행 상태 코드.
 *
 * <p>★ <b>화면 ID를 계약에 두지 않는다.</b> 서버는 "무엇이 일어났는지"를 말하고,
 * 어느 화면을 열지는 앱이 정한다. {@code contract}가 FE 화면을 알면 R2가 깨진다.
 *
 * <p>{@code state}는 <b>돌려줄 것이 없는</b> 통지·표시다. 앱은 보여주기만 하고
 * 서버로 되돌려주는 값이 없다(선택지가 있으면 그 결과는 대화 경로로 보낸다).
 */
public enum StateId {

    /** 조회형 업무(FIN-01~03) 완료. data에 items·empty_action. */
    INQUIRY_COMPLETED,

    /** 송금(FIN-04) 완료. data에 수취인·금액·출금계좌·송금 후 잔액·거래시각. */
    TRANSFER_COMPLETED,

    /**
     * 민감정보 게이트(5분) 초과 — 대화 경로의 <b>선제 신호</b>.
     * 에러 코드 {@code 401 REAUTH_REQUIRED}와 같은 이름인 것은 의도적이다(같은 조건).
     * 리소스 경로는 에러로, 대화 경로는 이 신호로 나간다.
     */
    REAUTH_REQUIRED,

    /** CHN-02 점수가 임계값(55) 미만. ★ data에 전환 사유를 담는 필드를 만들지 않는다. */
    CHANNEL_SWITCH_SUGGESTED,

    /** 대면 단계 도달(feasible='N'). data에 끝난 것 → 남은 것 → 준비물 순서. */
    VISIT_REQUIRED,

    /** 예약 초안 준비 완료. data.draft는 GET /reservations/draft와 같은 스키마. */
    RESERVATION_DRAFT_READY,

    /**
     * 진행중이던 업무가 끝나고, 큐에 대기 중이던 다음 업무를 이어갈지 확인받는 시점
     * (docs/backend/04-conversation-pipeline.md 4-3절 "가벼운 확인"). data에 task_summary·options.
     * ★ CHANNEL_SWITCH_SUGGESTED와 같은 패턴 — 선택 결과는 대화 경로(POST /conversations/messages)로 온다.
     */
    QUEUE_NEXT_SUGGESTED;

    /** 와이어에 나가는 문자열. enum 이름과 같다. */
    public String value() {
        return name();
    }
}
