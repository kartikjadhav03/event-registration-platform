package com.event_registration_platform;

import com.event_registration_platform.entity.*;
import com.event_registration_platform.exception.ConflictException;
import com.event_registration_platform.repository.EventRepository;
import com.event_registration_platform.repository.RegistrationRepository;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.service.RegistrationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.springframework.test.annotation.DirtiesContext;



import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RegistrationConcurrencyIntegrationTest {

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
    private RegistrationService registrationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    private Long eventId;
    private List<String> attendeeEmails;

    @BeforeEach
    void setUp() {
        registrationRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        User organiser = createUser("organiser@test.com", Role.ORGANISER);

        Event event = new Event();
        event.setOrganiser(organiser);
        event.setTitle("Concurrency Test Event");
        event.setVenue("Test Venue");
        event.setEventDate(LocalDateTime.now().plusDays(2));
        event.setMaxCapacity(2);
        event.setPrice(BigDecimal.ZERO);
        event.setStatus(EventStatus.PUBLISHED);

        eventId = eventRepository.saveAndFlush(event).getId();

        attendeeEmails = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {
            String email = "attendee" + i + "@test.com";
            createUser(email, Role.ATTENDEE);
            attendeeEmails.add(email);
        }
    }

    private User createUser(String email, Role role) {
        User user = new User();
        user.setName("Test User");
        user.setEmail(email);
        user.setPassword("test-password");
        user.setRole(role);
        user.setVerified(true);

        return userRepository.saveAndFlush(user);
    }

    @Test
    void concurrentRegistrationsShouldNeverExceedEventCapacity()
            throws Exception {

        int numberOfRequests = attendeeEmails.size();

        ExecutorService executor =
                Executors.newFixedThreadPool(numberOfRequests);

        CountDownLatch ready = new CountDownLatch(numberOfRequests);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();

        try {
            for (String email : attendeeEmails) {
                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new TimeoutException(
                                "Concurrent registration start timed out"
                        );
                    }

                    try {
                        registrationService.registerForEvent(eventId, email);
                        return true;
                    } catch (ConflictException exception) {
                        return false;
                    }
                }));
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "All registration requests should be ready"
            );

            start.countDown();

            int successfulRegistrations = 0;

            for (Future<Boolean> future : futures) {
                if (future.get(30, TimeUnit.SECONDS)) {
                    successfulRegistrations++;
                }
            }

            long actualRegisteredCount =
                    registrationRepository.countByEventIdAndStatus(
                            eventId,
                            RegistrationStatus.REGISTERED
                    );

            assertEquals(2, successfulRegistrations);
            assertEquals(2, actualRegisteredCount);

        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }
}
