
package com.event_registration_platform.scheduler;

import com.event_registration_platform.entity.EventStatus;
import com.event_registration_platform.repository.EventRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class EventStatusScheduler {

    private final EventRepository eventRepository;

    public EventStatusScheduler(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void updateEventStatuses() {

        LocalDateTime currentTime = LocalDateTime.now();

        int ongoingEvents = eventRepository.updateEventStatus(
                EventStatus.PUBLISHED,
                EventStatus.ONGOING,
                currentTime
        );

        int completedEvents = eventRepository.updateEventStatusByEndTime(
                EventStatus.ONGOING,
                EventStatus.COMPLETED,
                currentTime
        );
    }
}
