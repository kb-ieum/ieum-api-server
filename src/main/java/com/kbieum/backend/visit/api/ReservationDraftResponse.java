package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.visit.reservation.ReservationDraft;
import java.time.DayOfWeek;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

public record ReservationDraftResponse(Draft draft) {

    public static ReservationDraftResponse from(ReservationDraft draft) {
        return new ReservationDraftResponse(Draft.from(draft));
    }

    public record Draft(
            @JsonProperty("task_instance_id") String taskInstanceId,
            @JsonProperty("step_progress_id") String stepProgressId,
            @JsonProperty("business_type") String businessType,
            Org org,
            @JsonProperty("slot_id") String slotId,
            @JsonProperty("visit_datetime") OffsetDateTime visitDatetime,
            @JsonProperty("visit_datetime_display") String visitDatetimeDisplay,
            String source,
            @JsonProperty("optimization_reason") String optimizationReason,
            @JsonProperty("time_estimated") boolean timeEstimated,
            List<String> preparation,
            @JsonProperty("expected_duration_min") int expectedDurationMin,
            @JsonProperty("receipt_number") String receiptNumber
    ) {
        private static Draft from(ReservationDraft draft) {
            return new Draft(
                    draft.taskInstanceId(), draft.stepProgressId(), draft.businessType(),
                    new Org(draft.orgId(), draft.orgName(), draft.orgAddress(), draft.orgLat(), draft.orgLng(),
                            draft.distanceM(), walkingDisplay(draft.distanceM())),
                    draft.slotId(), draft.visitDatetime(), dateTimeDisplay(draft.visitDatetime()),
                    draft.source(), draft.optimizationReason(), draft.timeEstimated(),
                    preparations(draft.businessType()), draft.expectedDurationMin(), draft.receiptNumber()
            );
        }
    }

    public record Org(
            @JsonProperty("org_id") String orgId,
            String name,
            String address,
            double lat,
            double lng,
            @JsonProperty("distance_m") int distanceM,
            @JsonProperty("distance_display") String distanceDisplay
    ) {
    }

    static String dateTimeDisplay(OffsetDateTime value) {
        DayOfWeek day = value.getDayOfWeek();
        String dayText = day.getDisplayName(TextStyle.SHORT, Locale.KOREAN);
        int hour = value.getHour() % 12 == 0 ? 12 : value.getHour() % 12;
        String period = value.getHour() < 12 ? "오전" : "오후";
        String minute = value.getMinute() == 0 ? "" : " " + value.getMinute() + "분";
        return value.format(DateTimeFormatter.ofPattern("M월 d일"))
                + " (" + dayText + ") " + period + " " + hour + "시" + minute;
    }

    private static String walkingDisplay(int distanceM) {
        // 정본 API 예시의 820m → 10분 표시를 그대로 환산한다.
        int minutes = Math.max(1, (int) Math.round(distanceM / 80.0));
        return "걸어서 " + minutes + "분";
    }

    static List<String> preparations(String businessType) {
        if ("FR-S-FIN-09".equals(businessType)) {
            return List.of("신분증", "소득을 확인할 수 있는 서류");
        }
        return List.of("신분증");
    }
}
