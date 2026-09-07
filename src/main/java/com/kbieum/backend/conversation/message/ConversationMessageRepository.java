package com.kbieum.backend.conversation.message;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationMessageRepository extends JpaRepository<ConversationMessage, String> {

    List<ConversationMessage> findBySessionIdOrderByRequestedAtAsc(String sessionId);

    /**
     * 신호({@code next_interface})는 보냈지만 아직 결과({@code interface_outcome})가 안 붙은
     * 가장 최근 assistant 메시지 — 인터페이스 제출 결과를 사후 기록할 대상.
     */
    Optional<ConversationMessage> findFirstBySessionIdAndNextInterfaceIsNotNullAndInterfaceOutcomeIsNullOrderByRequestedAtDesc(
            String sessionId);
}
