package com.kbieum.backend.conversation.turn;

/**
 * 고정 응답 템플릿 — docs/backend/04-conversation-pipeline.md 5-2절 전체.
 *
 * <p>★ 돌이킬 수 없는 결과로 이어지는 문장(실행 전 확인·인증·예약·오류 등)은 여기 있는
 * 문구에 값만 채워 넣는다. LLM이 지어내는 것은 {@code empathy_line}과 잡담뿐이다
 * ({@link ResponseAssembler} 참고).
 *
 * <p>돈 표시 형식(예: "5만원" vs "50,000원")은 이 클래스가 정하지 않는다 — 문서 예시는
 * "5만원"이지만 {@code contract.value.Money#display()}는 "50,000원"(콤마 형식)을 만든다.
 * 어느 쪽을 쓸지는 실제 값을 쥐고 있는 호출자(향후 action handler)가 결정할 문제라
 * 여기서는 이미 포맷된 문자열을 인자로 받는다. 단, 문서가 {@code {잔액}원}처럼 플레이스홀더
 * 뒤에 "원"을 직접 붙여 쓴 줄({@link #insufficientBalance})은 그 형식 그대로 따른다.
 */
public final class ResponseTemplates {

    private ResponseTemplates() {
    }

    // ── 세션 ──────────────────────────────────────────────────────────
    public static final String GREETING_FIRST_INSTALL =
            "안녕하세요, 저는 이음이에요. 궁금한 거나 하고 싶은 일 있으시면 편하게 말씀해 주세요.";
    public static final String GREETING = "네, 말씀하세요.";
    public static final String SESSION_END = "네, 또 필요하시면 불러 주세요.";

    // ── 통장 개설 ────────────────────────────────────────────────────────
    public static final String ACCOUNT_OPENING = "통장 개설을 도와드릴게요.";

    // ── 일정 등록 (말벗 분기) ──────────────────────────────────────────
    public static String scheduleConfirmPrompt(String scheduleSummary) {
        return scheduleSummary + ", 제가 잊지 않게 일정에 적어둘까요?";
    }

    public static final String SCHEDULE_REGISTERED = "네, 적어뒀어요. 다녀오시고 좀 어떠신지도 알려주세요.";

    // ── 실행 전 확인 / 송금 ────────────────────────────────────────────
    public static String transferConfirm(String recipient, String amountDisplay) {
        return recipient + " 계좌로 " + amountDisplay + " 보내드릴까요?";
    }

    public static final String TRANSFER_VAGUE_ENTRY = "네, 제가 바로 보내드릴 수 있어요. 지금 해드릴까요?";
    public static final String ASK_RECIPIENT = "누구한테 보내드릴까요?";
    public static final String ASK_AMOUNT = "얼마 보내드릴까요?";
    public static final String AUTH_REQUEST = "확인만 한 번 부탁드려요.";

    public static String transferCompleted(String amountDisplay, String balanceDisplay) {
        return amountDisplay + " 보냈어요. 지금 잔액은 " + balanceDisplay + "이에요.";
    }

    /** ★ 거절 후 되묻지 않는다 — 이 문구가 곧 응답의 전부다. */
    public static final String TRANSFER_REJECTED = "네, 안 보냈어요. 다른 거 필요하시면 말씀해 주세요.";

    // ── 최대 선처리 (대면 필요할 때) ────────────────────────────────────
    // ★ 말의 순서가 핵심: ①끝난 것 → ②남은 것 → ③준비물·소요시간. 세 메서드를 이 순서로 이어붙인다.
    public static String preProcessingStart(String taskName) {
        return taskName + "부터 제가 해드릴게요. 확인만 한 번 부탁드려요.";
    }

    public static String preProcessingDone(String receiptNumber, String pickupItem) {
        return "신청은 다 끝났어요. 접수번호는 " + receiptNumber + "이에요. " + pickupItem + "만 받으러 한 번 다녀오시면 돼요.";
    }

    public static String preProcessingChecklist(String requiredItem, String duration) {
        return requiredItem + "만 챙겨 가시면 되고, " + duration + "이면 끝나요.";
    }

    // ── 예약 ──────────────────────────────────────────────────────────
    /**
     * @param day          "화요일"처럼 기존 일정의 요일
     * @param eventClause  "병원 가신다고"처럼 "하셨죠?" 앞에 붙는 서술절
     * @param eventPlace   "병원"처럼 "근처에" 앞에 붙는 장소 명사
     */
    public static String reservationOptimizedSuggestion(String day, String eventClause, String eventPlace,
                                                          String branch, String time) {
        return "그런데 " + day + "에 " + eventClause + " 하셨죠? " + eventPlace
                + " 근처에 " + branch + "이 있어서, 그날 " + time + "으로 같이 잡아뒀어요. 이대로 예약할까요?";
    }

    public static final String RESERVATION_TIME_ESTIMATED = "병원이 몇 시인지는 몰라서 좀 늦게 잡아뒀어요. 시간 바꾸셔도 돼요.";

    public static String reservationNoOptimization(String branch, String date, String time) {
        return "댁에서 제일 가까운 " + branch + "으로, " + date + " " + time + "에 잡아드릴까요?";
    }

    public static final String RESERVATION_CHANGE_BRANCH = "어느 지점이 좋으실까요? 가까운 곳부터 보여드릴게요.";
    public static final String RESERVATION_CHANGE_TIME = "그럼 언제가 좋으실까요? 비어 있는 시간을 보여드릴게요.";

    public static String reservationConfirmed(String branch, String date, String time) {
        return "네, " + branch + " " + date + " " + time + "으로 예약했어요. 신분증만 챙겨 가세요.";
    }

    public static String reservationSlotTaken(String newTime) {
        return "방금 그 시간이 찼네요. 바로 다음 시간인 " + newTime + "은 어떠세요?";
    }

    public static String reservationCancelConfirm(String branch, String date) {
        return branch + " " + date + " 예약을 취소할까요?";
    }

    public static final String RESERVATION_CANCELLED = "네, 취소했어요.";

    // ── 대면 전환 제안 (CHN-02) ─────────────────────────────────────────
    // ★ 완료 조건: docs 5-2절의 금지 표현이 이 세 문구 어디에도 없다 — 그 목록은 일부러
    //   여기 다시 옮겨 적지 않는다("코드 어디에도 없음"을 문자 그대로 지키기 위해).
    //   ResponseTemplatesTest가 문서의 그 목록으로 이 상수들을 검사한다.
    public static final String CHANNEL_SWITCH_SUGGEST =
            "이건 창구에서 같이 보면서 하시는 게 훨씬 편하실 거예요. 가까운 지점에 자리 잡아드릴까요?";
    public static final String CHANNEL_SWITCH_ACCEPT = "네, 그럼 지점에 자리 잡아드릴게요.";
    public static final String CHANNEL_SWITCH_DECLINE = "네, 계속 해볼게요. 어려우시면 언제든 말씀하세요.";

    // ── 여러 업무가 섞여 있을 때 ────────────────────────────────────────
    public static String queueNextTask(String taskName) {
        return "이어서 " + taskName + "도 도와드릴까요?";
    }

    public static String queueTaskPostponed(String taskName) {
        return taskName + "는 잠깐 미뤄둘게요.";
    }

    public static String queueTaskWillContinue(String taskName) {
        return taskName + "는 지금 하시는 일 끝나면 이어서 도와드릴게요.";
    }

    public static final String ASK_WHICH_TASK = "은행에서 어떤 일 보시려고요?";

    // ── 범위 밖 · 위기 신호 ────────────────────────────────────────────
    public static String outOfScope(String referral) {
        return "그건 제가 함부로 말씀드리기 어려운 거라, " + referral + "에 여쭤보시는 게 좋겠어요.";
    }

    /** ★ 보호자 등록 여부와 무관하게 항상 붙인다 — docs 3-5절/5-2절 "위기 신호 조치 범위". */
    public static final String CRISIS =
            "많이 힘드시겠어요. 지금 몸이 안 좋으시면 119에 바로 연락하시는 게 좋겠어요. 제가 도와드릴까요?";

    /** 등록된 보호자가 있을 때만 이어서 묻는다. */
    public static String crisisGuardianOffer(String guardianRelation) {
        return guardianRelation + "께도 알려드릴까요?";
    }

    // ── 오류 · 실패 ───────────────────────────────────────────────────
    public static final String LLM_PARSE_FAILED = "죄송해요, 방금 건 잘 이해하지 못했어요. 다시 말씀해 주시겠어요?";
    public static final String EXECUTION_ERROR = "지금은 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?";
    /** ★ 잠금 안내 문구를 두지 않는다 — 3-8절/5-2절과 동일. */
    public static final String PIN_MISMATCH = "번호가 맞지 않아요. 다시 눌러 주세요.";

    public static String userQuit(String completedSoFar) {
        return "네, 그만할게요. " + completedSoFar + "은 그대로 남아 있어요.";
    }

    public static final String NO_LINKED_ACCOUNT = "아직 연결된 계좌가 없네요. 계좌부터 연결해 드릴까요?";

    // ── 거래 실행 관련 ─────────────────────────────────────────────────
    // ★ 전부 PIN을 받기 전에 나오는 문구다.
    public static final String WITHDRAWAL_CONSENT_MISSING = "이 계좌는 보내기가 아직 안 되어 있어요. 지금 설정할까요?";

    /** {@code balance}·{@code requested}는 "원"이 안 붙은 숫자 표기 — 문서 원문 그대로 여기서 "원"을 붙인다. */
    public static String insufficientBalance(String balance, String requested) {
        return "지금 " + balance + "원 있어서 " + requested + "원은 어려워요. 얼마 보내드릴까요?";
    }

    public static final String LIMIT_EXCEEDED = "한 번에 보낼 수 있는 금액을 넘었어요. 나눠서 보내드릴까요?";
    public static final String RECIPIENT_ACCOUNT_NOT_FOUND = "그 계좌를 찾을 수 없어요. 번호를 다시 확인해 주시겠어요?";

    public static String depositorConfirm(String depositorName, String amountDisplay) {
        return depositorName + " 님께 " + amountDisplay + " 보내드릴까요?";
    }

    public static String remainingBalanceNotice(String remainingDisplay) {
        return "보내고 나면 " + remainingDisplay + " 남아요.";
    }

    // ── 결과가 불확실할 때 (unknown) ───────────────────────────────────
    // ★ 완료 조건: "실패했어요"/"다시 해보시겠어요?"를 쓰지 않는다 — 실제로 나갔을 수 있고,
    //   재시도하면 이중 송금 위험이 있어서다.
    public static final String UNKNOWN_RESULT = "보내는 중인데 확인이 조금 걸리네요. 확인되면 바로 알려드릴게요.";
}
