package com.kbieum.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.ai.openai.api-key=test-only-not-a-real-key")
class IeumApiServerApplicationTests {

    @Test
    void contextLoads() {
    }

}
