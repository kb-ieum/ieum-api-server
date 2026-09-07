package com.kbieum.backend.channel.rule;

import com.kbieum.backend.channel.master.ChannelTask.FieldType;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.channel.difficulty")
public record ChannelRuleProperties(Map<FieldType, Integer> fieldWeights) {
    public ChannelRuleProperties {
        fieldWeights = Map.copyOf(fieldWeights);
        for (FieldType type : FieldType.values()) {
            if (!fieldWeights.containsKey(type) || fieldWeights.get(type) < 0) {
                throw new IllegalArgumentException("필드 난이도 설정 누락 또는 음수: " + type);
            }
        }
    }
}
