package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.tts.TtsService;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountConsentRepository;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.nlu.llm.TurnParseResult;
import com.kbieum.backend.nlu.llm.TurnParser;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test-only-not-a-real-key",
        "app.auth.jwt-secret=test-only-jwt-secret-that-is-at-least-32-bytes"
})
class AuthFinanceFlowIntegrationTest {
    private static final String USER_ID = "us_auth_finance_flow";
    private static final String DEVICE_ID = "dev_auth_finance_flow";
    private static final String ACCOUNT_ID = "ac_auth_finance_flow";
    private static final String PIN = "1234";

    MockMvc mvc;
    @Autowired WebApplicationContext context;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired UserRepository users;
    @Autowired DeviceRepository devices;
    @Autowired AuthCredentialRepository credentials;
    @Autowired AccountRepository accounts;
    @Autowired AccountConsentRepository consents;
    @Autowired BCryptPasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired SessionStore sessionStore;

    @MockitoBean TurnParser turnParser;
    @MockitoBean TtsService ttsService;
    @MockitoBean ChannelEvaluationPort channelEvaluationPort;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        Instant now = clock.instant();
        users.saveAndFlush(new User(USER_ID, "01099990100", "통합 테스트", now, null));
        Device device = new Device(DEVICE_ID, USER_ID, now);
        device.recordSensitiveAuthentication(now);
        devices.saveAndFlush(device);
        credentials.saveAndFlush(AuthCredential.pin("cr_auth_finance_flow", USER_ID, DEVICE_ID,
                passwordEncoder.encode(PIN), now));
        accounts.saveAndFlush(new Account(ACCOUNT_ID, USER_ID, null, "국민은행", "1234-**-****00",
                "입출금", new BigDecimal("320000"), true, now, now));
        consents.saveAndFlush(new AccountConsent("co_auth_finance_flow", USER_ID, ConsentType.transfer,
                now, now.plusSeconds(86400), ConsentStatus.active));
        when(ttsService.synthesizeToUrl(any())).thenReturn(Optional.empty());
        when(channelEvaluationPort.evaluate(any())).thenReturn(Optional.empty());
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(
                new TurnParseResult.TaskCandidate("FR-S-FIN-04",
                        Map.of("recipient", "딸", "amount", 50000), 0.95, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, null));
    }

    @AfterEach
    void cleanUp() {
        jdbc.queryForList("SELECT session_id FROM conversation_session WHERE user_id = ?", String.class, USER_ID)
                .forEach(sessionStore::end);
        jdbc.update("DELETE FROM conversation_message WHERE session_id IN (SELECT session_id FROM conversation_session WHERE user_id = ?)", USER_ID);
        jdbc.update("DELETE FROM \"transaction\" WHERE account_id = ?", ACCOUNT_ID);
        jdbc.update("""
                DELETE FROM action_progress
                WHERE step_progress_id IN (
                    SELECT progress_id FROM task_step_progress
                    WHERE instance_id IN (SELECT instance_id FROM task_instance WHERE user_id = ?)
                )
                """, USER_ID);
        jdbc.update("DELETE FROM task_step_progress WHERE instance_id IN (SELECT instance_id FROM task_instance WHERE user_id = ?)", USER_ID);
        jdbc.update("DELETE FROM task_instance WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM conversation_session WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM favorite_recipient WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM account_consent WHERE user_id = ?", USER_ID);
        jdbc.update("UPDATE \"user\" SET representative_account_id = NULL WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM account WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM auth_session WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM auth_credential WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM device WHERE user_id = ?", USER_ID);
        jdbc.update("DELETE FROM \"user\" WHERE user_id = ?", USER_ID);
    }

    @Test
    void 로그인부터_즐겨찾기_SELF_AUTH_송금_조회까지_같은_사용자와_기기로_이어진다() throws Exception {
        String authorization = login();
        createFavorite(authorization);
        JsonNode transferTurn = startTransfer(authorization);

        assertThat(transferTurn.path("next").path("id").asText()).isEqualTo("SELF_AUTH");
        assertThat(transferTurn.path("next").path("data").path("summary").toString())
                .contains("받는 분", "홍길동", "받는 계좌", "1234-**-****12")
                .doesNotContain("123456789012");
        String selfAuthProgressId = actionProgressId(transferTurn);

        String completed = mvc.perform(post("/api/v1/actions/{id}/complete", selfAuthProgressId)
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("{\"method\":\"PIN\",\"secret\":\"1234\"}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        JsonNode completedTurn = awaitReady(objectMapper.readTree(completed).path("request_id").asText());
        assertThat(completedTurn.path("message").asText()).isEqualTo("홍길동님께 50,000원을 보냈어요.");
        assertThat(completedTurn.path("next").path("kind").asText()).isEqualTo("state");
        assertThat(completedTurn.path("next").path("id").asText()).isEqualTo("TRANSFER_COMPLETED");
        assertThat(completedTurn.path("next").path("data").path("recipient_name").asText()).isEqualTo("홍길동");
        assertThat(completedTurn.path("next").path("data").path("amount_display").asText()).isEqualTo("50,000원");
        assertThat(completedTurn.path("next").path("data").path("source_account_display").asText())
                .isEqualTo("국민은행 입출금 1234-**-****00");
        assertThat(completedTurn.path("next").path("data").path("balance_after_display").asText())
                .isEqualTo("270,000원");
        assertThat(completedTurn.has("context")).isFalse();

        mvc.perform(post("/api/v1/actions/{id}/complete", selfAuthProgressId)
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("{\"method\":\"PIN\",\"secret\":\"1234\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ACTION_ALREADY_COMPLETED"));

        mvc.perform(get("/api/v1/accounts/{id}/transactions", ACCOUNT_ID)
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions[0].amount").value(50000))
                .andExpect(jsonPath("$.transactions[0].counterparty_name").value("홍길동"))
                .andExpect(jsonPath("$.transactions[0].status").value("completed"))
                .andExpect(jsonPath("$.transactions[0].balance_after").value(270000));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM task_instance WHERE user_id = ? AND status = 'completed'",
                Integer.class, USER_ID)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM \"transaction\" WHERE account_id = ? AND status = 'completed'",
                Integer.class, ACCOUNT_ID)).isEqualTo(1);

        mvc.perform(get("/api/v1/favorites")
                        .header("Authorization", authorization)
                        .header("X-Device-Id", "another-device"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("DEVICE_NOT_REGISTERED"));
    }

    @Test
    void 잘못된_PIN은_동기_401이고_송금을_실행하지_않는다() throws Exception {
        String authorization = login();
        createFavorite(authorization);
        String selfAuthProgressId = actionProgressId(startTransfer(authorization));

        mvc.perform(post("/api/v1/actions/{id}/complete", selfAuthProgressId)
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("{\"method\":\"PIN\",\"secret\":\"9999\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_FAILED"));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM \"transaction\" WHERE account_id = ?",
                Integer.class, ACCOUNT_ID)).isZero();
        assertThat(accounts.findById(ACCOUNT_ID).orElseThrow().getBalance())
                .isEqualByComparingTo("320000");
    }

    @Test
    void 잔액_부족은_HTTP_오류가_아닌_대화_응답이고_송금을_실행하지_않는다() throws Exception {
        Account account = accounts.findById(ACCOUNT_ID).orElseThrow();
        account.withdraw(new BigDecimal("290000"), clock.instant());
        accounts.saveAndFlush(account);
        String authorization = login();
        createFavorite(authorization);

        JsonNode transferTurn = startTransfer(authorization);

        assertThat(transferTurn.path("message").asText())
                .contains("지금 30,000원 있어서 50,000원은 어려워요");
        assertThat(transferTurn.path("next").isMissingNode() || transferTurn.path("next").isNull()).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM \"transaction\" WHERE account_id = ?",
                Integer.class, ACCOUNT_ID)).isZero();
    }

    private String login() throws Exception {
        String loginBody = mvc.perform(post("/api/v1/auth/login/pin")
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("{\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account_linked").value(true))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(loginBody).path("access_token").asText();
    }

    private void createFavorite(String authorization) throws Exception {
        mvc.perform(post("/api/v1/favorites")
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("""
                                {"alias":"딸","bank_code":"004","account_number":"123456789012"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alias").value("딸"));
    }

    private JsonNode startTransfer(String authorization) throws Exception {
        String accepted = mvc.perform(post("/api/v1/conversations/messages")
                        .header("Authorization", authorization)
                        .header("X-Device-Id", DEVICE_ID)
                        .contentType("application/json")
                        .content("{\"text\":\"딸에게 5만원 보내줘\"}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return awaitReady(objectMapper.readTree(accepted).path("request_id").asText());
    }

    private static String actionProgressId(JsonNode turn) {
        JsonNode context = turn.path("context");
        JsonNode progressId = context.has("action_progress_id")
                ? context.path("action_progress_id") : context.path("actionProgressId");
        String value = progressId.isTextual() ? progressId.asText() : progressId.path("value").asText();
        assertThat(value).startsWith("ap_");
        return value;
    }

    private JsonNode awaitReady(String requestId) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            String body = mvc.perform(get("/api/v1/conversations/messages/{id}", requestId))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode response = objectMapper.readTree(body);
            if (!"processing".equals(response.path("status").asText())) {
                assertThat(response.path("status").asText()).isEqualTo("ready");
                return response;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("대화 처리 결과가 시간 안에 준비되지 않았습니다: " + UUID.randomUUID());
    }
}
