package com.kbieum.backend.finance.preference;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class FavoriteControllerTest {
    private final FavoriteService service = mock(FavoriteService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FavoriteController(service)).build();

    @Test
    void 즐겨찾기_목록과_생성응답은_계좌번호를_마스킹한다() throws Exception {
        FavoriteRecipient favorite = new FavoriteRecipient("fv_1", "us_1", "딸", "123456789012",
                "국민은행", "홍길동", Instant.parse("2026-09-08T00:00:00Z"));
        when(service.findAll("Bearer access", "dev_1")).thenReturn(List.of(favorite));
        when(service.create("Bearer access", "dev_1",
                new FavoriteRequest("딸", "004", "123456789012"))).thenReturn(favorite);

        mvc.perform(get("/api/v1/favorites")
                        .header("Authorization", "Bearer access").header("X-Device-Id", "dev_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorites[0].favorite_id").value("fv_1"))
                .andExpect(jsonPath("$.favorites[0].account_number_masked").value("1234-**-****12"));

        mvc.perform(post("/api/v1/favorites")
                        .header("Authorization", "Bearer access").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alias\":\"딸\",\"bank_code\":\"004\",\"account_number\":\"123456789012\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.holder_name").value("홍길동"))
                .andExpect(jsonPath("$.account_number").doesNotExist());
    }

    @Test
    void 즐겨찾기를_삭제하면_204다() throws Exception {
        mvc.perform(delete("/api/v1/favorites/fv_1")
                        .header("Authorization", "Bearer access").header("X-Device-Id", "dev_1"))
                .andExpect(status().isNoContent());
    }
}
