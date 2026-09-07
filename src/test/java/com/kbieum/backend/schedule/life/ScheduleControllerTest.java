package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ScheduleControllerTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    @Mock
    private LifeScheduleService service;

    @InjectMocks
    private ScheduleController controller;

    private final Principal principal = () -> "user_1";

    @Test
    void 일정목록을_인증사용자와_from으로_조회한다() {
        LocalDate from = LocalDate.of(2099, 9, 8);
        ScheduleResponse.ListResponse expected = new ScheduleResponse.ListResponse(List.of());
        when(service.findAll("user_1", from)).thenReturn(expected);

        assertThat(controller.getSchedules(principal, from)).isSameAs(expected);
    }

    @Test
    void 일정상세를_인증사용자범위에서_조회한다() {
        ScheduleResponse.Detail expected = org.mockito.Mockito.mock(ScheduleResponse.Detail.class);
        when(service.findOne("user_1", "sc_1")).thenReturn(expected);

        assertThat(controller.getSchedule(principal, "sc_1")).isSameAs(expected);
    }

    @Test
    void 일정수정은_갱신된전체응답을_반환한다() {
        SchedulePatchRequest request = new SchedulePatchRequest(
                "정형외과", null, null, null, null);
        ScheduleResponse.Detail expected = org.mockito.Mockito.mock(ScheduleResponse.Detail.class);
        when(service.update("user_1", "sc_1", request)).thenReturn(expected);

        assertThat(controller.updateSchedule(principal, "sc_1", request)).isSameAs(expected);
    }

    @Test
    void 일정삭제는_204를_반환한다() {
        var response = controller.deleteSchedule(principal, "sc_1");

        assertThat(response.getStatusCode().value()).isEqualTo(204);
        assertThat(response.getBody()).isNull();
        verify(service).delete("user_1", "sc_1");
    }

    @Test
    void 일정시각은_Spring_Boot4_JSON노드로_역직렬화된다() throws Exception {
        SchedulePatchRequest request = JSON.readValue("""
                {"event_time":"15:00"}
                """, SchedulePatchRequest.class);

        assertThat(request.eventTime().isString()).isTrue();
        assertThat(request.eventTime().stringValue()).isEqualTo("15:00");
    }
}
