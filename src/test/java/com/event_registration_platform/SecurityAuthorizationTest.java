
package com.event_registration_platform;

import com.event_registration_platform.config.JwtFilter;
import com.event_registration_platform.config.SecurityConfig;
import com.event_registration_platform.controller.EventController;
import com.event_registration_platform.entity.User;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.service.EventService;
import com.event_registration_platform.util.JwtUtil;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EventController.class)
@Import(SecurityConfig.class)
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void unauthenticatedUserShouldReceive401() throws Exception {

        mockMvc.perform(get("/api/events/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ATTENDEE")
    void attendeeShouldReceive403ForOrganiserEndpoint() throws Exception {

        mockMvc.perform(get("/api/events/my"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ORGANISER")
    void organiserShouldAccessMyEvents() throws Exception {

        mockMvc.perform(get("/api/events/my"))
                .andExpect(status().isOk());
    }
}
