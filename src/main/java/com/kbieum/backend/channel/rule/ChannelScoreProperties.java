package com.kbieum.backend.channel.rule;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.channel")
public record ChannelScoreProperties(double baseScore, double threshold, double retryPenalty,
                                     double confusionPenalty, double helpPenalty, double difficultyFactor,
                                     double minScore, double maxScore, double maxStaticScore) {
    public ChannelScoreProperties {
        for (double value : new double[]{baseScore, threshold, retryPenalty, confusionPenalty,
                helpPenalty, difficultyFactor, minScore, maxScore, maxStaticScore}) {
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("잘못된 점수 설정");
        }
        if (minScore >= maxScore || threshold < minScore || threshold > maxScore || maxStaticScore > maxScore) {
            throw new IllegalArgumentException("점수 범위와 임계값 설정을 확인하세요");
        }
    }
}
