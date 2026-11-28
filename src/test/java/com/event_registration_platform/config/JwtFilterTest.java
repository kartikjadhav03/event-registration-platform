package com.event_registration_platform.config;

import com.event_registration_platform.entity.User;
import com.event_registration_platform.entity.Role;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.util.JwtUtil;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtFilterTest {

    private JwtUtil jwtUtil;
    private UserRepository userRepository;
    private JwtFilter jwtFilter;

    @BeforeEach
    void setUp() {
        jwtUtil = mock(JwtUtil.class);
        userRepository = mock(UserRepository.class);
        jwtFilter = new JwtFilter(jwtUtil, userRepository);

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User createUser(Role role, boolean verified) {
        User user = new User();
        user.setEmail("test@example.com");
        user.setRole(role);
        user.setVerified(verified);
        return user;
    }

    private void executeFilter(String token) throws Exception {
        executeFilter("Bearer " + token, true);
    }

    private void executeFilter(
            String authorizationHeader,
            boolean addHeader
    ) throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        if (addHeader) {
            request.addHeader("Authorization", authorizationHeader);
        }

        FilterChain filterChain = mock(FilterChain.class);

        jwtFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void validTokenAndVerifiedUserShouldAuthenticate() throws Exception {

        User user = createUser(Role.ATTENDEE, true);

        when(jwtUtil.isAccessTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("test@example.com");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));

        executeFilter("valid-token");

        var authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertEquals("test@example.com", authentication.getPrincipal());
        assertTrue(authentication.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ATTENDEE")));
    }

    @Test
    void userNotFoundShouldNotAuthenticate() throws Exception {

        when(jwtUtil.isAccessTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("unknown@example.com");

        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        executeFilter("valid-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void unverifiedUserShouldNotAuthenticate() throws Exception {

        User user = createUser(Role.ATTENDEE, false);

        when(jwtUtil.isAccessTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("test@example.com");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));

        executeFilter("valid-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void changedDatabaseRoleShouldBeUsed() throws Exception {

        User user = createUser(Role.ORGANISER, true);

        when(jwtUtil.isAccessTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("test@example.com");

        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));

        executeFilter("valid-token");

        var authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertNotNull(authentication);
        assertTrue(authentication.getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ORGANISER")));

        verify(jwtUtil, never()).extractRole("valid-token");
    }

    @Test
    void invalidTokenShouldNotAuthenticate() throws Exception {

        when(jwtUtil.isAccessTokenValid("invalid-token"))
                .thenReturn(false);

        executeFilter("invalid-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verify(userRepository, never()).findByEmail(anyString());
    }

    @Test
    void missingAuthorizationHeaderShouldNotAuthenticate()
            throws Exception {

        executeFilter(null, false);

        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verifyNoInteractions(userRepository);
    }

    @Test
    void wrongAuthorizationFormatShouldNotAuthenticate()
            throws Exception {

        executeFilter("InvalidTokenFormat", true);

        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verifyNoInteractions(userRepository);
    }
}