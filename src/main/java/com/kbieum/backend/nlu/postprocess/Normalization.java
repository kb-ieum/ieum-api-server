package com.kbieum.backend.nlu.postprocess;

/**
 * 후처리 과정에서 일어난 치환 1건. 애플리케이션 로그에만 남고 DB에는 저장하지 않는다
 * (package-info 참고: 소유 테이블 없음).
 *
 * @param type 치환 종류
 * @param from 원문 표현
 * @param to   정규화된 값 (금액은 정수, 그 외는 문자열)
 */
public record Normalization(NormalizationType type, String from, Object to) {
}
