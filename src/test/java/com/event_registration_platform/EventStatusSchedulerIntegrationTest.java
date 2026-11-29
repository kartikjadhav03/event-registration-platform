
package com.event_registration_platform;

import com.event_registration_platform.entity.*;
import com.event_registration_platform.repository.EventRepository;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.scheduler.EventStatusScheduler;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Testcontainers
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EventStatusSchedulerIntegrationTest {

    @Container
    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventStatusScheduler eventStatusScheduler;

    @Autowired
    private EntityManager entityManager;

    private User organiser;

    @BeforeEach
    void setUp() {
        eventRepository.deleteAll();
        userRepository.deleteAll();

        organiser = new User();
        organiser.setName("Test Organiser");
        organiser.setEmail("organiser@test.com");
        organiser.setPassword("test-password");
        organiser.setRole(Role.ORGANISER);
        organiser.setVerified(true);

        organiser = userRepository.saveAndFlush(organiser);
    }

    private Event createEvent(
            String title,
            EventStatus status,
            LocalDateTime startTime,
            LocalDateTime endTime,
            boolean deleted
    ) {
        Event event = new Event();

        event.setOrganiser(organiser);
        event.setTitle(title);
        event.setDescription("Scheduler integration test");
        event.setVenue("Pune");
        event.setEventDate(startTime);
        event.setEndDateTime(endTime);
        event.setMaxCapacity(50);
        event.setPrice(BigDecimal.ZERO);
        event.setStatus(status);
        event.setDeleted(deleted);

        return eventRepository.saveAndFlush(event);
    }

    @Test
    void shouldChangePublishedEventToOngoing() {

        Event event = createEvent(
                "Due Published Event",
                EventStatus.PUBLISHED,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().plusHours(2),
                false
        );

        eventStatusScheduler.updateEventStatuses();

        entityManager.clear();

        Event updatedEvent =
                eventRepository.findById(event.getId()).orElseThrow();

        assertEquals(EventStatus.ONGOING, updatedEvent.getStatus());
    }

    @Test
    void shouldChangeOngoingEventToCompleted() {

        Event event = createEvent(
                "Completed Event",
                EventStatus.ONGOING,
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().minusHours(1),
                false
        );

        eventStatusScheduler.updateEventStatuses();

        entityManager.clear();

        Event updatedEvent =
                eventRepository.findById(event.getId()).orElseThrow();

        assertEquals(EventStatus.COMPLETED, updatedEvent.getStatus());
    }

    @Test
    void shouldNotChangeFuturePublishedEvents() {

        Event event = createEvent(
                "Future Event",
                EventStatus.PUBLISHED,
                LocalDateTime.now().plusHours(2),
                LocalDateTime.now().plusHours(4),
                false
        );

        eventStatusScheduler.updateEventStatuses();

        entityManager.clear();

        Event updatedEvent =
                eventRepository.findById(event.getId()).orElseThrow();

        assertEquals(EventStatus.PUBLISHED, updatedEvent.getStatus());
    }

    @Test
    void shouldNotChangeDraftCancelledOrDeletedEvents() {

        Event draftEvent = createEvent(
                "Draft Event",
                EventStatus.DRAFT,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusHours(1),
                false
        );

        Event cancelledEvent = createEvent(
                "Cancelled Event",
                EventStatus.CANCELLED,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusHours(1),
                false
        );

        Event deletedEvent = createEvent(
                "Deleted Event",
                EventStatus.PUBLISHED,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().plusHours(2),
                true
        );

        eventStatusScheduler.updateEventStatuses();

        entityManager.clear();

        assertEquals(
                EventStatus.DRAFT,
                eventRepository.findById(draftEvent.getId())
                        .orElseThrow().getStatus()
        );

        assertEquals(
                EventStatus.CANCELLED,
                eventRepository.findById(cancelledEvent.getId())
                        .orElseThrow().getStatus()
        );

        assertEquals(
                EventStatus.PUBLISHED,
                eventRepository.findById(deletedEvent.getId())
                        .orElseThrow().getStatus()
        );
    }
}
