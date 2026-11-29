
package com.event_registration_platform;

import com.event_registration_platform.dto.EventRequest;
import com.event_registration_platform.dto.EventResponse;
import com.event_registration_platform.entity.*;
import com.event_registration_platform.repository.EventRepository;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.service.EventServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EventServiceImplTest {

    private EventRepository eventRepository;
    private UserRepository userRepository;
    private EventServiceImpl eventService;

    private final Long eventId = 4L;
    private final String organiserEmail = "organiser@test.com";

    private static final List<EventStatus> PUBLIC_EVENT_STATUSES =
            List.of(
                    EventStatus.PUBLISHED,
                    EventStatus.ONGOING,
                    EventStatus.COMPLETED
            );

    @BeforeEach
    void setUp() {
        eventRepository = mock(EventRepository.class);
        userRepository = mock(UserRepository.class);

        eventService = new EventServiceImpl(
                eventRepository,
                userRepository
        );
    }

    private User createOrganiser() {
        User user = new User();
        user.setId(1L);
        user.setName("Test Organiser");
        user.setEmail(organiserEmail);
        user.setRole(Role.ORGANISER);
        return user;
    }

    private Event createEvent(User organiser) {
        Event event = new Event();
        event.setId(eventId);
        event.setOrganiser(organiser);
        event.setTitle("Java Backend Workshop");
        event.setDescription("Spring Boot workshop");
        event.setVenue("Pune");
        event.setEventDate(LocalDateTime.now().plusDays(10));
        event.setEndDateTime(LocalDateTime.now().plusDays(10).plusHours(2));
        event.setMaxCapacity(50);
        event.setPrice(new BigDecimal("499.00"));
        event.setStatus(EventStatus.DRAFT);
        event.setFeatured(false);
        event.setDeleted(false);
        return event;
    }

    private EventRequest createRequest() {
        EventRequest request = new EventRequest();
        request.setTitle("Updated Java Workshop");
        request.setDescription("Updated description");
        request.setVenue("Mumbai");
        request.setEventDate(LocalDateTime.now().plusDays(15));
        request.setEndDateTime(LocalDateTime.now().plusDays(15).plusHours(2));
        request.setMaxCapacity(100);
        request.setPrice(new BigDecimal("599.00"));
        return request;
    }

    @Test
    void shouldCreateEventSuccessfully() {
        User organiser = createOrganiser();
        EventRequest request = createRequest();

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(any(Event.class)))
                .thenAnswer(invocation -> {
                    Event event = invocation.getArgument(0);
                    event.setId(eventId);
                    return event;
                });

        EventResponse response =
                eventService.createEvent(request, organiserEmail);

        assertEquals(eventId, response.getId());
        assertEquals("Updated Java Workshop", response.getTitle());
        assertEquals("Mumbai", response.getVenue());
        assertEquals("Test Organiser", response.getOrganiserName());
        assertEquals(request.getEndDateTime(), response.getEndDateTime());

        verify(eventRepository).save(any(Event.class));
    }

    @Test
    void shouldRejectCreationWhenOrganiserDoesNotExist() {
        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.createEvent(createRequest(), organiserEmail)
        );

        assertEquals("User not found", exception.getMessage());

        verify(eventRepository, never()).save(any(Event.class));
    }

    @Test
    void shouldGetPublishedEventSuccessfully() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        )).thenReturn(Optional.of(event));

        EventResponse response = eventService.getEvent(eventId);

        assertEquals(eventId, response.getId());
        assertEquals("Java Backend Workshop", response.getTitle());
        assertEquals("PUBLISHED", response.getStatus());
        assertEquals(event.getEndDateTime(), response.getEndDateTime());

        verify(eventRepository).findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        );
    }

    @Test
    void shouldGetOngoingEventSuccessfully() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.ONGOING);

        when(eventRepository.findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        )).thenReturn(Optional.of(event));

        EventResponse response = eventService.getEvent(eventId);

        assertEquals(EventStatus.ONGOING.name(), response.getStatus());
    }

    @Test
    void shouldGetCompletedEventSuccessfully() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.COMPLETED);

        when(eventRepository.findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        )).thenReturn(Optional.of(event));

        EventResponse response = eventService.getEvent(eventId);

        assertEquals(EventStatus.COMPLETED.name(), response.getStatus());
    }

    @Test
    void shouldRejectGettingDraftEvent() {
        when(eventRepository.findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        )).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.getEvent(eventId)
        );

        assertEquals("Published event not found", exception.getMessage());
    }

    @Test
    void shouldGetAllPublishedEvents() {
        User organiser = createOrganiser();

        Event event1 = createEvent(organiser);
        event1.setStatus(EventStatus.PUBLISHED);

        Event event2 = createEvent(organiser);
        event2.setId(5L);
        event2.setTitle("Spring Boot Seminar");
        event2.setStatus(EventStatus.ONGOING);

        Event event3 = createEvent(organiser);
        event3.setId(6L);
        event3.setTitle("Java Conference");
        event3.setStatus(EventStatus.COMPLETED);

        Pageable pageable = PageRequest.of(0, 10);

        Page<Event> eventPage = new PageImpl<>(
                List.of(event1, event2, event3),
                pageable,
                3
        );

        when(eventRepository.findByDeletedFalseAndStatusIn(
                PUBLIC_EVENT_STATUSES, pageable
        )).thenReturn(eventPage);

        Page<EventResponse> responses =
                eventService.getPublishedEvents(pageable);

        assertEquals(3, responses.getTotalElements());
        assertEquals(1, responses.getTotalPages());

        assertEquals(
                "Java Backend Workshop",
                responses.getContent().get(0).getTitle()
        );

        assertEquals(
                EventStatus.ONGOING.name(),
                responses.getContent().get(1).getStatus()
        );

        assertEquals(
                EventStatus.COMPLETED.name(),
                responses.getContent().get(2).getStatus()
        );

        verify(eventRepository).findByDeletedFalseAndStatusIn(
                PUBLIC_EVENT_STATUSES, pageable
        );
    }

    @Test
    void shouldGetOrganiserEvents() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.findByOrganiserIdAndDeletedFalse(1L))
                .thenReturn(List.of(event));

        List<EventResponse> responses =
                eventService.getMyEvents(organiserEmail);

        assertEquals(1, responses.size());
        assertEquals(eventId, responses.get(0).getId());
    }

    @Test
    void shouldUpdateDraftEventSuccessfully() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        EventRequest request = createRequest();

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response =
                eventService.updateEvent(eventId, request, organiserEmail);

        assertEquals("Updated Java Workshop", response.getTitle());
        assertEquals("Mumbai", response.getVenue());
        assertEquals(100, response.getMaxCapacity());
        assertEquals(new BigDecimal("599.00"), response.getPrice());
        assertEquals(request.getEndDateTime(), response.getEndDateTime());
    }

    @Test
    void shouldRejectUpdatingPublishedEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.updateEvent(
                        eventId, createRequest(), organiserEmail
                )
        );

        assertEquals("Only DRAFT events can be edited", exception.getMessage());

        verify(eventRepository, never()).save(event);
    }

    @Test
    void shouldPublishDraftEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response =
                eventService.publishEvent(eventId, organiserEmail);

        assertEquals(EventStatus.PUBLISHED.name(), response.getStatus());
        verify(eventRepository).save(event);
    }

    @Test
    void shouldRejectPublishingAlreadyPublishedEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.publishEvent(eventId, organiserEmail)
        );

        assertEquals("Only DRAFT events can be published", exception.getMessage());
    }

    @Test
    void shouldUnpublishPublishedEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.PUBLISHED);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response =
                eventService.unpublishEvent(eventId, organiserEmail);

        assertEquals(EventStatus.DRAFT.name(), response.getStatus());
    }

    @Test
    void shouldCancelEventSuccessfully() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response =
                eventService.cancelEvent(eventId, organiserEmail);

        assertEquals(EventStatus.CANCELLED.name(), response.getStatus());
    }

    @Test
    void shouldRejectCancellingCompletedEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.COMPLETED);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.cancelEvent(eventId, organiserEmail)
        );

        assertEquals(
                "Event cannot be cancelled in its current state",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectCancellingAlreadyCancelledEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);
        event.setStatus(EventStatus.CANCELLED);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        assertThrows(
                RuntimeException.class,
                () -> eventService.cancelEvent(eventId, organiserEmail)
        );
    }

    @Test
    void shouldSoftDeleteEvent() {
        User organiser = createOrganiser();
        Event event = createEvent(organiser);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.of(organiser));

        when(eventRepository.save(event)).thenReturn(event);

        eventService.deleteEvent(eventId, organiserEmail);

        assertTrue(event.isDeleted());
        verify(eventRepository).save(event);
    }

    @Test
    void shouldEnableFeaturedEvent() {
        Event event = createEvent(createOrganiser());

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response = eventService.toggleFeatured(eventId);

        assertTrue(response.isFeatured());
    }

    @Test
    void shouldDisableFeaturedEvent() {
        Event event = createEvent(createOrganiser());
        event.setFeatured(true);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response = eventService.toggleFeatured(eventId);

        assertFalse(response.isFeatured());
    }

    @Test
    void shouldRejectModificationByNonOwner() {
        User organiser = createOrganiser();

        User anotherUser = new User();
        anotherUser.setId(2L);
        anotherUser.setEmail("another@test.com");
        anotherUser.setRole(Role.ORGANISER);

        Event event = createEvent(organiser);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail("another@test.com"))
                .thenReturn(Optional.of(anotherUser));

        assertThrows(
                AccessDeniedException.class,
                () -> eventService.updateEvent(
                        eventId, createRequest(), "another@test.com"
                )
        );

        verify(eventRepository, never()).save(event);
    }

    @Test
    void shouldAllowAdminToModifyAnotherOrganisersEvent() {
        User organiser = createOrganiser();

        User admin = new User();
        admin.setId(2L);
        admin.setEmail("admin@test.com");
        admin.setRole(Role.ADMIN);

        Event event = createEvent(organiser);

        when(eventRepository.findByIdAndDeletedFalse(eventId))
                .thenReturn(Optional.of(event));

        when(userRepository.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(admin));

        when(eventRepository.save(event)).thenReturn(event);

        EventResponse response = eventService.updateEvent(
                eventId, createRequest(), "admin@test.com"
        );

        assertEquals("Updated Java Workshop", response.getTitle());
        verify(eventRepository).save(event);
    }

    @Test
    void shouldRejectWhenEventDoesNotExist() {
        when(eventRepository.findByIdAndDeletedFalseAndStatusIn(
                eventId, PUBLIC_EVENT_STATUSES
        )).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.getEvent(eventId)
        );

        assertEquals("Published event not found", exception.getMessage());
    }

    @Test
    void shouldRejectGettingMyEventsWhenUserDoesNotExist() {
        when(userRepository.findByEmail(organiserEmail))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> eventService.getMyEvents(organiserEmail)
        );

        assertEquals("User not found", exception.getMessage());
    }
}
