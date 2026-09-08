package com.kbieum.backend.contract.action;

/**
 * action 하나를 처리하는 핸들러. 각 도메인 모듈이 구현하고 {@code @Component}로 등록한다.
 *
 * <p>★ <b>이 인터페이스 하나뿐이다.</b> 게이트({@link ActionId#SELF_AUTH})와 업무 단계
 * ({@link ActionId#FIN_04_TRANSFER})가 같은 인터페이스를 구현하고, 허브는 둘을 구분하지
 * 않는다 — {@code ACTION_MASTER.family}는 서버 내부 분류일 뿐이다.
 * 핸들러를 업무용·게이트용 두 벌로 두면 계약에서 없앤 구분이 허브 안쪽에서 부활한다.
 *
 * <p>★ <b>action을 추가할 때 허브를 수정하지 않는다</b> — 자기 패키지에 구현체 1개를 추가한다.
 * 허브({@code conversation/turn})는 {@code List<ActionHandler>}를 주입받아
 * {@code Map<ActionId, ActionHandler>} 하나로 디스패치만 한다.
 *
 * <p>구현 모듈:
 * <table>
 *   <caption>action → 구현 모듈</caption>
 *   <tr><td>{@code SELF_AUTH} · {@code PHONE_VERIFY}</td><td>{@code auth} (레인 C)</td></tr>
 *   <tr><td>{@code PLACE_SEARCH}</td><td>{@code visit} (레인 B)</td></tr>
 *   <tr><td>{@code FIN_01~06} · {@code FIN_11} · {@code FIN_12} · {@code FIN_14}</td>
 *       <td>{@code finance} (레인 C)</td></tr>
 *   <tr><td>{@code FIN_13}</td><td>{@code visit.reservation} (레인 B) — RESERVATION을 직접
 *       소유하는 쪽이 취소도 처리한다</td></tr>
 *   <tr><td>{@code FIN_07}</td><td>{@code finance} — 완전대면 고정(2026-09-08부터), 완료 시
 *       {@code visit}의 {@link com.kbieum.backend.contract.port.ReservationDraftPort}를 불러
 *       VISIT-02 초안을 만든다. {@code FIN_07_REISSUE_PICKUP}은 사용 안 함</td></tr>
 *   <tr><td>{@code FIN_08~10}</td><td>{@code visit} + {@code finance} 🔲 Day 0 확정</td></tr>
 *   <tr><td>{@code LIFE_01} · {@code LIFE_04}</td><td>{@code schedule} (레인 B)</td></tr>
 * </table>
 */
public interface ActionHandler {

    /** 이 핸들러가 담당하는 action. */
    ActionId supports();

    /**
     * action 완료 처리. 필드가 덜 찼으면 되묻고, 게이트가 필요하면 신호를 담아 돌려준다.
     * 게이트 결과로 재개하는 경우도 이 메서드로 들어온다.
     *
     * <p>실패 시: {@code ACTION_MASTER.failure_mode}가 {@code 'sync_4xx'}면
     * {@link com.kbieum.backend.contract.error.ApiException}을 던져 동기 4xx로 즉답하고,
     * {@code 'envelope'}면 {@link ActionOutcome}에 담아 대화 응답으로 만든다.
     */
    ActionOutcome complete(ActionRequest request);
}
