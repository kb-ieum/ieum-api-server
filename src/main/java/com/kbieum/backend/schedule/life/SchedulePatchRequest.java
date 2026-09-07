package com.kbieum.backend.schedule.life;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;

public record SchedulePatchRequest(
        String title,
        String category,
        @JsonProperty("event_date") LocalDate eventDate,
        @JsonProperty("event_time") JsonNode eventTime,
        JsonNode address
) {
    boolean hasChanges() {
        return title != null || category != null || eventDate != null
                || eventTime != null || address != null;
    }
}
