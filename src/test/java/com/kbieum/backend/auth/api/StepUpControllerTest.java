package com.kbieum.backend.auth.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class StepUpControllerTest {
    private final StepUpService service = mock(StepUpService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new StepUpController(service)).build();

    @Test
    void PIN_step_up_성공응답은_검증시각과_유효시간을_반환한다() throws Exception {
        StepUpRequest request = new StepUpRequest(StepUpMethod.PIN, "1234", null, null);
        when(service.verify("Bearer access", "dev_1", request))
                .thenReturn(new StepUpResponse(Instant.parse("2026-09-08T00:00:00Z"), 300));

        mvc.perform(post("/api/v1/auth/step-up")
                        .header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"PIN\",\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified_at").value("2026-09-08T00:00:00Z"))
                .andExpect(jsonPath("$.valid_for_sec").value(300));
    }

    @Test
    void 지원하지_않는_방식은_VALIDATION_ERROR다() throws Exception {
        mvc.perform(post("/api/v1/auth/step-up")
                        .header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"PASSWORD\",\"pin\":\"1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 인증실패는_AUTH_FAILED다() throws Exception {
        StepUpRequest request = new StepUpRequest(StepUpMethod.PIN, "9999", null, null);
        when(service.verify("Bearer access", "dev_1", request))
                .thenThrow(new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다"));

        mvc.perform(post("/api/v1/auth/step-up")
                        .header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"PIN\",\"pin\":\"9999\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_FAILED"));
    }
}
