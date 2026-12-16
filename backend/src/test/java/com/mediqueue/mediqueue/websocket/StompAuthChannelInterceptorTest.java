package com.mediqueue.mediqueue.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import com.mediqueue.mediqueue.entity.Role;
import com.mediqueue.mediqueue.entity.User;
import com.mediqueue.mediqueue.repository.UserRepository;
import com.mediqueue.mediqueue.security.JwtService;
import com.mediqueue.mediqueue.security.MediQueueUserDetailsService;
import com.mediqueue.mediqueue.security.TokenDenylistService;
import com.mediqueue.mediqueue.security.UserPrincipal;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

class StompAuthChannelInterceptorTest {

    private static final String SECRET = "stomp-interceptor-test-secret-key-0123456789abcdef";

    private final MessageChannel channel = mock(MessageChannel.class);
    private final TokenDenylistService tokenDenylistService = mock(TokenDenylistService.class);
    private final JwtService jwtService = new JwtService(SECRET, 3_600_000L, "mediqueue");
    private final UserRepository userRepository = mock(UserRepository.class);
    private final MediQueueUserDetailsService userDetailsService = new MediQueueUserDetailsService(userRepository);
    private final StompAuthChannelInterceptor interceptor =
            new StompAuthChannelInterceptor(jwtService, tokenDenylistService, userDetailsService);

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(30L);
        user.setEmail("dr.vikram.mehta@mediqueue.test");
        user.setFullName("Dr. Vikram Mehta");
        user.setPasswordHash("$2a$10$hash");
        user.setRole(Role.DOCTOR);
        user.setEnabled(true);
        when(userRepository.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.of(user));
    }

    private Message<byte[]> frame(StompCommand command, String authorization, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (authorization != null) {
            accessor.setNativeHeader("Authorization", authorization);
        }
        if (destination != null) {
            accessor.setDestination(destination);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private String validToken() {
        return jwtService.generateToken(user);
    }

    @Test
    void connectWithValidBearerTokenAuthenticatesUser() {
        when(tokenDenylistService.isDenied(anyString())).thenReturn(false);
        Message<byte[]> message = frame(StompCommand.CONNECT, "Bearer " + validToken(), null);

        Message<?> result = interceptor.preSend(message, channel);

        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        assertThat(accessor.getUser()).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        Authentication authentication = (Authentication) accessor.getUser();
        assertThat(authentication.getName()).isEqualTo(user.getEmail());
        assertThat(((UserPrincipal) authentication.getPrincipal()).getRole()).isEqualTo(Role.DOCTOR);
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_DOCTOR");
    }

    @Test
    void connectWithoutAuthorizationHeaderStaysAnonymous() {
        Message<?> result = interceptor.preSend(frame(StompCommand.CONNECT, null, null), channel);

        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(result);
        assertThat(accessor.getUser()).isNull();
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void connectWithInvalidTokenIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "Bearer not-a-jwt", null), channel))
                .isInstanceOf(MessagingException.class)
                .hasMessage("Invalid or expired token for WebSocket connection.");
    }

    @Test
    void connectWithExpiredTokenIsRejected() {
        JwtService shortLived = new JwtService(SECRET, -1000L, "mediqueue");
        String expired = shortLived.generateToken(user);

        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "Bearer " + expired, null), channel))
                .isInstanceOf(MessagingException.class)
                .hasMessage("Invalid or expired token for WebSocket connection.");
    }

    @Test
    void connectWithRevokedTokenIsRejected() {
        when(tokenDenylistService.isDenied(anyString())).thenReturn(true);

        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "Bearer " + validToken(), null),
                channel))
                .isInstanceOf(MessagingException.class)
                .hasMessage("Token has been revoked. Please sign in again.");
    }

    @Test
    void connectWithDisabledAccountIsRejected() {
        user.setEnabled(false);
        when(tokenDenylistService.isDenied(anyString())).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "Bearer " + validToken(), null),
                channel))
                .isInstanceOf(MessagingException.class)
                .hasMessage("Account is disabled.");
    }

    @Test
    void connectWithNonBearerHeaderIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "Basic abc", null), channel))
                .isInstanceOf(MessagingException.class)
                .hasMessage("Invalid Authorization header for WebSocket connection.");
    }

    @Test
    void subscribeToQueueTopicIsAllowed() {
        Message<?> result = interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, null, "/topic/queue/4/2026-12-15"), channel);

        assertThat(result).isNotNull();
    }

    @Test
    void subscribeToServiceQueueTopicIsAllowed() {
        Message<?> result = interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, null, "/topic/service-queue/12/2026-12-15"), channel);

        assertThat(result).isNotNull();
    }

    @Test
    void subscribeToOtherDestinationsIsRejected() {
        for (String destination : List.of("/topic/queue", "/topic/queue/abc/2026-12-15",
                "/topic/admin/secret", "/app/queue/call-next", "/topic/queue/4/2026-12-15/extra",
                "/topic/service-queue", "/topic/service-queue/abc/2026-12-15",
                "/topic/service-queue/12/not-a-date", "/topic/service-queue/12/2026-12-15/extra")) {
            assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, destination), channel))
                    .as("destination %s", destination)
                    .isInstanceOf(MessagingException.class)
                    .hasMessageStartingWith("Subscription to destination");
        }
    }

    @Test
    void nonConnectAndNonSubscribeFramesPassThrough() {
        Message<byte[]> send = frame(StompCommand.DISCONNECT, null, null);
        assertThat(interceptor.preSend(send, channel)).isSameAs(send);
    }
}
