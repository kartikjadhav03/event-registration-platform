
package com.event_registration_platform;

import com.event_registration_platform.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {

    @SuppressWarnings("unchecked")
    private final RedisTemplate<String, String> redisTemplate =
            mock(RedisTemplate.class);

    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> valueOperations =
            mock(ValueOperations.class);

    private final PasswordResetService passwordResetService =
            new PasswordResetService(redisTemplate);

    @Test
    void consumeTokenSuccessfully() {
        when(redisTemplate.opsForValue())
                .thenReturn(valueOperations);

        when(valueOperations.getAndDelete("reset-token"))
                .thenReturn("user@gmail.com");

        String email = passwordResetService.consumeToken("reset-token");

        assertEquals("user@gmail.com", email);

        verify(valueOperations).getAndDelete("reset-token");
    }

    @Test
    void consumeInvalidOrExpiredToken() {
        when(redisTemplate.opsForValue())
                .thenReturn(valueOperations);

        when(valueOperations.getAndDelete("invalid-token"))
                .thenReturn(null);

        String email = passwordResetService.consumeToken("invalid-token");

        assertNull(email);

        verify(valueOperations).getAndDelete("invalid-token");
    }
}
