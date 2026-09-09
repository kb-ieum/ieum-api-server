package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.port.TurnResumePort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.visit.api.ReservationAcceptedResponse;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationCommandRepository repository;
    @Mock
    private ReservationDraftService draftService;
    @Mock
    private TaskProgressPort taskProgressPort;
    @Mock
    private TurnResumePort turnResumePort;
    @Mock
    private SessionStore sessionStore;

    private ReservationService service;

    @BeforeEach
    void setUp() {
        service = new ReservationService(repository, draftService, taskProgressPort, turnResumePort, sessionStore);
        ReflectionTestUtils.setField(service, "slotUnitMinutes", 30);
        ReflectionTestUtils.setField(service, "pollAfterMs", 500L);
    }

    @Test
    void 대출상담은_연속된_두슬롯을_한번에_차감하고_예약한다() {
        var context = context();
        ReservationDraft draft = draft();
        List<OrganizationSlot> slots = List.of(slot("sl_1", 9, 0, 1), slot("sl_2", 9, 30, 1));
        when(repository.findContext("user_1", "pg_1")).thenReturn(context);
        when(repository.findExisting("user_1", "pg_1")).thenReturn(null);
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(draft));
        when(repository.lockConsecutiveSlots("org_1", "sl_1", 2)).thenReturn(slots);
        when(repository.decrementAvailability(slots)).thenReturn(2);
        when(turnResumePort.resume(any(), any(), any())).thenReturn("rq_1");
        Session session = mock(Session.class);
        when(sessionStore.find("cs_1")).thenReturn(Optional.of(session));

        ReservationAcceptedResponse response = service.confirm("user_1", "pg_1", "org_1", "sl_1");

        assertThat(response).isEqualTo(new ReservationAcceptedResponse("rq_1", 500));
        verify(repository).insert("user_1", "pg_1", "FR-S-FIN-09", draft.visitDatetime(),
                false, null, slots);
        verify(taskProgressPort).completeStep(new ProgressId("pg_1"));
        verify(draftService).clearForUser("user_1");
        verify(session).setInProgressQueueItemId(null);
    }

    @Test
    void 같은_단계로_재요청하면_기존예약응답만_다시만든다() {
        when(repository.findContext("user_1", "pg_1")).thenReturn(context());
        when(repository.findExisting("user_1", "pg_1")).thenReturn(
                new ReservationCommandRepository.ExistingReservation(
                        "rs_1", OffsetDateTime.parse("2026-09-15T00:00:00Z"), "울진지점"));
        when(turnResumePort.resume(any(), any(), any())).thenReturn("rq_repeat");

        ReservationAcceptedResponse response = service.confirm("user_1", "pg_1", "org_1", "sl_1");

        assertThat(response.requestId()).isEqualTo("rq_repeat");
        verify(repository, never()).decrementAvailability(any());
        verify(taskProgressPort, never()).completeStep(any());
        verify(turnResumePort).resume(any(), any(), argThat(outcome ->
                outcome.message().contains("9월 15일 오전 9시")));
    }

    @Test
    void 슬롯잠금_대기중_같은단계가_확정되면_슬롯을_다시차감하지않는다() {
        List<OrganizationSlot> slots = List.of(slot("sl_1", 9, 0, 1), slot("sl_2", 9, 30, 1));
        when(repository.findContext("user_1", "pg_1")).thenReturn(context());
        when(repository.findExisting("user_1", "pg_1"))
                .thenReturn(null)
                .thenReturn(new ReservationCommandRepository.ExistingReservation(
                        "rs_1", OffsetDateTime.parse("2026-09-15T09:00:00+09:00"), "울진지점"));
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(draft()));
        when(repository.lockConsecutiveSlots("org_1", "sl_1", 2)).thenReturn(slots);
        when(turnResumePort.resume(any(), any(), any())).thenReturn("rq_repeat");

        ReservationAcceptedResponse response = service.confirm("user_1", "pg_1", "org_1", "sl_1");

        assertThat(response.requestId()).isEqualTo("rq_repeat");
        verify(repository, never()).decrementAvailability(any());
        verify(repository, never()).insert(any(), any(), any(), any(),
                org.mockito.ArgumentMatchers.anyBoolean(), any(), any());
        verify(taskProgressPort, never()).completeStep(any());
    }

    @Test
    void 뒤슬롯이_차있으면_예약하지않고_초안을_다음시간으로_옮긴다() {
        List<OrganizationSlot> slots = List.of(slot("sl_1", 9, 0, 1), slot("sl_2", 9, 30, 0));
        when(repository.findContext("user_1", "pg_1")).thenReturn(context());
        when(repository.findExisting("user_1", "pg_1")).thenReturn(null);
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(draft()));
        when(repository.lockConsecutiveSlots("org_1", "sl_1", 2)).thenReturn(slots);

        assertThatThrownBy(() -> service.confirm("user_1", "pg_1", "org_1", "sl_1"))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
        verify(draftService).moveToNextAvailable("user_1", "org_1", "sl_1");
        verify(repository, never()).insert(any(), any(), any(), any(),
                org.mockito.ArgumentMatchers.anyBoolean(), any(), any());
    }

    @Test
    void 예약취소는_점유한_모든슬롯을_복원하고_상태를_바꾼다() {
        when(repository.lockCancellation("user_1", "rs_1")).thenReturn(
                new ReservationCommandRepository.CancellationContext(
                        "reserved", "cs_1", new ActionProgressId("ap_1")));
        when(turnResumePort.resume(any(), any(), any())).thenReturn("rq_cancel");

        assertThat(service.cancel("user_1", "rs_1"))
                .isEqualTo(new ReservationAcceptedResponse("rq_cancel", 500));
        verify(repository).restoreAvailability("rs_1");
        verify(repository).markCancelled("rs_1");
    }

    @Test
    void 이미_취소된_예약은_슬롯을_다시_복원하지않는다() {
        when(repository.lockCancellation("user_1", "rs_1")).thenReturn(
                new ReservationCommandRepository.CancellationContext(
                        "cancelled", "cs_1", new ActionProgressId("ap_1")));
        when(turnResumePort.resume(any(), any(), any())).thenReturn("rq_cancelled");

        service.cancel("user_1", "rs_1");

        verify(repository, never()).restoreAvailability("rs_1");
        verify(repository, never()).markCancelled("rs_1");
    }

    @Test
    void 완료된_예약은_취소할수없다() {
        when(repository.lockCancellation("user_1", "rs_1")).thenReturn(
                new ReservationCommandRepository.CancellationContext(
                        "completed", "cs_1", new ActionProgressId("ap_1")));

        assertThatThrownBy(() -> service.cancel("user_1", "rs_1"))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.RESERVATION_ALREADY_CANCELLED);
        verify(repository, never()).restoreAvailability("rs_1");
        verify(repository, never()).markCancelled("rs_1");
        verify(turnResumePort, never()).resume(any(), any(), any());
    }

    private static ReservationCommandRepository.ReservationContext context() {
        return new ReservationCommandRepository.ReservationContext(
                "cs_1", "FR-S-FIN-09", 45, new ActionProgressId("ap_1"));
    }

    private static ReservationDraft draft() {
        return new ReservationDraft(
                "user_1", "cs_1", "ti_1", "pg_1", "FR-S-FIN-09", "대출 상담 예약",
                45, null, 37, 127, "org_1", "울진지점", "울진 주소", 37, 127,
                10, "sl_1", OffsetDateTime.parse("2026-09-15T09:00:00+09:00"),
                "auto_nearest", null, false
        );
    }

    private static OrganizationSlot slot(String id, int hour, int minute, int available) {
        LocalTime start = LocalTime.of(hour, minute);
        return new OrganizationSlot(id, "org_1", LocalDate.of(2026, 9, 15),
                start, start.plusMinutes(30), available);
    }
}
