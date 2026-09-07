package com.kbieum.backend.conversation.turn;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** docs/backend/04-conversation-pipeline.md 5-2절 템플릿 전체 — 완료 조건 검증. */
class ResponseTemplatesTest {

    @Test
    void 세션_템플릿() {
        assertThat(ResponseTemplates.GREETING_FIRST_INSTALL)
                .isEqualTo("안녕하세요, 저는 이음이에요. 궁금한 거나 하고 싶은 일 있으시면 편하게 말씀해 주세요.");
        assertThat(ResponseTemplates.GREETING).isEqualTo("네, 말씀하세요.");
        assertThat(ResponseTemplates.SESSION_END).isEqualTo("네, 또 필요하시면 불러 주세요.");
    }

    @Test
    void 일정_등록_템플릿() {
        assertThat(ResponseTemplates.scheduleConfirmPrompt("화요일 오후 3시 병원"))
                .isEqualTo("화요일 오후 3시 병원, 제가 잊지 않게 일정에 적어둘까요?");
        assertThat(ResponseTemplates.SCHEDULE_REGISTERED).isEqualTo("네, 적어뒀어요. 다녀오시고 좀 어떠신지도 알려주세요.");
    }

    @Test
    void 송금_템플릿() {
        assertThat(ResponseTemplates.transferConfirm("딸", "5만원")).isEqualTo("딸 계좌로 5만원 보내드릴까요?");
        assertThat(ResponseTemplates.TRANSFER_VAGUE_ENTRY).isEqualTo("네, 제가 바로 보내드릴 수 있어요. 지금 해드릴까요?");
        assertThat(ResponseTemplates.ASK_RECIPIENT).isEqualTo("누구한테 보내드릴까요?");
        assertThat(ResponseTemplates.ASK_AMOUNT).isEqualTo("얼마 보내드릴까요?");
        assertThat(ResponseTemplates.AUTH_REQUEST).isEqualTo("확인만 한 번 부탁드려요.");
        assertThat(ResponseTemplates.transferCompleted("5만원", "32만원")).isEqualTo("5만원 보냈어요. 지금 잔액은 32만원이에요.");
        assertThat(ResponseTemplates.TRANSFER_REJECTED).isEqualTo("네, 안 보냈어요. 다른 거 필요하시면 말씀해 주세요.");
    }

    @Test
    void 최대_선처리는_끝난것_남은것_준비물_순서로_이어붙일_수_있다() {
        String step1 = ResponseTemplates.preProcessingStart("통장 재발급 신청");
        String step2 = ResponseTemplates.preProcessingDone("2026-0913", "통장 실물");
        String step3 = ResponseTemplates.preProcessingChecklist("신분증", "10분");

        assertThat(step1).isEqualTo("통장 재발급 신청부터 제가 해드릴게요. 확인만 한 번 부탁드려요.");
        assertThat(step2).isEqualTo("신청은 다 끝났어요. 접수번호는 2026-0913이에요. 통장 실물만 받으러 한 번 다녀오시면 돼요.");
        assertThat(step3).isEqualTo("신분증만 챙겨 가시면 되고, 10분이면 끝나요.");
    }

    @Test
    void 예약_템플릿() {
        assertThat(ResponseTemplates.reservationOptimizedSuggestion("화요일", "병원 가신다고", "병원", "○○지점", "3시 반"))
                .isEqualTo("그런데 화요일에 병원 가신다고 하셨죠? 병원 근처에 ○○지점이 있어서, 그날 3시 반으로 같이 잡아뒀어요. 이대로 예약할까요?");
        assertThat(ResponseTemplates.RESERVATION_TIME_ESTIMATED).isEqualTo("병원이 몇 시인지는 몰라서 좀 늦게 잡아뒀어요. 시간 바꾸셔도 돼요.");
        assertThat(ResponseTemplates.reservationNoOptimization("○○지점", "내일", "오전 10시"))
                .isEqualTo("댁에서 제일 가까운 ○○지점으로, 내일 오전 10시에 잡아드릴까요?");
        assertThat(ResponseTemplates.RESERVATION_CHANGE_BRANCH).isEqualTo("어느 지점이 좋으실까요? 가까운 곳부터 보여드릴게요.");
        assertThat(ResponseTemplates.RESERVATION_CHANGE_TIME).isEqualTo("그럼 언제가 좋으실까요? 비어 있는 시간을 보여드릴게요.");
        assertThat(ResponseTemplates.reservationConfirmed("○○지점", "내일", "오전 10시"))
                .isEqualTo("네, ○○지점 내일 오전 10시으로 예약했어요. 신분증만 챙겨 가세요.");
        assertThat(ResponseTemplates.reservationSlotTaken("3시 반")).isEqualTo("방금 그 시간이 찼네요. 바로 다음 시간인 3시 반은 어떠세요?");
        assertThat(ResponseTemplates.reservationCancelConfirm("○○지점", "내일")).isEqualTo("○○지점 내일 예약을 취소할까요?");
        assertThat(ResponseTemplates.RESERVATION_CANCELLED).isEqualTo("네, 취소했어요.");
    }

    @Test
    void 대면_전환_제안에_금지_표현이_없다() {
        // ★ 완료 조건 검증용으로만 여기 문자 그대로 옮겨 적는다(부정 검사) — 실제 응답 문구엔 안 쓴다.
        List<String> forbidden = List.of(
                "어려워하시는 것 같아서",
                "여러 번 실패하셔서",
                "고객님의 이용 점수가 낮아",
                "복잡하실 텐데 괜찮으시겠어요?");
        List<String> channelSwitchMessages = List.of(
                ResponseTemplates.CHANNEL_SWITCH_SUGGEST,
                ResponseTemplates.CHANNEL_SWITCH_ACCEPT,
                ResponseTemplates.CHANNEL_SWITCH_DECLINE);

        for (String message : channelSwitchMessages) {
            for (String phrase : forbidden) {
                assertThat(message).doesNotContain(phrase);
            }
        }
        assertThat(ResponseTemplates.CHANNEL_SWITCH_SUGGEST)
                .isEqualTo("이건 창구에서 같이 보면서 하시는 게 훨씬 편하실 거예요. 가까운 지점에 자리 잡아드릴까요?");
        assertThat(ResponseTemplates.CHANNEL_SWITCH_ACCEPT).isEqualTo("네, 그럼 지점에 자리 잡아드릴게요.");
        assertThat(ResponseTemplates.CHANNEL_SWITCH_DECLINE).isEqualTo("네, 계속 해볼게요. 어려우시면 언제든 말씀하세요.");
    }

    @Test
    void 여러_업무_템플릿() {
        assertThat(ResponseTemplates.queueNextTask("공과금 납부")).isEqualTo("이어서 공과금 납부도 도와드릴까요?");
        assertThat(ResponseTemplates.queueTaskPostponed("공과금 납부")).isEqualTo("공과금 납부는 잠깐 미뤄둘게요.");
        assertThat(ResponseTemplates.ASK_WHICH_TASK).isEqualTo("은행에서 어떤 일 보시려고요?");
    }

    @Test
    void 범위_밖_위기_신호_템플릿() {
        assertThat(ResponseTemplates.outOfScope("병원")).isEqualTo("그건 제가 함부로 말씀드리기 어려운 거라, 병원에 여쭤보시는 게 좋겠어요.");
        assertThat(ResponseTemplates.CRISIS)
                .isEqualTo("많이 힘드시겠어요. 지금 몸이 안 좋으시면 119에 바로 연락하시는 게 좋겠어요. 제가 도와드릴까요?");
        assertThat(ResponseTemplates.crisisGuardianOffer("따님")).isEqualTo("따님께도 알려드릴까요?");
    }

    @Test
    void 오류_실패_템플릿() {
        assertThat(ResponseTemplates.LLM_PARSE_FAILED).isEqualTo("죄송해요, 방금 건 잘 이해하지 못했어요. 다시 말씀해 주시겠어요?");
        assertThat(ResponseTemplates.EXECUTION_ERROR).isEqualTo("지금은 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?");
        assertThat(ResponseTemplates.PIN_MISMATCH).isEqualTo("번호가 맞지 않아요. 다시 눌러 주세요.");
        assertThat(ResponseTemplates.userQuit("송금")).isEqualTo("네, 그만할게요. 송금은 그대로 남아 있어요.");
        assertThat(ResponseTemplates.NO_LINKED_ACCOUNT).isEqualTo("아직 연결된 계좌가 없네요. 계좌부터 연결해 드릴까요?");
    }

    @Test
    void 거래_실행_템플릿() {
        assertThat(ResponseTemplates.WITHDRAWAL_CONSENT_MISSING).isEqualTo("이 계좌는 보내기가 아직 안 되어 있어요. 지금 설정할까요?");
        assertThat(ResponseTemplates.insufficientBalance("3만", "5만")).isEqualTo("지금 3만원 있어서 5만원은 어려워요. 얼마 보내드릴까요?");
        assertThat(ResponseTemplates.LIMIT_EXCEEDED).isEqualTo("한 번에 보낼 수 있는 금액을 넘었어요. 나눠서 보내드릴까요?");
        assertThat(ResponseTemplates.RECIPIENT_ACCOUNT_NOT_FOUND).isEqualTo("그 계좌를 찾을 수 없어요. 번호를 다시 확인해 주시겠어요?");
        assertThat(ResponseTemplates.depositorConfirm("홍길동", "5만원")).isEqualTo("홍길동 님께 5만원 보내드릴까요?");
        assertThat(ResponseTemplates.remainingBalanceNotice("27만원")).isEqualTo("보내고 나면 27만원 남아요.");
    }

    @Test
    void unknown_결과_문구는_실패했어요나_다시_해보시겠어요를_쓰지_않는다() {
        // ★ 완료 조건: 재시도를 유도하면 이중 송금 위험이 있어서 이 두 표현을 금지한다.
        assertThat(ResponseTemplates.UNKNOWN_RESULT).doesNotContain("실패했어요").doesNotContain("다시 해보시겠어요");
        assertThat(ResponseTemplates.UNKNOWN_RESULT).isEqualTo("보내는 중인데 확인이 조금 걸리네요. 확인되면 바로 알려드릴게요.");
    }
}
