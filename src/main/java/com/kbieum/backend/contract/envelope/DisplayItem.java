package com.kbieum.backend.contract.envelope;

/**
 * 표시값 하나. ★ <b>객체가 아니라 리스트로 담는다 — 순서가 계약이다.</b>
 *
 * <p>"받는 분"이 "보낼 금액" 위에 오는 것은 우연이 아니다. 금액을 먼저 읽으면 누구에게
 * 보내는지 확인이 뒤로 밀린다.
 *
 * <p>{@code value}는 <b>이미 서버가 포맷한 문자열</b>이다({@code "50,000원"},
 * {@code "걸어서 10분"}). 클라이언트는 그대로 그린다.
 */
public record DisplayItem(String label, String value) {
}
