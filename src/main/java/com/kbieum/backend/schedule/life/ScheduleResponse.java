package com.kbieum.backend.schedule.life;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class ScheduleResponse {

    private ScheduleResponse() {
    }

    public record ListResponse(List<Item> schedules) {
    }

    public record Item(
            @JsonProperty("schedule_id") String scheduleId,
            String title,
            String category,
            String source,
            @JsonProperty("event_date") LocalDate eventDate,
            @JsonProperty("event_time") String eventTime,
            @JsonProperty("event_datetime_display") String eventDatetimeDisplay,
            Address address,
            Notification notification
    ) {
    }

    public record Detail(
            @JsonProperty("schedule_id") String scheduleId,
            String title,
            String category,
            String source,
            @JsonProperty("event_date") LocalDate eventDate,
            @JsonProperty("event_time") String eventTime,
            @JsonProperty("event_datetime_display") String eventDatetimeDisplay,
            Address address,
            Notification notification,
            @JsonProperty("created_at") OffsetDateTime createdAt
    ) {
    }

    public record Address(
            @JsonProperty("address_id") String addressId,
            @JsonProperty("address_text") String addressText,
            Double lat,
            Double lng
    ) {
    }

    public record Notification(
            @JsonProperty("scheduled_at") OffsetDateTime scheduledAt,
            boolean sent
    ) {
    }
}
