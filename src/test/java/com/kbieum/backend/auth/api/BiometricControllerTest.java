package com.kbieum.backend.auth.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class BiometricControllerTest {
    private final BiometricService service = mock(BiometricService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new BiometricController(service)).build();

    @Test
    void STEP_UP_challenge를_공용_경로에서_발급한다() throws Exception {
        when(service.issueChallenge("Bearer access", "dev_1", BiometricChallengePurpose.STEP_UP, null))
                .thenReturn(new BiometricChallengeStore.IssuedChallenge(
                        "ch_123", "challenge", Duration.ofSeconds(60)));

        mvc.perform(post("/api/v1/auth/biometric/challenges")
                        .header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"STEP_UP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challenge_id").value("ch_123"))
                .andExpect(jsonPath("$.challenge").value("challenge"))
                .andExpect(jsonPath("$.expires_in").value(60));
    }

    @Test
    void 지원하지_않는_purpose는_VALIDATION_ERROR다() throws Exception {
        mvc.perform(post("/api/v1/auth/biometric/challenges")
                        .header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"PASSWORD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
