package com.kbieum.backend.visit.organization;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrganizationSlotGenerationScheduler {

    private final OrganizationSlotGenerator generator;

    @EventListener(ApplicationReadyEvent.class)
    public void generateOnStartup() {
        generator.generateUpcomingSlots();
    }

    @Scheduled(cron = "${app.visit.slot-generation-cron}", zone = "${app.visit.slot-generation-zone}")
    public void generateDaily() {
        generator.generateUpcomingSlots();
    }
}
