package com.nipun.system.user;

import com.nipun.system.auth.exceptions.InvalidJwtTokenException;
import com.nipun.system.shared.entities.Jwt;
import com.nipun.system.shared.interceptors.AuthChannelInterceptor;
import com.nipun.system.shared.services.JwtService;
import com.nipun.system.user.websocket.UserWebsocketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.HashMap;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserAccountLockWebsocketTest {
    @Mock
    private JwtService jwtService;
    @Mock
    private UserRepository repository;
    @Mock
    private UserWebsocketService websocketService;
    @Mock
    private MessageChannel channel;
    private AuthChannelInterceptor interceptor;
    private User user;

    @BeforeEach
    void setUp() {
        interceptor = new AuthChannelInterceptor(jwtService, websocketService, repository);
        user = new User();
        user.setId(7L);
        user.setRole(Role.USER);
    }

    @Test
    void lockedAccountCannotConnectWithExistingToken() {
        user.setLocked(true);
        stubToken();

        assertThatThrownBy(() -> interceptor.preSend(connectMessage(), channel)).isInstanceOf(InvalidJwtTokenException.class);
        verifyNoInteractions(websocketService);
    }

    @Test
    void unlockedAccountCanConnect() {
        stubToken();

        var message = interceptor.preSend(connectMessage(), channel);

        assertThat(StompHeaderAccessor.wrap(message).getUser()).isNotNull();
        verify(websocketService).addConnectedSessionToCache(eq("session-1"), any());
    }

    @Test
    void existingSessionIsRejectedAfterLockingButMayDisconnect() {
        var session = new HashMap<String, Object>();
        session.put("WS_AUTH", UsernamePasswordAuthenticationToken.authenticated(7L, null, user.getAuthorities()));
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        var subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subscribe.setSessionId("session-1");
        subscribe.setSessionAttributes(session);
        subscribe.setDestination("/app/user/7/status");
        var message = MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders());

        assertThat(interceptor.preSend(message, channel)).isNotNull();
        user.setLocked(true);
        assertThatThrownBy(() -> interceptor.preSend(message, channel)).isInstanceOf(InvalidJwtTokenException.class);

        var disconnect = StompHeaderAccessor.create(StompCommand.DISCONNECT);
        disconnect.setSessionId("session-1");
        disconnect.setSessionAttributes(session);
        assertThat(interceptor.preSend(MessageBuilder.createMessage(new byte[0], disconnect.getMessageHeaders()), channel)).isNotNull();
    }

    private void stubToken() {
        var jwt = mock(Jwt.class);
        when(jwt.getUserId()).thenReturn(7L);
        when(jwtService.parseAccessToken("existing-token")).thenReturn(jwt);
        when(repository.findById(7L)).thenReturn(Optional.of(user));
    }

    private Message<byte[]> connectMessage() {
        var headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setSessionId("session-1");
        headers.setSessionAttributes(new HashMap<>());
        headers.setNativeHeader("Authorization", "Bearer existing-token");
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }
}
