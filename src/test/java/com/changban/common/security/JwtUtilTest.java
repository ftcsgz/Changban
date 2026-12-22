package com.changban.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    @Test
    void generateTokenRoundTrip() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", "test-secret-must-be-at-least-32-bytes-long!!");
        ReflectionTestUtils.setField(util, "expiration", 86400000L);
        util.validateSecret();

        String token = util.generateToken(42L, "alice", "ROLE_ELDER");
        assertEquals("alice", util.getUsernameFromToken(token));
        assertEquals(42L, util.getUserIdFromToken(token));
        assertEquals("ROLE_ELDER", util.getRoleFromToken(token));
        assertTrue(util.validateToken(token));
    }
}
