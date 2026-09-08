package com.kbieum.backend.finance.preference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FavoriteServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final FavoriteRecipientRepository repository = mock(FavoriteRecipientRepository.class);
    private final TransferPort transferPort = mock(TransferPort.class);
    private final AccountAccessAuthPort auth = mock(AccountAccessAuthPort.class);
    private final FavoriteService service = new FavoriteService(
            repository, transferPort, auth, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void 인증사용자의_즐겨찾기만_조회한다() {
        when(auth.authenticate("access", "dev_1")).thenReturn("us_1");
        when(repository.findAllByUserIdOrderByCreatedAtAsc("us_1")).thenReturn(List.of());

        assertThat(service.findAll("Bearer access", "dev_1")).isEmpty();
        verify(repository).findAllByUserIdOrderByCreatedAtAsc("us_1");
    }

    @Test
    void 실명조회한_정보로_즐겨찾기를_등록한다() {
        when(auth.authenticate("access", "dev_1")).thenReturn("us_1");
        when(transferPort.resolveRecipient("004", "123456789012")).thenReturn(Optional.of(
                new TransferPort.ResolvedRecipient("국민은행", "123456789012", "홍○○")));
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any())).thenAnswer(call -> call.getArgument(0));

        FavoriteRecipient created = service.create("Bearer access", "dev_1",
                new FavoriteRequest("딸", "004", "123456789012"));

        assertThat(created.getFavoriteId()).startsWith("fv_");
        assertThat(created.getUserId()).isEqualTo("us_1");
        assertThat(created.getHolderName()).isEqualTo("홍○○");
        assertThat(created.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void 중복별칭과_없는계좌를_명세에_맞게_거부한다() {
        when(repository.existsByUserIdAndAlias("us_1", "딸")).thenReturn(true);
        assertCode(() -> service.create("us_1", new FavoriteRequest("딸", null, "123456789012")),
                ErrorCode.FAVORITE_ALIAS_DUPLICATE);

        when(repository.existsByUserIdAndAlias("us_1", "아들")).thenReturn(false);
        when(transferPort.resolveRecipient(null, "123456789012")).thenReturn(Optional.empty());
        assertCode(() -> service.create("us_1", new FavoriteRequest("아들", null, "123456789012")),
                ErrorCode.NOT_FOUND);
    }

    @Test
    void 본인소유_즐겨찾기만_삭제한다() {
        when(auth.authenticate("access", "dev_1")).thenReturn("us_1");
        FavoriteRecipient favorite = new FavoriteRecipient("fv_1", "us_1", "딸",
                "123456789012", "국민은행", "홍○○", NOW);
        when(repository.findByFavoriteIdAndUserId("fv_1", "us_1")).thenReturn(Optional.of(favorite));

        service.delete("Bearer access", "dev_1", "fv_1");
        verify(repository).delete(favorite);

        assertCode(() -> service.delete("Bearer access", "dev_1", "fv_other"), ErrorCode.NOT_FOUND);
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code()).isEqualTo(code));
    }
}
