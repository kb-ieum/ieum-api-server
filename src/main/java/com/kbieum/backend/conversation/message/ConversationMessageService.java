package com.kbieum.backend.conversation.message;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * {@code CONVERSATION_SESSION}/{@code CONVERSATION_MESSAGE} 기록 창구. docs/backend/03-database.md
 * 6절. 이 클래스를 거치지 않고 두 리포지토리를 직접 만지면 6-1절의 두 규칙
 * (인터페이스 제출은 새 row를 안 만든다 · 도움 요청은 user row를 안 만든다)을 깨기 쉽다.
 */
@Service
@RequiredArgsConstructor
public class ConversationMessageService {

    private final ConversationSessionRepository sessionRepository;
    private final ConversationMessageRepository messageRepository;

    @Transactional
    public ConversationSession startSession(String sessionId, String userId, Instant startedAt) {
        return sessionRepository.save(ConversationSession.start(sessionId, userId, startedAt));
    }

    @Transactional
    public void endSession(String sessionId, Instant endedAt) {
        sessionRepository.findById(sessionId).ifPresent(session -> session.end(endedAt));
    }

    /**
     * 이슈 #37 — LLM 턴 파싱에 넘길 최근 대화(docs/backend/04-conversation-pipeline.md 3-2절
     * {@code recentTurns}). 최근 {@code maxTurns}개 턴에 속한 메시지를 오래된 순으로,
     * "발신자: 내용" 한 줄씩 돌려준다. content가 없는 메시지(assistant가 processing인 채로
     * 남은 경우 등)는 건너뛴다.
     */
    @Transactional(readOnly = true)
    public List<String> recentTurns(String sessionId, int maxTurns) {
        List<ConversationMessage> messages = messageRepository.findBySessionIdOrderByRequestedAtAsc(sessionId);

        List<Integer> turnSeqsInOrder = messages.stream().map(ConversationMessage::getTurnSeq).distinct().toList();
        Set<Integer> recentTurnSeqs = new LinkedHashSet<>(
                turnSeqsInOrder.subList(Math.max(0, turnSeqsInOrder.size() - maxTurns), turnSeqsInOrder.size()));

        return messages.stream()
                .filter(message -> recentTurnSeqs.contains(message.getTurnSeq()))
                .filter(message -> message.getContent() != null)
                .map(message -> senderLabel(message.getSender()) + ": " + message.getContent())
                .toList();
    }

    private static String senderLabel(MessageSender sender) {
        return sender == MessageSender.USER ? "사용자" : "이음";
    }

    @Transactional
    public ConversationMessage recordUserUtterance(String sessionId, int turnSeq, String content,
                                                     Map<String, Object> parsedInput, Map<String, Object> signals,
                                                     Instant requestedAt) {
        return messageRepository.save(ConversationMessage.userUtterance(
                newMessageId(), sessionId, turnSeq, content, parsedInput, signals, requestedAt));
    }

    @Transactional
    public ConversationMessage recordAssistantUtterance(String sessionId, int turnSeq, String content,
                                                          MessageStatus status, NextInterface nextInterface,
                                                          Instant requestedAt, Instant completedAt) {
        return messageRepository.save(ConversationMessage.assistantUtterance(
                newMessageId(), sessionId, turnSeq, content, status, nextInterface, requestedAt, completedAt));
    }

    /**
     * ★ 새 메시지 row를 만들지 않는다. 신호를 보낸(next_interface는 있고 interface_outcome은
     * 없는) 가장 최근 assistant 메시지를 찾아 그 자리에 결과를 사후 기록한다.
     *
     * @throws IllegalStateException 신호를 기다리는 메시지가 없을 때
     */
    @Transactional
    public ConversationMessage recordInterfaceOutcome(String sessionId, InterfaceOutcome outcome) {
        ConversationMessage awaiting = messageRepository
                .findFirstBySessionIdAndNextInterfaceIsNotNullAndInterfaceOutcomeIsNullOrderByRequestedAtDesc(sessionId)
                .orElseThrow(() -> new IllegalStateException(
                        "신호를 기다리는 메시지가 없습니다: sessionId=" + sessionId));
        awaiting.recordInterfaceOutcome(outcome);
        return awaiting;
    }

    /**
     * ★ user row를 만들지 않는다 — {@code turnSeq}는 새 턴이 아니라 도움을 요청한 직전 턴의
     * 값을 그대로 넘겨받는다.
     */
    @Transactional
    public ConversationMessage recordHelpRequest(String sessionId, int turnSeq, String content, Instant requestedAt) {
        return messageRepository.save(ConversationMessage.helpRequest(
                newMessageId(), sessionId, turnSeq, content, requestedAt));
    }

    private static String newMessageId() {
        return "cm_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
