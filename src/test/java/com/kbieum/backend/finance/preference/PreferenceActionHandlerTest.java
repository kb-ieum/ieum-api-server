package com.kbieum.backend.finance.preference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.account.Fin12MainAccountActionHandler;
import com.kbieum.backend.finance.account.RepresentativeAccountService;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PreferenceActionHandlerTest {
    private final TaskProgressPort progress = mock(TaskProgressPort.class);

    @Test
    void FIN_11은_즐겨찾기를_등록하고_단계를_완료한다() {
        FavoriteService service = mock(FavoriteService.class);
        Fin11FavoriteActionHandler handler = new Fin11FavoriteActionHandler(service, progress);
        ActionRequest request = request(ActionId.FIN_11_FAVORITE,
                Map.of("alias", "딸", "account_number", "123456789012"));

        ActionOutcome outcome = handler.complete(request);

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(service).create("us_1", new FavoriteRequest("딸", null, "123456789012"));
        verify(progress).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void FIN_12는_대표계좌를_변경하고_단계를_완료한다() {
        RepresentativeAccountService service = mock(RepresentativeAccountService.class);
        Fin12MainAccountActionHandler handler = new Fin12MainAccountActionHandler(service, progress);
        ActionRequest request = request(ActionId.FIN_12_MAIN_ACCOUNT, Map.of("account", "ac_2"));

        ActionOutcome outcome = handler.complete(request);

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(service).change("us_1", "ac_2");
        verify(progress).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 필수필드가_없으면_저장하지_않고_누락필드를_반환한다() {
        Fin11FavoriteActionHandler favorite = new Fin11FavoriteActionHandler(mock(FavoriteService.class), progress);
        Fin12MainAccountActionHandler representative = new Fin12MainAccountActionHandler(
                mock(RepresentativeAccountService.class), progress);

        assertThat(favorite.complete(request(ActionId.FIN_11_FAVORITE, Map.of())).missingFields())
                .containsExactly("alias", "account_number");
        assertThat(representative.complete(request(ActionId.FIN_12_MAIN_ACCOUNT, Map.of())).missingFields())
                .containsExactly("account");
    }

    private static ActionRequest request(ActionId actionId, Map<String, Object> fields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), fields, Map.of());
    }
}
