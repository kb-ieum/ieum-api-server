package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.visit.reservation.ReservationQueryRepository;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record ReservationListResponse(
        List<Reservation> reservations,
        @JsonProperty("pending_visits") List<PendingVisit> pendingVisits
) {
    public static ReservationListResponse from(
            List<ReservationQueryRepository.ReservationListItem> reservations,
            List<ReservationQueryRepository.PendingVisit> pendingVisits
    ) {
        return new ReservationListResponse(
                reservations.stream().map(Reservation::from).toList(),
                pendingVisits.stream().map(PendingVisit::from).toList());
    }

    public record Reservation(
            @JsonProperty("reservation_id") String reservationId,
            String status,
            @JsonProperty("business_type") String businessType,
            @JsonProperty("business_name") String businessName,
            Org org,
            @JsonProperty("visit_datetime") OffsetDateTime visitDatetime,
            @JsonProperty("visit_datetime_display") String visitDatetimeDisplay,
            List<String> preparation,
            @JsonProperty("optimized_yn") boolean optimized,
            @JsonProperty("optimization_reason") String optimizationReason
    ) {
        private static Reservation from(ReservationQueryRepository.ReservationListItem item) {
            OffsetDateTime visitDatetime = item.visitDatetime()
                    .atZoneSameInstant(ZoneId.of("Asia/Seoul"))
                    .toOffsetDateTime();
            return new Reservation(
                    item.reservationId(), item.status(), item.businessType(), item.businessName(),
                    new Org(item.orgId(), item.orgName(), item.address()), visitDatetime,
                    ReservationDraftResponse.dateTimeDisplay(visitDatetime),
                    ReservationDraftResponse.preparations(item.businessType()),
                    item.optimized(), item.optimizationReason());
        }
    }

    public record Org(@JsonProperty("org_id") String orgId, String name, String address) {
    }

    public record PendingVisit(
            @JsonProperty("task_instance_id") String taskInstanceId,
            @JsonProperty("step_progress_id") String stepProgressId,
            @JsonProperty("business_type") String businessType,
            @JsonProperty("business_name") String businessName,
            @JsonProperty("receipt_number") String receiptNumber,
            String description
    ) {
        private static PendingVisit from(ReservationQueryRepository.PendingVisit visit) {
            return new PendingVisit(
                    visit.taskInstanceId(), visit.stepProgressId(), visit.businessType(),
                    visit.businessName(), null, "예약을 아직 안 잡으셨어요");
        }
    }
}
