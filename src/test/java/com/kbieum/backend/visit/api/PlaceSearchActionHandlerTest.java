package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.visit.organization.BranchSearchContextStore;
import com.kbieum.backend.visit.reservation.ReservationDraftService;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlaceSearchActionHandlerTest {

    @Mock
    private BranchSearchContextStore searchContextStore;
    @Mock
    private ReservationDraftService draftService;

    private PlaceSearchActionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new PlaceSearchActionHandler(searchContextStore, draftService);
    }

    @Test
    void 선택한_지점의_가장_이른_연속슬롯으로_초안을_생성하거나_변경한다() {
        var context = new BranchSearchContextStore.SearchContext(37.5, 127.0, Set.of("org_1"));
        when(searchContextStore.find("user_1")).thenReturn(Optional.of(context));

        ActionOutcome outcome = handler.complete(request(Map.of("selected_org_id", "org_1")));

        assertThat(handler.supports()).isEqualTo(ActionId.PLACE_SEARCH);
        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(draftService).selectOrganization(
                "user_1", "cs_1", "ti_1", new ProgressId("pg_1"), "org_1", 37.5, 127.0);
    }

    @Test
    void 선택값이_없으면_selected_org_id를_요청한다() {
        ActionOutcome outcome = handler.complete(request(Map.of()));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.AWAITING_INPUT);
        assertThat(outcome.missingFields()).containsExactly("selected_org_id");
        verifyNoInteractions(searchContextStore, draftService);
    }

    @Test
    void 직전_지점목록의_후보가_아니면_대화_실패로_반환한다() {
        when(searchContextStore.find("user_1")).thenReturn(Optional.of(
                new BranchSearchContextStore.SearchContext(37.5, 127.0, Set.of("org_1"))));

        ActionOutcome outcome = handler.complete(request(Map.of("selected_org_id", "org_other")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        verifyNoInteractions(draftService);
    }

    @Test
    void 선택한_지점에_연속슬롯이_없으면_대화_실패로_반환한다() {
        when(searchContextStore.find("user_1")).thenReturn(Optional.of(
                new BranchSearchContextStore.SearchContext(37.5, 127.0, Set.of("org_1"))));
        when(draftService.selectOrganization(
                "user_1", "cs_1", "ti_1", new ProgressId("pg_1"), "org_1", 37.5, 127.0))
                .thenThrow(new ApiException(ErrorCode.SLOT_UNAVAILABLE, "슬롯 없음"));

        ActionOutcome outcome = handler.complete(request(Map.of("selected_org_id", "org_1")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        assertThat(outcome.message()).contains("예약 가능한 시간이 없어요");
    }

    private static ActionRequest request(Map<String, Object> fields) {
        return new ActionRequest(
                "user_1", "device_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), fields, Map.of());
    }
}
