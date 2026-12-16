package com.mediqueue.mediqueue.websocket;

import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.mediqueue.mediqueue.security.JwtService;
import com.mediqueue.mediqueue.security.MediQueueUserDetailsService;
import com.mediqueue.mediqueue.security.TokenDenylistService;

import io.jsonwebtoken.Claims;

/**
 * STOMP CONNECT authentication + SUBSCRIBE allow-list. The doctor queue and laboratory/pharmacy
 * service queue topics only carry privacy-safe snapshots, so anonymous clients (kiosk display,
 * public queue screens) may subscribe without a token; when an Authorization header is supplied
 * it must be a valid, non-revoked JWT.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Logger log = LoggerFactory.getLogger(StompAuthChannelInterceptor.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Pattern QUEUE_TOPIC = Pattern.compile("^/topic/queue/\\d+/\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern SERVICE_QUEUE_TOPIC = Pattern.compile("^/topic/service-queue/\\d+/\\d{4}-\\d{2}-\\d{2}$");

    private final JwtService jwtService;
    private final TokenDenylistService tokenDenylistService;
    private final MediQueueUserDetailsService userDetailsService;

    public StompAuthChannelInterceptor(JwtService jwtService,
                                       TokenDenylistService tokenDenylistService,
                                       MediQueueUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.tokenDenylistService = tokenDenylistService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command)) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null) {
                header = accessor.getFirstNativeHeader("authorization");
            }
            if (header != null && !header.isBlank()) {
                accessor.setUser(authenticate(header));
            }
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            String destination = accessor.getDestination();
            if (destination == null || !(QUEUE_TOPIC.matcher(destination).matches()
                    || SERVICE_QUEUE_TOPIC.matcher(destination).matches())) {
                throw new MessagingException("Subscription to destination '" + destination + "' is not allowed.");
            }
        }
        return message;
    }

    private Authentication authenticate(String header) {
        if (!header.startsWith(BEARER_PREFIX)) {
            throw new MessagingException("Invalid Authorization header for WebSocket connection.");
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        Claims claims;
        try {
            claims = jwtService.parseClaims(token);
        } catch (Exception ex) {
            log.debug("Rejected WebSocket token: {}", ex.getMessage());
            throw new MessagingException("Invalid or expired token for WebSocket connection.");
        }
        String jti = claims.getId();
        if (jti == null || tokenDenylistService.isDenied(jti)) {
            throw new MessagingException("Token has been revoked. Please sign in again.");
        }
        UserDetails user;
        try {
            user = userDetailsService.loadUserByUsername(claims.getSubject());
        } catch (Exception ex) {
            throw new MessagingException("User account not found.");
        }
        if (!user.isEnabled()) {
            throw new MessagingException("Account is disabled.");
        }
        return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    }
}
