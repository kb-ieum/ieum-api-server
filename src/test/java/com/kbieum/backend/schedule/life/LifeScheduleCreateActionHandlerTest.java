package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AddressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LifeScheduleCreateActionHandlerTest {

    @Mock
    private LifeScheduleRepository repository;

    @Mock
    private AddressPort addressPort;

    private LifeScheduleCreateActionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new LifeScheduleCreateActionHandler(repository, addressPort);
    }

    @Test
    void LIFE_01_일정을_수동으로_등록한다() {
        org.mockito.Mockito.when(addressPort.findById("ad_hospital"))
                .thenReturn(Optional.of(new AddressPort.AddressView(
                        "ad_hospital", "○○정형외과", 37.5, 127.0)));
        ActionRequest request = request(Map.of(
                "title", "병원",
                "date", "2099-09-15",
                "time", "15:30",
                "place", "ad_hospital"));

        ActionOutcome outcome = handler.complete(request);

        assertThat(handler.supports()).isEqualTo(ActionId.LIFE_01_SCHEDULE);
        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertThat(outcome.message()).isEqualTo(
                "네, 적어뒀어요. 다녀오시고 좀 어떠신지도 알려주세요.");
        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        verify(repository).createManual(
                id.capture(), org.mockito.ArgumentMatchers.eq("us_1"),
                org.mockito.ArgumentMatchers.eq("병원"),
                org.mockito.ArgumentMatchers.eq(LocalDate.of(2099, 9, 15)),
                org.mockito.ArgumentMatchers.eq(LocalTime.of(15, 30)),
                org.mockito.ArgumentMatchers.eq("ad_hospital"));
        assertThat(id.getValue()).startsWith("sc_");
    }

    @Test
    void 동일한_action은_동일한_일정ID를_사용한다() {
        ActionRequest request = request(Map.of("title", "병원", "date", "2099-09-15"));

        handler.complete(request);
        handler.complete(request);

        ArgumentCaptor<String> ids = ArgumentCaptor.forClass(String.class);
        verify(repository, org.mockito.Mockito.times(2)).createManual(
                ids.capture(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertThat(ids.getAllValues()).containsExactly(ids.getAllValues().getFirst(), ids.getAllValues().getFirst());
    }

    @Test
    void 필수필드가_없으면_저장하지않고_누락필드를_반환한다() {
        ActionOutcome outcome = handler.complete(request(Map.of()));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.AWAITING_INPUT);
        assertThat(outcome.missingFields()).containsExactly("title", "date");
    }

    @Test
    void 잘못된_날짜는_VALIDATION_ERROR다() {
        assertThatThrownBy(() -> handler.complete(
                request(Map.of("title", "병원", "date", "9월 15일"))))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    private static ActionRequest request(Map<String, Object> fields) {
        return new ActionRequest(
                "us_1", "dev_1", "cs_1", new ActionProgressId("ap_life_01"),
                "ti_life_01", new ProgressId("pg_life_01"), fields, Map.of());
    }
}
