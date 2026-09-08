package com.kbieum.backend.finance.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.TestcontainersConfiguration;
import com.kbieum.backend.auth.gate.RepresentativeAccountAdapter;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.finance.adapter.MockAccountLinkAdapter;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.ai.openai.api-key=test-only-not-a-real-key")
class AccountLinkPersistenceTest {
    @Autowired AccountRepository accounts;
    @Autowired AccountConsentRepository consents;
    @Autowired UserRepository users;
    @Autowired Clock clock;
    @Autowired PlatformTransactionManager transactionManager;

    @Test
    void 계좌와_동의와_대표계좌를_한_트랜잭션에서_저장한다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            User user = users.save(new User("us_link_test", "01099990001", "연동 테스트",
                    Instant.parse("2026-09-08T00:00:00Z"), null));
            AccountAccessAuthPort auth = authenticatedAuth(user.getUserId());
            AccountLinkService service = new AccountLinkService(accounts, consents,
                    new MockAccountLinkAdapter(), auth, new RepresentativeAccountAdapter(users), clock);

            AccountLinkService.AccountLinkResult result = service.link("Bearer access", "dev_1",
                    new AccountLinkRequest("tk_1", List.of("ob_acc_1"),
                            new AccountLinkRequest.Consents(true, true)));

            String accountId = result.accounts().getFirst().getAccountId();
            assertThat(accounts.findAllByUserIdOrderByCreatedAt(user.getUserId())).hasSize(1);
            assertThat(consents.findAllByUserIdOrderByConsentType(user.getUserId()))
                    .extracting(AccountConsent::getConsentType)
                    .containsExactly(ConsentType.inquiry, ConsentType.transfer);
            assertThat(users.findById(user.getUserId()).orElseThrow().getRepresentativeAccountId())
                    .isEqualTo(accountId);
            status.setRollbackOnly();
        });
    }

    @Test
    void 없는_외부계좌면_계좌와_동의를_남기지_않는다() {
        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            User user = users.save(new User("us_link_rollback", "01099990002", "롤백 테스트",
                    Instant.parse("2026-09-08T00:00:00Z"), null));
            AccountLinkService service = new AccountLinkService(accounts, consents,
                    new MockAccountLinkAdapter(), authenticatedAuth(user.getUserId()),
                    new RepresentativeAccountAdapter(users), clock);
            service.link("Bearer access", "dev_1",
                    new AccountLinkRequest("tk_1", List.of("missing"),
                            new AccountLinkRequest.Consents(true, true)));
        })).isInstanceOf(ApiException.class);
        assertThat(users.findById("us_link_rollback")).isEmpty();
    }

    private static AccountAccessAuthPort authenticatedAuth(String userId) {
        AccountAccessAuthPort auth = mock(AccountAccessAuthPort.class);
        when(auth.authenticate("access", "dev_1")).thenReturn(userId);
        doNothing().when(auth).verifyAccountLinkTicket("tk_1", userId);
        return auth;
    }
}
