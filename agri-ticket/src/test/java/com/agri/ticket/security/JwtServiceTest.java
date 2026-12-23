package com.agri.ticket.security;

import com.agri.ticket.config.JwtProperties;
import com.agri.ticket.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    @Test
    void tokenRoundTripAndSeedPassword() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("test-secret-key-with-at-least-32-bytes");
        properties.setExpirationMinutes(10);
        JwtService jwtService = new JwtService(properties);
        User user = new User();
        user.setId(42L);
        user.setUsername("farmer");
        user.setRole(1);

        String token = jwtService.createToken(user);

        assertEquals(42L, jwtService.parseUserId(token));
        assertTrue(new BCryptPasswordEncoder().matches("123456",
                "$2a$10$igd.qojUD7BwBBj.3WDmRO47TmDXPf3DP9bDL/6XIZO./hwE5XPg2"));
    }
}
