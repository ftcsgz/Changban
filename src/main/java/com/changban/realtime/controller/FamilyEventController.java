package com.changban.realtime.controller;

import com.changban.common.exception.UnauthorizedException;
import com.changban.common.security.JwtUtil;
import com.changban.realtime.service.FamilyEventStream;
import com.changban.user.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

@RestController
@RequestMapping("/api/family")
public class FamilyEventController {

    private final FamilyEventStream stream;
    private final JwtUtil jwt;

    private final UserRepository users;

    public FamilyEventController(FamilyEventStream stream, JwtUtil jwt, UserRepository users) {
        this.stream = stream;
        this.jwt = jwt;
        this.users = users;
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        if (!authorization.startsWith("Bearer ")) {
            throw new UnauthorizedException("请先登录");
        }
        JwtUtil.Session session;
        try {
            session = jwt.getSession(authorization.substring(7));
        } catch (JwtException | IllegalArgumentException invalid) {
            throw new UnauthorizedException("请重新登录");
        }
        // Serialize registration with stream.revoke so a reset between the filter and open cannot revive a tab.
        synchronized (stream) {
            if (users.sessionVersion(session.userId()).orElse(-1L) != session.version()) {
                throw new UnauthorizedException("请重新登录");
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CACHE_CONTROL, "no-store, no-transform")
                    .header("X-Accel-Buffering", "no")
                    .body(stream.open(session.userId(), session.expiresAt()));
        }
    }

    // Both a failed socket write and expiry of the JWT may redispatch a committed SSE response.
    // The emitter already removed the tab. No JSON error can be written to this stream.
    @ExceptionHandler({IOException.class, AsyncRequestTimeoutException.class})
    public void disconnected(Exception failure, HttpServletResponse response) throws Exception {
        if (!response.isCommitted()) {
            throw failure;
        }
    }
}
