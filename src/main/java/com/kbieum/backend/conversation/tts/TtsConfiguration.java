package com.kbieum.backend.conversation.tts;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

/**
 * Typecast REST 클라이언트 + {@code app.tts.*} 바인딩.
 *
 * <p>{@link EnableScheduling}을 여기 둔다 — 만료 오디오 정리({@link AudioCleanupScheduler})가
 * 이 모듈이 스케줄링을 쓰는 유일한 지점이라, 메인 애플리케이션 클래스를 건드리지 않고
 * 여기서 켠다(어느 {@code @Configuration}에 둬도 컨텍스트 전체에 적용된다).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TtsProperties.class)
@EnableScheduling
public class TtsConfiguration {

    private static final String TYPECAST_BASE_URL = "https://api.typecast.ai";

    @Bean
    RestClient typecastRestClient(TtsProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutMillis = (int) properties.timeout().toMillis();
        requestFactory.setConnectTimeout(timeoutMillis);
        requestFactory.setReadTimeout(timeoutMillis);

        return RestClient.builder()
                .baseUrl(TYPECAST_BASE_URL)
                .requestFactory(requestFactory)
                .defaultHeader("X-API-KEY", properties.apiKey())
                .build();
    }
}
