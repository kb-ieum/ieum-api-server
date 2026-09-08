package com.kbieum.backend.auth.session;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.kbieum.backend.auth.credential.BiometricProperties;
import com.kbieum.backend.auth.gate.GateProperties;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AuthSessionProperties.class, BiometricProperties.class, GateProperties.class})
class AuthSessionConfiguration {

    @Bean
    BCryptPasswordEncoder bcryptPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** #46: 인증 기능 완성 후 JWT 필터와 authenticated 경계를 함께 적용한다. */
    @Bean
    SecurityFilterChain authSecurityFilterChain(
            HttpSecurity http,
            AuthAuthenticationEntryPoint authenticationEntryPoint
    ) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(formLogin -> formLogin.disable())
                .authorizeHttpRequests(authorize -> authorize
                        .anyRequest().permitAll())
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(authenticationEntryPoint))
                .build();
    }
}
