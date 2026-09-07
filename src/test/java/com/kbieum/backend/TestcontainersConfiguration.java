package com.kbieum.backend;

import org.springframework.boot.devtools.restart.RestartScope;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@RestartScope
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer() {
		// ★ 운영/로컬 DB(compose.yaml)와 같은 메이저 버전으로 고정한다.
		//   latest로 두면 어느 날 테스트만 다른 버전에서 돌아간다.
		return new PostgreSQLContainer<>(DockerImageName.parse("postgres:18"));
	}

}
