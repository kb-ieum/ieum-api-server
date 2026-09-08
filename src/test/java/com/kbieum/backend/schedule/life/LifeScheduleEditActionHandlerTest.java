package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LifeScheduleEditActionHandlerTest {

    private final LifeScheduleService service = mock(LifeScheduleService.class);
    private final TaskProgressPort taskProgressPort = mock(TaskProgressPort.class);
    private final LifeScheduleEditActionHandler handler =
            new LifeScheduleEditActionHandler(service, taskProgressPort);

    @Test
    void LIFE_04는_전달된_일정값만_수정하고_단계를_완료한다() {
        ActionOutcome outcome = handler.complete(request(Map.of(
                "schedule", "sc_hospital_01",
                "operation", "update",
                "title", "정형외과 진료",
                "date", "2099-09-16",
                "time", "15:00",
                "place", "ad_hospital")));

        assertThat(handler.supports()).isEqualTo(ActionId.LIFE_04_SCHEDULE_EDIT);
        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        ArgumentCaptor<SchedulePatchRequest> patch =
                ArgumentCaptor.forClass(SchedulePatchRequest.class);
        verify(service).update(org.mockito.ArgumentMatchers.eq("us_1"),
                org.mockito.ArgumentMatchers.eq("sc_hospital_01"), patch.capture());
        assertThat(patch.getValue().title()).isEqualTo("정형외과 진료");
        assertThat(patch.getValue().eventDate()).isEqualTo(LocalDate.of(2099, 9, 16));
        assertThat(patch.getValue().eventTime().stringValue()).isEqualTo("15:00");
        assertThat(patch.getValue().address().stringValue()).isEqualTo("ad_hospital");
        verify(taskProgressPort).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void null인_선택필드는_변경값으로_보지않는다() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("schedule", "sc_1");
        fields.put("operation", "update");
        fields.put("title", "병원 진료");
        fields.put("date", null);
        fields.put("time", null);
        fields.put("place", null);

        ActionOutcome outcome = handler.complete(request(fields));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        ArgumentCaptor<SchedulePatchRequest> patch =
                ArgumentCaptor.forClass(SchedulePatchRequest.class);
        verify(service).update(org.mockito.ArgumentMatchers.eq("us_1"),
                org.mockito.ArgumentMatchers.eq("sc_1"), patch.capture());
        assertThat(patch.getValue().eventDate()).isNull();
        assertThat(patch.getValue().eventTime()).isNull();
        assertThat(patch.getValue().address()).isNull();
    }

    @Test
    void 삭제하면_저장소의_연쇄삭제를_사용하고_단계를_완료한다() {
        ActionOutcome outcome = handler.complete(request(Map.of(
                "schedule", "sc_1", "operation", "delete")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(service).delete("us_1", "sc_1");
        verify(taskProgressPort).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 수정값이_없으면_입력을_다시_요청한다() {
        ActionOutcome outcome = handler.complete(request(Map.of(
                "schedule", "sc_1", "operation", "update")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.AWAITING_INPUT);
        assertThat(outcome.missingFields()).containsExactlyElementsOf(
                java.util.List.of("title", "date", "time", "place"));
        verifyNoInteractions(service, taskProgressPort);
    }

    @Test
    void 일정이_없거나_다른_사용자의_일정이면_FAILED를_반환한다() {
        when(service.update(org.mockito.ArgumentMatchers.eq("us_1"),
                org.mockito.ArgumentMatchers.eq("sc_other"), any()))
                .thenThrow(new ApiException(ErrorCode.NOT_FOUND, "일정을 찾을 수 없습니다"));

        ActionOutcome outcome = handler.complete(request(Map.of(
                "schedule", "sc_other", "operation", "update", "title", "변경")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        verifyNoInteractions(taskProgressPort);
    }

    @Test
    void 필수필드가_없으면_입력을_다시_요청한다() {
        ActionOutcome outcome = handler.complete(request(Map.of()));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.AWAITING_INPUT);
        assertThat(outcome.missingFields()).containsExactly("schedule", "operation");
    }

    private static ActionRequest request(Map<String, Object> fields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), fields, Map.of());
    }
}
