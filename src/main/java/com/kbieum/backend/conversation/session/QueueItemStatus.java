package com.kbieum.backend.conversation.session;

/**
 * 업무 대기열 항목 상태 — ieum-spec/shared/02-glossary-and-ids.md 4절 "큐 항목 상태 (인메모리)".
 * 끝나면(completed/failed/abandoned) 큐에서 제거되므로 그 상태들은 값으로 두지 않는다.
 */
public enum QueueItemStatus {
    PENDING,
    IN_PROGRESS
}
