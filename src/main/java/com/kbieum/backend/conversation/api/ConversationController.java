package com.kbieum.backend.conversation.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /conversations/messages} · {@code GET /conversations/messages/{request_id}}.
 *
 * <p>★ 세션은 클라이언트가 열지 않는다 — 첫 메시지가 오면 서버가 유휴 30분 이내의
 * 활성 세션에 붙이거나 새로 만든다.
 *
 * <p>이 컨트롤러는 이슈 #1(대화 API 골격) 범위로 시작했고, 이슈 #28에서 {@link ConversationService}가
 * 실제 파이프라인(LLM 파싱·큐 판단·action 디스패치·응답 조립·TTS)을 배선했다.
 */
@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    @PostMapping("/messages")
    public ResponseEntity<MessageAcceptedResponse> submitMessage(
            @RequestHeader("X-Device-Id") String deviceId,
            @Valid @RequestBody MessageRequest request
    ) {
        MessageAcceptedResponse accepted = conversationService.accept(deviceId, request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(accepted);
    }

    @GetMapping("/messages/{requestId}")
    public TurnPollResponse pollMessage(@PathVariable String requestId) {
        return conversationService.poll(requestId);
    }

    @PostMapping("/{sessionId}/end")
    public ResponseEntity<Void> end(@PathVariable String sessionId) {
        conversationService.endSession(sessionId);
        return ResponseEntity.noContent().build();
    }
}
