package com.kbieum.backend.nlu.postprocess;

/**
 * {@link Normalization}이 어느 단계에서 만들어졌는지 구분한다.
 */
public enum NormalizationType {
    TERM,
    AMOUNT,
    DATE,
    TIME
}
