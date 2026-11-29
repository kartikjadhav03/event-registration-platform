
package com.event_registration_platform;

import com.event_registration_platform.dto.*;
import com.event_registration_platform.entity.RefreshToken;
import com.event_registration_platform.entity.Role;
import com.event_registration_platform.entity.User;
import com.event_registration_platform.repository.RefreshTokenRepository;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.service.*;
import com.event_registration_platform.util.JwtUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailService emailService;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private PasswordResetService passwordResetService;

    @InjectMocks
    private UserServiceImpl userService;

    private User createUser() {
        User user = new User();
        user.setId(1L);
        user.setName("Kartik");
        user.setEmail("kartik@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.ATTENDEE);
        user.setVerified(true);
        return user;
    }

    private String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void stubTokenGeneration(
            String email,
            String accessToken,
            String refreshToken) {

        when(jwtUtil.generateToken(email, "ATTENDEE"))
                .thenReturn(accessToken);

        when(jwtUtil.generateRefreshToken(email))
                .thenReturn(refreshToken);

        when(jwtUtil.extractExpiration(refreshToken))
                .thenReturn(Date.from(
                        java.time.Instant.now().plusSeconds(604800)
                ));
    }

    private RefreshToken createRefreshSession(
            User user,
            String token,
            boolean revoked) {

        RefreshToken session = new RefreshToken();
        session.setId(1L);
        session.setUser(user);
        session.setTokenHash(hashToken(token));
        session.setCreatedAt(LocalDateTime.now());
        session.setExpiresAt(LocalDateTime.now().plusDays(7));
        session.setRevoked(revoked);

        return session;
    }

    // ---------------------------------------------------------
    // REGISTRATION TESTS
    // ---------------------------------------------------------

    @Test
    void registerUserSuccessfully() {
        RegisterRequest request = new RegisterRequest(
                "Kartik", "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(request.getPassword()))
                .thenReturn("encoded-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDTO response = userService.registerUser(request);

        assertEquals("Kartik", response.getName());
        assertEquals("kartik@gmail.com", response.getEmail());
        assertEquals("ATTENDEE", response.getRole());

        verify(passwordEncoder).encode("Password123");
        verify(emailService).sendVerificationEmail(
                eq("kartik@gmail.com"), anyString()
        );
    }

    @Test
    void registerExistingUnverifiedUser() {
        User user = createUser();
        user.setVerified(false);

        RegisterRequest request = new RegisterRequest(
                "New Name", "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user)).thenReturn(user);

        UserResponseDTO response = userService.registerUser(request);

        assertEquals("Kartik", response.getName());
        assertNotNull(user.getVerificationToken());
        assertNotNull(user.getVerificationTokenExpiry());

        verify(emailService).sendVerificationEmail(
                eq(user.getEmail()), anyString()
        );
    }

    @Test
    void registerExistingVerifiedUserThrowsException() {
        User user = createUser();

        RegisterRequest request = new RegisterRequest(
                "Kartik", "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.registerUser(request)
        );

        assertEquals("Email already registered", exception.getMessage());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    // ---------------------------------------------------------
    // EMAIL VERIFICATION TESTS
    // ---------------------------------------------------------

    @Test
    void verifyEmailSuccessfully() {
        User user = createUser();
        user.setVerified(false);
        user.setVerificationToken("valid-token");
        user.setVerificationTokenExpiry(
                LocalDateTime.now().plusMinutes(10)
        );

        when(userRepository.findByVerificationToken("valid-token"))
                .thenReturn(Optional.of(user));

        String response = userService.verifyEmail("valid-token");

        assertEquals("Email verified successfully", response);
        assertTrue(user.isVerified());
        assertNull(user.getVerificationToken());
        assertNull(user.getVerificationTokenExpiry());

        verify(userRepository).save(user);
    }

    @Test
    void verifyEmailWithInvalidToken() {
        when(userRepository.findByVerificationToken("wrong-token"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.verifyEmail("wrong-token")
        );

        assertEquals("Invalid token", exception.getMessage());
    }

    @Test
    void verifyEmailWithExpiredToken() {
        User user = createUser();
        user.setVerificationTokenExpiry(
                LocalDateTime.now().minusMinutes(5)
        );

        when(userRepository.findByVerificationToken("expired-token"))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.verifyEmail("expired-token")
        );

        assertEquals("Token expired", exception.getMessage());

        verify(userRepository, never()).save(any());
    }

    @Test
    void verifyEmailWithNullExpiry() {
        User user = createUser();
        user.setVerified(false);
        user.setVerificationToken("valid-token");
        user.setVerificationTokenExpiry(null);

        when(userRepository.findByVerificationToken("valid-token"))
                .thenReturn(Optional.of(user));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.verifyEmail("valid-token")
        );

        assertEquals("Token expired", exception.getMessage());
        assertFalse(user.isVerified());

        verify(userRepository, never()).save(any());
    }

    // ---------------------------------------------------------
    // LOGIN TESTS
    // ---------------------------------------------------------

    @Test
    void loginUserSuccessfully() {
        User user = createUser();

        LoginRequest request = new LoginRequest(
                "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "Password123", "encoded-password"
        )).thenReturn(true);

        stubTokenGeneration(
                "kartik@gmail.com",
                "access-token",
                "new-refresh-token"
        );

        AuthResponse response = userService.loginUser(request);

        assertEquals("access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());

        ArgumentCaptor<RefreshToken> captor =
                ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository).save(captor.capture());

        RefreshToken savedSession = captor.getValue();

        assertEquals(user, savedSession.getUser());
        assertEquals(
                hashToken("new-refresh-token"),
                savedSession.getTokenHash()
        );
        assertFalse(savedSession.isRevoked());
        assertNotNull(savedSession.getCreatedAt());
        assertTrue(savedSession.getExpiresAt().isAfter(
                LocalDateTime.now()
        ));

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginCreatesSeparateSessionsForMultipleDevices() {
        User user = createUser();

        LoginRequest request = new LoginRequest(
                "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "Password123", "encoded-password"
        )).thenReturn(true);

        when(jwtUtil.generateToken("kartik@gmail.com", "ATTENDEE"))
                .thenReturn("access-token");

        when(jwtUtil.generateRefreshToken("kartik@gmail.com"))
                .thenReturn("device-one-token", "device-two-token");

        when(jwtUtil.extractExpiration("device-one-token"))
                .thenReturn(Date.from(
                        java.time.Instant.now().plusSeconds(604800)
                ));

        when(jwtUtil.extractExpiration("device-two-token"))
                .thenReturn(Date.from(
                        java.time.Instant.now().plusSeconds(604800)
                ));

        AuthResponse firstResponse = userService.loginUser(request);
        AuthResponse secondResponse = userService.loginUser(request);

        assertEquals("device-one-token", firstResponse.getRefreshToken());
        assertEquals("device-two-token", secondResponse.getRefreshToken());

        ArgumentCaptor<RefreshToken> captor =
                ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository, times(2)).save(captor.capture());

        List<RefreshToken> sessions = captor.getAllValues();

        assertEquals(2, sessions.size());
        assertNotEquals(
                sessions.get(0).getTokenHash(),
                sessions.get(1).getTokenHash()
        );

        assertFalse(sessions.get(0).isRevoked());
        assertFalse(sessions.get(1).isRevoked());
    }

    @Test
    void loginWithUnknownEmail() {
        LoginRequest request = new LoginRequest(
                "unknown@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.loginUser(request)
        );

        assertEquals("Invalid email or password", exception.getMessage());
    }

    @Test
    void loginWithWrongPassword() {
        User user = createUser();

        LoginRequest request = new LoginRequest(
                "kartik@gmail.com", "WrongPassword"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "WrongPassword", "encoded-password"
        )).thenReturn(false);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.loginUser(request)
        );

        assertEquals("Invalid email or password", exception.getMessage());
    }

    @Test
    void loginWithUnverifiedEmail() {
        User user = createUser();
        user.setVerified(false);

        LoginRequest request = new LoginRequest(
                "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "Password123", "encoded-password"
        )).thenReturn(true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.loginUser(request)
        );

        assertEquals(
                "Please verify your email first",
                exception.getMessage()
        );

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void loginWithNullRole() {
        User user = createUser();
        user.setRole(null);

        LoginRequest request = new LoginRequest(
                "kartik@gmail.com", "Password123"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "Password123", "encoded-password"
        )).thenReturn(true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.loginUser(request)
        );

        assertEquals("User role is not configured", exception.getMessage());
        verifyNoInteractions(refreshTokenRepository);
    }

    // ---------------------------------------------------------
    // REFRESH TOKEN TESTS
    // ---------------------------------------------------------

    @Test
    void refreshAccessTokenSuccessfully() {
        User user = createUser();

        RefreshToken oldSession = createRefreshSession(
                user, "old-refresh-token", false
        );

        when(jwtUtil.isRefreshTokenValid("old-refresh-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("old-refresh-token"))
                .thenReturn("kartik@gmail.com");

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("old-refresh-token")
        )).thenReturn(Optional.of(oldSession));

        stubTokenGeneration(
                "kartik@gmail.com",
                "new-access-token",
                "new-refresh-token"
        );

        AuthResponse response = userService.refreshAccessToken(
                "old-refresh-token"
        );

        assertEquals("new-access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());

        assertTrue(oldSession.isRevoked());

        verify(refreshTokenRepository).save(oldSession);

        ArgumentCaptor<RefreshToken> captor =
                ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository, times(2)).save(captor.capture());

        RefreshToken newSession = captor.getAllValues().get(1);

        assertEquals(user, newSession.getUser());
        assertEquals(
                hashToken("new-refresh-token"),
                newSession.getTokenHash()
        );
        assertFalse(newSession.isRevoked());
    }

    @Test
    void refreshWithInvalidToken() {
        when(jwtUtil.isRefreshTokenValid("invalid-token"))
                .thenReturn(false);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("invalid-token")
        );

        assertEquals("Invalid refresh token", exception.getMessage());

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void refreshWithTokenNotPresentInDatabase() {
        when(jwtUtil.isRefreshTokenValid("valid-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("valid-token")
        )).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("valid-token")
        );

        assertEquals("Invalid refresh token", exception.getMessage());
    }

    @Test
    void refreshWithRevokedToken() {
        User user = createUser();

        RefreshToken session = createRefreshSession(
                user, "revoked-token", true
        );

        when(jwtUtil.isRefreshTokenValid("revoked-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("revoked-token")
        )).thenReturn(Optional.of(session));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("revoked-token")
        );

        assertEquals(
                "Refresh token expired, revoked or already used",
                exception.getMessage()
        );

        verify(jwtUtil, never()).generateToken(anyString(), anyString());
    }

    @Test
    void refreshWithExpiredSession() {
        User user = createUser();

        RefreshToken session = createRefreshSession(
                user, "expired-token", false
        );

        session.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(jwtUtil.isRefreshTokenValid("expired-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("expired-token")
        )).thenReturn(Optional.of(session));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("expired-token")
        );

        assertEquals(
                "Refresh token expired, revoked or already used",
                exception.getMessage()
        );
    }

    @Test
    void refreshWithMismatchedEmail() {
        User user = createUser();

        RefreshToken session = createRefreshSession(
                user, "valid-token", false
        );

        when(jwtUtil.isRefreshTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("different@gmail.com");

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("valid-token")
        )).thenReturn(Optional.of(session));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("valid-token")
        );

        assertEquals("Invalid refresh token", exception.getMessage());
        assertFalse(session.isRevoked());

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refreshWithOldTokenAfterRotationShouldFail() {
        User user = createUser();

        RefreshToken oldSession = createRefreshSession(
                user, "old-refresh-token", false
        );

        when(jwtUtil.isRefreshTokenValid("old-refresh-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("old-refresh-token"))
                .thenReturn("kartik@gmail.com");

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("old-refresh-token")
        )).thenReturn(Optional.of(oldSession));

        stubTokenGeneration(
                "kartik@gmail.com",
                "new-access-token",
                "new-refresh-token"
        );

        userService.refreshAccessToken("old-refresh-token");

        assertTrue(oldSession.isRevoked());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("old-refresh-token")
        );

        assertEquals(
                "Refresh token expired, revoked or already used",
                exception.getMessage()
        );

        verify(refreshTokenRepository, times(2))
                .findByTokenHashForUpdate(hashToken("old-refresh-token"));
    }

    @Test
    void refreshWithUnverifiedUser() {
        User user = createUser();
        user.setVerified(false);

        RefreshToken session = createRefreshSession(
                user, "valid-token", false
        );

        when(jwtUtil.isRefreshTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("kartik@gmail.com");

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("valid-token")
        )).thenReturn(Optional.of(session));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("valid-token")
        );

        assertEquals("Email is not verified", exception.getMessage());
        assertFalse(session.isRevoked());

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refreshWithUserHavingNullRole() {
        User user = createUser();
        user.setRole(null);

        RefreshToken session = createRefreshSession(
                user, "valid-token", false
        );

        when(jwtUtil.isRefreshTokenValid("valid-token"))
                .thenReturn(true);

        when(jwtUtil.extractEmail("valid-token"))
                .thenReturn("kartik@gmail.com");

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("valid-token")
        )).thenReturn(Optional.of(session));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.refreshAccessToken("valid-token")
        );

        assertEquals("User role is not configured", exception.getMessage());
        assertFalse(session.isRevoked());

        verify(refreshTokenRepository, never()).save(any());
    }

    // ---------------------------------------------------------
    // LOGOUT TESTS
    // ---------------------------------------------------------

    @Test
    void logoutSuccessfully() {
        User user = createUser();

        RefreshToken session = createRefreshSession(
                user, "device-refresh-token", false
        );

        when(jwtUtil.isRefreshTokenValid("device-refresh-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("device-refresh-token")
        )).thenReturn(Optional.of(session));

        String response = userService.logout("device-refresh-token");

        assertEquals("Logged out successfully", response);
        assertTrue(session.isRevoked());

        verify(refreshTokenRepository).save(session);
    }

    @Test
    void logoutWithInvalidToken() {
        when(jwtUtil.isRefreshTokenValid("invalid-token"))
                .thenReturn(false);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.logout("invalid-token")
        );

        assertEquals("Invalid refresh token", exception.getMessage());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void logoutWithUnknownSessionReturnsSuccess() {
        when(jwtUtil.isRefreshTokenValid("valid-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("valid-token")
        )).thenReturn(Optional.empty());

        String response = userService.logout("valid-token");

        assertEquals("Logged out successfully", response);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void logoutAlreadyRevokedSession() {
        User user = createUser();

        RefreshToken session = createRefreshSession(
                user, "already-revoked-token", true
        );

        when(jwtUtil.isRefreshTokenValid("already-revoked-token"))
                .thenReturn(true);

        when(refreshTokenRepository.findByTokenHashForUpdate(
                hashToken("already-revoked-token")
        )).thenReturn(Optional.of(session));

        String response = userService.logout("already-revoked-token");

        assertEquals("Logged out successfully", response);
        assertTrue(session.isRevoked());

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void logoutAllSuccessfully() {
        User user = createUser();

        RefreshToken firstSession = createRefreshSession(
                user, "device-one-token", false
        );

        RefreshToken secondSession = createRefreshSession(
                user, "device-two-token", false
        );

        List<RefreshToken> sessions = List.of(
                firstSession, secondSession
        );

        when(userRepository.findByEmail("kartik@gmail.com"))
                .thenReturn(Optional.of(user));

        when(refreshTokenRepository.findAllByUserId(1L))
                .thenReturn(sessions);

        when(refreshTokenRepository.saveAll(sessions))
                .thenReturn(sessions);

        String response = userService.logoutAll("kartik@gmail.com");

        assertEquals(
                "Logged out from all devices successfully",
                response
        );

        assertTrue(firstSession.isRevoked());
        assertTrue(secondSession.isRevoked());

        verify(refreshTokenRepository).saveAll(sessions);
    }

    @Test
    void logoutAllWhenUserDoesNotExist() {
        when(userRepository.findByEmail("unknown@gmail.com"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.logoutAll("unknown@gmail.com")
        );

        assertEquals("User not found", exception.getMessage());

        verifyNoInteractions(refreshTokenRepository);
    }

    // ---------------------------------------------------------
    // FORGOT PASSWORD TESTS
    // ---------------------------------------------------------

    @Test
    void forgotPasswordForExistingUser() {
        User user = createUser();

        ForgotPasswordRequest request = new ForgotPasswordRequest(
                "kartik@gmail.com"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordResetService.generateResetToken(user.getEmail()))
                .thenReturn("reset-token");

        String response = userService.forgotPassword(request);

        assertEquals(
                "If the email is registered, a password reset email has been sent",
                response
        );

        verify(emailService).sendPasswordResetEmail(
                "kartik@gmail.com", "reset-token"
        );
    }

    @Test
    void forgotPasswordForUnknownUser() {
        ForgotPasswordRequest request = new ForgotPasswordRequest(
                "unknown@gmail.com"
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        String response = userService.forgotPassword(request);

        assertEquals(
                "If the email is registered, a password reset email has been sent",
                response
        );

        verifyNoInteractions(passwordResetService);
        verifyNoInteractions(emailService);
    }

    // ---------------------------------------------------------
    // RESET PASSWORD TESTS
    // ---------------------------------------------------------

    @Test
    void resetPasswordSuccessfully() {
        User user = createUser();

        ResetPasswordRequest request = new ResetPasswordRequest(
                "reset-token", "NewPassword123"
        );

        when(passwordResetService.consumeToken("reset-token"))
                .thenReturn("kartik@gmail.com");

        when(userRepository.findByEmailForUpdate("kartik@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.encode("NewPassword123"))
                .thenReturn("new-encoded-password");

        when(userRepository.save(user)).thenReturn(user);

        RefreshToken firstSession = createRefreshSession(
                user, "device-one-token", false
        );

        RefreshToken secondSession = createRefreshSession(
                user, "device-two-token", false
        );

        List<RefreshToken> sessions = List.of(
                firstSession, secondSession
        );

        when(refreshTokenRepository.findAllByUserId(1L))
                .thenReturn(sessions);

        when(refreshTokenRepository.saveAll(sessions))
                .thenReturn(sessions);

        String response = userService.resetPassword(request);

        assertEquals("Password reset successful", response);
        assertEquals("new-encoded-password", user.getPassword());

        assertTrue(firstSession.isRevoked());
        assertTrue(secondSession.isRevoked());

        verify(passwordResetService).consumeToken("reset-token");
        verify(userRepository).save(user);
        verify(refreshTokenRepository).saveAll(sessions);
    }

    @Test
    void resetPasswordWithInvalidToken() {
        ResetPasswordRequest request = new ResetPasswordRequest(
                "invalid-token", "NewPassword123"
        );

        when(passwordResetService.consumeToken("invalid-token"))
                .thenReturn(null);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.resetPassword(request)
        );

        assertEquals(
                "Invalid or expired token",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void resetPasswordWhenUserDoesNotExist() {
        ResetPasswordRequest request = new ResetPasswordRequest(
                "reset-token", "NewPassword123"
        );

        when(passwordResetService.consumeToken("reset-token"))
                .thenReturn("unknown@gmail.com");

        when(userRepository.findByEmailForUpdate("unknown@gmail.com"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.resetPassword(request)
        );

        assertEquals(
                "Invalid or expired token",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    // ---------------------------------------------------------
    // PROFILE TESTS
    // ---------------------------------------------------------

    @Test
    void getMyProfileSuccessfully() {
        User user = createUser();

        when(userRepository.findByEmail("kartik@gmail.com"))
                .thenReturn(Optional.of(user));

        UserResponseDTO response = userService.getMyProfile(
                "kartik@gmail.com"
        );

        assertEquals("Kartik", response.getName());
        assertEquals("kartik@gmail.com", response.getEmail());
        assertEquals("ATTENDEE", response.getRole());
    }

    @Test
    void getMyProfileWhenUserDoesNotExist() {
        when(userRepository.findByEmail("unknown@gmail.com"))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.getMyProfile("unknown@gmail.com")
        );

        assertEquals("User not found", exception.getMessage());
    }

    @Test
    void updateMyProfileSuccessfully() {
        User user = createUser();

        when(userRepository.findByEmail("kartik@gmail.com"))
                .thenReturn(Optional.of(user));

        when(userRepository.save(user)).thenReturn(user);

        UserResponseDTO response = userService.updateMyProfile(
                "kartik@gmail.com", "Updated Kartik"
        );

        assertEquals("Updated Kartik", response.getName());
        assertEquals("kartik@gmail.com", response.getEmail());

        verify(userRepository).save(user);
    }

    @Test
    void getAllUsersSuccessfully() {
        User user = createUser();

        PageRequest pageable = PageRequest.of(0, 10);
        Page<User> userPage = new PageImpl<>(List.of(user));

        when(userRepository.findAll(pageable))
                .thenReturn(userPage);

        Page<UserResponseDTO> response = userService.getAllUsers(pageable);

        assertEquals(1, response.getTotalElements());
        assertEquals("Kartik", response.getContent().get(0).getName());
        assertEquals(
                "kartik@gmail.com",
                response.getContent().get(0).getEmail()
        );
    }

    @Test
    void getUserByIdSuccessfully() {
        User user = createUser();

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        UserResponseDTO response = userService.getUserById(1L);

        assertEquals("Kartik", response.getName());
        assertEquals("kartik@gmail.com", response.getEmail());
        assertEquals("ATTENDEE", response.getRole());
    }

    @Test
    void getUserByIdWhenUserDoesNotExist() {
        when(userRepository.findById(100L))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.getUserById(100L)
        );

        assertEquals("User not found", exception.getMessage());
    }
}
