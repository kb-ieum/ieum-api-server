package com.kbieum.backend.contract.action;

/**
 * {@code ACTION_MASTER.action_id} — 업무 단계와 게이트가 <b>같은 네임스페이스</b>를 쓴다.
 *
 * <p>클라이언트 입장에서 {@code SELF_AUTH}(PIN 넣고 제출)와
 * {@code FIN_04_TRANSFER}(수취인·금액 넣고 제출)는 같은 동작이라 나눌 근거가 없다.
 * 서버 내부 분류({@code ACTION_MASTER.family})만 둘을 가르고, 그 값은 와이어에 나가지 않는다.
 *
 * <p><b>닫힌 집합이다.</b> 통장 개설 앱 진입 신호 1개와 게이트 6개, 업무 단계 17개를 갖는다.
 * 진입 action 16개(업무유형 16종 각 1개) + {@code FIN_07_REISSUE_PICKUP}(2단계) = 업무 단계 17.
 * 이 enum과 {@code ACTION_MASTER} 시드와 LLM 프롬프트 카탈로그가 전부 같은 집합을 기술한다 —
 * 한 곳을 고치면 셋을 같이 고친다.
 *
 * <p>enum 이름이 곧 {@code action_id} 문자열이다. JSON에는 {@link #value()}가 나간다.
 *
 * <p>🔲 <b>Day 0 확정 대상</b>: {@code FIN_08_CONSULT_PRODUCT}·{@code FIN_10_CONSULT_GENERAL}의
 * 이름이 업무 마스터 표의 업무명(예금만기·상속신탁 상담 예약 / 신규 보험 가입 상담 예약)과
 * 정확히 맞지 않는다. 이름을 확정하고 시드·프롬프트 카탈로그를 함께 맞춘다.
 *
 * @see com.kbieum.backend.contract.action.ActionHandler
 */
public enum ActionId {

    /** 앱의 통장 개설 흐름을 여는 진입 신호. ACTION_MASTER 업무 단계에는 속하지 않는다. */
    START_ACCOUNT_OPENING,

    // ── 게이트 (family = 'GATE') 6종 ────────────────────────────────────────
    /** 계정 소유자 본인 확인 (PIN 또는 생체). failure_mode = sync_4xx. 구현: auth (레인 C). */
    SELF_AUTH,
    /** 전화번호 소유를 SMS로 확인. 제3자 번호에도 쓰인다. failure_mode = sync_4xx. 구현: auth (레인 C). */
    PHONE_VERIFY,
    /** 지점 후보를 만들어 고르게 한다. 필드는 choice 하나. failure_mode = envelope. 구현: visit (레인 B). */
    PLACE_SEARCH,
    /** 공동/금융인증서·ARS. feasible='N' — 해커톤은 PHONE_VERIFY로 대체하고 실제로 발생하지 않는다. */
    CERT_AUTH,
    /** 화상통화 신원확인. feasible='N' — 미구현. row만 있고 와이어에 나가지 않는다. */
    VIDEO_CALL,
    /** 터치 전자서명. feasible='N' — 미구현. row만 있고 와이어에 나가지 않는다. */
    E_SIGNATURE,

    // ── 업무 단계 (family = 'TASK_STEP') 17종 ───────────────────────────────
    /** FR-S-FIN-01 계좌 조회. 필수 필드 0개(ref는 선택) → 화면 없이 게이트→실행→state. */
    FIN_01_INQUIRY_ACCOUNT,
    /** FR-S-FIN-02 카드 이용내역 조회. 위와 같은 형태. */
    FIN_02_INQUIRY_CARD,
    /** FR-S-FIN-03 보험 가입현황 조회. 필드 0개. */
    FIN_03_INQUIRY_INSURANCE,
    /** FR-S-FIN-04 송금. 필드 recipient·amount, 게이트 SELF_AUTH. 이 서비스의 기준 사례. */
    FIN_04_TRANSFER,
    /** FR-S-FIN-05 공과금 납부. 필드 payee·amount, 게이트 SELF_AUTH. */
    FIN_05_BILLPAY,
    /** FR-S-FIN-06 자동이체 등록/변경. 필드 payee·amount·cycle, 게이트 SELF_AUTH. */
    FIN_06_AUTOPAY,
    /**
     * FR-S-FIN-07 통장 재발급 (유일한 단계). 필드 0개, 게이트 없음.
     * {@code feasible='N'} — 완전대면 고정(2026-09-08부터, kb-algorithm-study/ieum-spec#2).
     * 와이어에 나가지 않고 곧바로 VISIT-02 초안 생성으로 간다.
     */
    FIN_07_REISSUE_APPLY,
    /**
     * 사용 안 함 — FR-S-FIN-07이 완전대면 1단계로 통합되며 흡수됐다(2026-09-08).
     * row는 {@code VIDEO_CALL}·{@code E_SIGNATURE}와 같은 이유로 남겨둔다: enum은
     * 닫힌 집합이라 값을 지우면 그 값을 아는 다른 코드(시드·DB row·과거 기록)가 깨진다.
     * 어떤 {@code TASK_STEP}도 이 action을 참조하지 않는다.
     */
    FIN_07_REISSUE_PICKUP,
    /** FR-S-FIN-08 상품 상담. feasible='N' — 완전대면. 필드는 예약 초안 생성 입력으로만 쓰인다. */
    FIN_08_CONSULT_PRODUCT,
    /** FR-S-FIN-09 대출 상담. feasible='N' — 완전대면. */
    FIN_09_CONSULT_LOAN,
    /** FR-S-FIN-10 기타 창구 상담. feasible='N' — 완전대면. */
    FIN_10_CONSULT_GENERAL,
    /** FR-S-FIN-11 즐겨찾는 수취인 등록. 필드 alias·account_number, 게이트 없음. */
    FIN_11_FAVORITE,
    /** FR-S-FIN-12 대표 계좌 변경. 필드 account, 게이트 없음. */
    FIN_12_MAIN_ACCOUNT,
    /** FR-S-FIN-13 대면 업무 예약 취소. 필드 reservation, 게이트 없음. */
    FIN_13_CANCEL_RESERVATION,
    /** FR-S-FIN-14 금융 업무 안내. 필드 0개(topic은 선택). 정적 콘텐츠를 state로 응답. */
    FIN_14_GUIDE,
    /** FR-S-LIFE-01 생활 일정 등록. ★ voice_confirm = true. 구현: schedule (레인 B). */
    LIFE_01_SCHEDULE,
    /** FR-S-LIFE-04 생활 일정 수정/삭제. ★ voice_confirm = true. 구현: schedule (레인 B). */
    LIFE_04_SCHEDULE_EDIT;

    /** 와이어에 나가는 문자열. enum 이름과 같다. */
    public String value() {
        return name();
    }
}
