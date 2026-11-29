
package com.event_registration_platform.service;

import com.event_registration_platform.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {

    UserResponseDTO registerUser(RegisterRequest request);

    String verifyEmail(String token);

    AuthResponse loginUser(LoginRequest request);

    AuthResponse refreshAccessToken(String refreshToken);

    String logout(String refreshToken);

    String logoutAll(String email);

    String forgotPassword(ForgotPasswordRequest request);

    String resetPassword(ResetPasswordRequest request);

    UserResponseDTO getMyProfile(String email);

    UserResponseDTO updateMyProfile(String email, String name);

    Page<UserResponseDTO> getAllUsers(Pageable pageable);

    UserResponseDTO getUserById(Long id);
}
