
package com.event_registration_platform.service;

import com.event_registration_platform.dto.*;
import com.event_registration_platform.entity.RefreshToken;
import com.event_registration_platform.entity.Role;
import com.event_registration_platform.entity.User;
import com.event_registration_platform.exception.UnauthorizedException;
import com.event_registration_platform.repository.RefreshTokenRepository;
import com.event_registration_platform.repository.UserRepository;
import com.event_registration_platform.util.JwtUtil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final JwtUtil jwtUtil;
    private final PasswordResetService passwordResetService;

    public UserServiceImpl(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            JwtUtil jwtUtil,
            PasswordResetService passwordResetService) {

        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.jwtUtil = jwtUtil;
        this.passwordResetService = passwordResetService;
    }

    @Override
    public UserResponseDTO registerUser(RegisterRequest request) {

        String email = normalizeEmail(request.getEmail());

        User user = userRepository.findByEmail(email)
                .orElse(null);

        if (user != null) {

            if (user.isVerified()) {
                throw new RuntimeException("Email already registered");
            }

            String token = UUID.randomUUID().toString();

            user.setVerificationToken(token);
            user.setVerificationTokenExpiry(
                    LocalDateTime.now().plusMinutes(15)
            );

            User savedUser = userRepository.save(user);

            emailService.sendVerificationEmail(
                    savedUser.getEmail(),
                    token
            );

            return toUserResponse(savedUser);
        }

        user = new User();

        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(request.getPassword())
        );
        user.setRole(Role.ATTENDEE);

        String token = UUID.randomUUID().toString();

        user.setVerificationToken(token);
        user.setVerificationTokenExpiry(
                LocalDateTime.now().plusMinutes(15)
        );

        User savedUser = userRepository.save(user);

        emailService.sendVerificationEmail(
                savedUser.getEmail(),
                token
        );

        return toUserResponse(savedUser);
    }

    @Override
    public String verifyEmail(String token) {

        User user = userRepository.findByVerificationToken(token)
                .orElseThrow(() ->
                        new RuntimeException("Invalid token"));

        if (user.getVerificationTokenExpiry() == null ||
                user.getVerificationTokenExpiry()
                        .isBefore(LocalDateTime.now())) {

            throw new RuntimeException("Token expired");
        }

        user.setVerified(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiry(null);

        userRepository.save(user);

        return "Email verified successfully";
    }

    @Override
    @Transactional
    public AuthResponse loginUser(LoginRequest request) {

        String email = normalizeEmail(request.getEmail());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("Invalid email or password"));

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new RuntimeException("Invalid email or password");
        }

        if (!user.isVerified()) {
            throw new RuntimeException("Please verify your email first");
        }

        if (user.getRole() == null) {
            throw new RuntimeException("User role is not configured");
        }

        String accessToken = jwtUtil.generateToken(
                user.getEmail(),
                user.getRole().toString()
        );

        String refreshToken = jwtUtil.generateRefreshToken(
                user.getEmail()
        );

        createRefreshSession(user, refreshToken);

        return new AuthResponse(accessToken, refreshToken);
    }

    @Override
    @Transactional
    public AuthResponse refreshAccessToken(String refreshToken) {

        if (refreshToken == null ||
                refreshToken.isBlank() ||
                !jwtUtil.isRefreshTokenValid(refreshToken)) {

            throw new UnauthorizedException("Invalid refresh token");
        }

        String incomingHash = hashToken(refreshToken);

        RefreshToken session = refreshTokenRepository
                .findByTokenHashForUpdate(incomingHash)
                .orElseThrow(() ->
                        new UnauthorizedException("Invalid refresh token"));

        LocalDateTime now = LocalDateTime.now();

        if (session.isRevoked() ||
                session.getExpiresAt() == null ||
                !session.getExpiresAt().isAfter(now)) {

            throw new UnauthorizedException(
                    "Refresh token expired, revoked or already used"
            );
        }

        User user = session.getUser();

        String tokenEmail = normalizeEmail(
                jwtUtil.extractEmail(refreshToken)
        );

        if (!tokenEmail.equals(normalizeEmail(user.getEmail()))) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        if (!user.isVerified()) {
            throw new UnauthorizedException("Email is not verified");
        }

        if (user.getRole() == null) {
            throw new UnauthorizedException("User role is not configured");
        }

        session.setRevoked(true);
        refreshTokenRepository.save(session);

        String newAccessToken = jwtUtil.generateToken(
                user.getEmail(),
                user.getRole().toString()
        );

        String newRefreshToken = jwtUtil.generateRefreshToken(
                user.getEmail()
        );

        createRefreshSession(user, newRefreshToken);

        return new AuthResponse(
                newAccessToken,
                newRefreshToken
        );
    }

    @Override
    @Transactional
    public String logout(String refreshToken) {

        if (refreshToken == null ||
                refreshToken.isBlank() ||
                !jwtUtil.isRefreshTokenValid(refreshToken)) {

            throw new UnauthorizedException("Invalid refresh token");
        }

        String tokenHash = hashToken(refreshToken);

        RefreshToken session = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElse(null);

        if (session != null && !session.isRevoked()) {
            session.setRevoked(true);
            refreshTokenRepository.save(session);
        }

        return "Logged out successfully";
    }

    @Override
    @Transactional
    public String logoutAll(String email) {

        User user = userRepository.findByEmail(
                normalizeEmail(email)
        ).orElseThrow(() ->
                new RuntimeException("User not found"));

        revokeAllRefreshSessions(user);

        return "Logged out from all devices successfully";
    }

    @Override
    public String forgotPassword(ForgotPasswordRequest request) {

        String email = normalizeEmail(request.getEmail());

        User user = userRepository.findByEmail(email)
                .orElse(null);

        if (user != null) {

            String token = passwordResetService.generateResetToken(
                    user.getEmail()
            );

            emailService.sendPasswordResetEmail(
                    user.getEmail(),
                    token
            );
        }

        return "If the email is registered, a password reset email has been sent";
    }

    @Override
    @Transactional
    public String resetPassword(ResetPasswordRequest request) {

        String email = passwordResetService.consumeToken(
                request.getToken()
        );

        if (email == null) {
            throw new RuntimeException("Invalid or expired token");
        }

        User user = userRepository.findByEmailForUpdate(
                normalizeEmail(email)
        ).orElseThrow(() ->
                new RuntimeException("Invalid or expired token"));

        user.setPassword(
                passwordEncoder.encode(request.getNewPassword())
        );

        userRepository.save(user);

        revokeAllRefreshSessions(user);

        return "Password reset successful";
    }

    @Override
    public UserResponseDTO getMyProfile(String email) {

        User user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return toUserResponse(user);
    }

    @Override
    public UserResponseDTO updateMyProfile(
            String email,
            String name) {

        User user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        user.setName(name.trim());

        User updatedUser = userRepository.save(user);

        return toUserResponse(updatedUser);
    }

    @Override
    public Page<UserResponseDTO> getAllUsers(Pageable pageable) {

        return userRepository.findAll(pageable)
                .map(this::toUserResponse);
    }

    @Override
    public UserResponseDTO getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        return toUserResponse(user);
    }

    private void createRefreshSession(
            User user,
            String refreshToken) {

        RefreshToken session = new RefreshToken();

        session.setUser(user);
        session.setTokenHash(hashToken(refreshToken));
        session.setCreatedAt(LocalDateTime.now());
        session.setExpiresAt(
                jwtUtil.extractExpiration(refreshToken)
                        .toInstant()
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
        );
        session.setRevoked(false);

        refreshTokenRepository.save(session);
    }

    private void revokeAllRefreshSessions(User user) {

        var sessions = refreshTokenRepository.findAllByUserId(
                user.getId()
        );

        sessions.forEach(session -> session.setRevoked(true));

        refreshTokenRepository.saveAll(sessions);
    }

    private UserResponseDTO toUserResponse(User user) {

        return new UserResponseDTO(
                user.getName(),
                user.getEmail(),
                user.getRole().toString()
        );
    }

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new RuntimeException("Email cannot be empty");
        }

        return email.trim().toLowerCase();
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is not available",
                    e
            );
        }
    }
}
