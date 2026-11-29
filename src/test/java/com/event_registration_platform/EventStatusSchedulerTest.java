
package com.event_registration_platform;

import com.event_registration_platform.entity.EventStatus;
import com.event_registration_platform.repository.EventRepository;
import com.event_registration_platform.scheduler.EventStatusScheduler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EventStatusSchedulerTest {

    private EventRepository eventRepository;
    private EventStatusScheduler eventStatusScheduler;

    @BeforeEach
    void setUp() {
        eventRepository = mock(EventRepository.class);
        eventStatusScheduler = new EventStatusScheduler(eventRepository);
    }

    @Test
    void shouldUpdatePublishedEventsToOngoing() {

        when(eventRepository.updateEventStatus(
                eq(EventStatus.PUBLISHED),
                eq(EventStatus.ONGOING),
                any(LocalDateTime.class)
        )).thenReturn(2);

        when(eventRepository.updateEventStatusByEndTime(
                eq(EventStatus.ONGOING),
                eq(EventStatus.COMPLETED),
                any(LocalDateTime.class)
        )).thenReturn(0);

        eventStatusScheduler.updateEventStatuses();

        verify(eventRepository).updateEventStatus(
                eq(EventStatus.PUBLISHED),
                eq(EventStatus.ONGOING),
                any(LocalDateTime.class)
        );
    }

    @Test
    void shouldUpdateOngoingEventsToCompleted() {

        when(eventRepository.updateEventStatus(
                eq(EventStatus.PUBLISHED),
                eq(EventStatus.ONGOING),
                any(LocalDateTime.class)
        )).thenReturn(0);

        when(eventRepository.updateEventStatusByEndTime(
                eq(EventStatus.ONGOING),
                eq(EventStatus.COMPLETED),
                any(LocalDateTime.class)
        )).thenReturn(3);

        eventStatusScheduler.updateEventStatuses();

        verify(eventRepository).updateEventStatusByEndTime(
                eq(EventStatus.ONGOING),
                eq(EventStatus.COMPLETED),
                any(LocalDateTime.class)
        );
    }

    @Test
    void shouldExecuteBothStatusUpdates() {

        eventStatusScheduler.updateEventStatuses();

        verify(eventRepository, times(1)).updateEventStatus(
                eq(EventStatus.PUBLISHED),
                eq(EventStatus.ONGOING),
                any(LocalDateTime.class)
        );

        verify(eventRepository, times(1)).updateEventStatusByEndTime(
                eq(EventStatus.ONGOING),
                eq(EventStatus.COMPLETED),
                any(LocalDateTime.class)
        );
    }
}
