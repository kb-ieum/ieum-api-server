package com.kbieum.backend;

import com.kbieum.backend.conversation.message.ConversationMessage;
import com.kbieum.backend.conversation.message.ConversationMessageRepository;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.message.ConversationSession;
import com.kbieum.backend.conversation.message.ConversationSessionRepository;
import com.kbieum.backend.conversation.message.ConversationSessionStatus;
import com.kbieum.backend.conversation.message.InterfaceOutcome;
import com.kbieum.backend.conversation.message.InterfaceResult;
import com.kbieum.backend.conversation.message.MessageSender;
import com.kbieum.backend.conversation.message.MessageStatus;
import com.kbieum.backend.conversation.message.MessageTrigger;
import com.kbieum.backend.conversation.message.NextInterface;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이슈 #3 완료 조건을 검증한다:
 * <ul>
 *   <li>Flyway V102가 두 테이블을 만든다(컨텍스트 기동 자체가 증거)</li>
 *   <li>next_interface/interface_outcome/trigger/turn_seq 등 컬럼이 실제로 오간다</li>
 *   <li>인터페이스 제출 결과는 새 row 없이 신호를 보낸 assistant 메시지에 사후 기록된다</li>
 *   <li>help_request는 user 메시지 row를 만들지 않는다</li>
 * </ul>
 * 이슈 #37 완료 조건도 여기서 함께 검증한다: {@link ConversationMessageService#recentTurns}가
 * 최근 N턴만 오래된 순으로 돌려주는지.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ConversationMessageServiceTest {

    @Autowired
    private ConversationMessageService service;

    @Autowired
    private ConversationSessionRepository sessionRepository;

    @Autowired
    private ConversationMessageRepository messageRepository;

    @Test
    void 세션과_사용자_발화를_기록하고_조회된다() {
        String sessionId = newSessionId();
        Instant now = Instant.now();

        service.startSession(sessionId, "us_1", now);
        ConversationMessage message = service.recordUserUtterance(
                sessionId, 1, "안녕하세요", Map.of("수취인", "딸"), Map.of("confusion", 0), now);

        assertThat(sessionRepository.findById(sessionId)).isPresent();
        assertThat(sessionRepository.findById(sessionId).orElseThrow().getUserId()).isEqualTo("us_1");
        assertThat(sessionRepository.findById(sessionId).orElseThrow().getStatus())
                .isEqualTo(ConversationSessionStatus.ACTIVE);
        assertThat(message.getSender()).isEqualTo(MessageSender.USER);
        assertThat(message.getTurnSeq()).isEqualTo(1);
        assertThat(message.getParsedInput()).containsEntry("수취인", "딸");
        assertThat(message.getStatus()).isNull(); // status는 assistant 전용
    }

    @Test
    void 인터페이스_결과는_새_row_없이_신호를_보낸_메시지에_사후_기록된다() {
        String sessionId = newSessionId();
        Instant now = Instant.now();
        service.startSession(sessionId, "us_1", now);

        ConversationMessage question = service.recordAssistantUtterance(
                sessionId, 2, "본인 확인이 필요해요",
                MessageStatus.READY,
                new NextInterface("SELF_AUTH", "ti_1", "step_1", Map.of("method", "PIN")),
                now, now);

        int countBefore = messageRepository.findBySessionIdOrderByRequestedAtAsc(sessionId).size();

        InterfaceOutcome outcome = new InterfaceOutcome(InterfaceResult.SUCCESS, 1, now.plusSeconds(5), "ap_1");
        ConversationMessage updated = service.recordInterfaceOutcome(sessionId, outcome);

        int countAfter = messageRepository.findBySessionIdOrderByRequestedAtAsc(sessionId).size();

        assertThat(countAfter).isEqualTo(countBefore); // ★ 새 row가 생기지 않았다
        assertThat(updated.getMessageId()).isEqualTo(question.getMessageId());
        assertThat(updated.getInterfaceOutcome().result()).isEqualTo(InterfaceResult.SUCCESS);
        assertThat(updated.getInterfaceOutcome().lastActionProgressId()).isEqualTo("ap_1");
    }

    @Test
    void 도움_요청은_user_row_없이_assistant_row만_직전_턴_그대로_남긴다() {
        String sessionId = newSessionId();
        Instant now = Instant.now();
        service.startSession(sessionId, "us_1", now);

        service.recordUserUtterance(sessionId, 1, "송금해줘", Map.of(), Map.of(), now);
        service.recordAssistantUtterance(sessionId, 1, "얼마를 보내드릴까요?", MessageStatus.READY, null, now, now);

        service.recordHelpRequest(sessionId, 1, "도와주세요", now.plusSeconds(3));

        List<ConversationMessage> messages = messageRepository.findBySessionIdOrderByRequestedAtAsc(sessionId);

        assertThat(messages).hasSize(3);
        assertThat(messages).filteredOn(m -> m.getSender() == MessageSender.USER).hasSize(1); // ★ user row는 그대로 1개
        assertThat(messages).filteredOn(m -> m.getTrigger() == MessageTrigger.HELP_REQUEST)
                .hasSize(1)
                .allSatisfy(m -> assertThat(m.getTurnSeq()).isEqualTo(1)); // ★ 직전 턴과 같은 turn_seq
    }

    @Test
    void recentTurns은_최근_N턴만_오래된_순으로_사용자_이음_라벨을_붙여_돌려준다() {
        String sessionId = newSessionId();
        Instant now = Instant.now();
        service.startSession(sessionId, "us_1", now);

        service.recordUserUtterance(sessionId, 1, "턴1 발화", Map.of(), Map.of(), now);
        service.recordAssistantUtterance(sessionId, 1, "턴1 응답", MessageStatus.READY, null, now, now);
        service.recordUserUtterance(sessionId, 2, "턴2 발화", Map.of(), Map.of(), now.plusSeconds(1));
        service.recordAssistantUtterance(sessionId, 2, "턴2 응답", MessageStatus.READY, null, now.plusSeconds(1), now.plusSeconds(1));
        service.recordUserUtterance(sessionId, 3, "턴3 발화", Map.of(), Map.of(), now.plusSeconds(2));
        service.recordAssistantUtterance(sessionId, 3, "턴3 응답", MessageStatus.READY, null, now.plusSeconds(2), now.plusSeconds(2));

        List<String> recent = service.recentTurns(sessionId, 2); // ★ 턴1은 빠지고 턴2·3만, 오래된 순

        assertThat(recent).containsExactly("사용자: 턴2 발화", "이음: 턴2 응답", "사용자: 턴3 발화", "이음: 턴3 응답");
    }

    private static String newSessionId() {
        return "cs_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
