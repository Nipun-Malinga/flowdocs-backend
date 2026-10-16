package com.nipun.system.shared.interceptors;

import com.nipun.system.auth.exceptions.InvalidJwtTokenException;
import com.nipun.system.auth.exceptions.JwtTokenNotFoundException;
import com.nipun.system.shared.services.JwtService;
import com.nipun.system.user.User;
import com.nipun.system.user.UserRepository;
import com.nipun.system.user.websocket.UserWebsocketService;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Map;

@RequiredArgsConstructor
@Component
public class AuthChannelInterceptor implements ChannelInterceptor {

    private static final String SESSION_AUTH_KEY = "WS_AUTH";
    private final JwtService jwtService;
    private final UserWebsocketService userWebsocketService;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(@NotNull Message<?> message, @NotNull MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);

        // Client publications must go through application handlers, never directly to the broker.
        if (SimpMessageType.MESSAGE.equals(accessor.getMessageType())) {
            var destination = accessor.getDestination();
            if (destination == null || !destination.startsWith("/app/")) {
                throw new AccessDeniedException("Clients may only publish to application destinations.");
            }
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand()) || StompCommand.STOMP.equals(accessor.getCommand())) {
            var authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null) {
                throw new JwtTokenNotFoundException();
            }

            var token = authHeader.replace("Bearer ", "");
            var jwt = jwtService.parseAccessToken(token);

            if (jwt == null || jwt.isExpired()) {
                throw new InvalidJwtTokenException();
            }

            var user = requireUnlockedUser(jwt.getUserId());
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    user.getId(),
                    null,
                    user.getAuthorities()
            );

            accessor.setUser(authentication);

            Map<String, Object> sessionAttrs = accessor.getSessionAttributes();
            if (sessionAttrs != null) {
                sessionAttrs.put(SESSION_AUTH_KEY, authentication);
            }

            accessor.setLeaveMutable(true);

            userWebsocketService.addConnectedSessionToCache(
                    (String) message.getHeaders().get("simpSessionId"), accessor.getUser());

            return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
        }

        // Recheck existing sessions too, so locking also stops connected clients.
        if (!StompCommand.DISCONNECT.equals(accessor.getCommand())) {
            var authentication = accessor.getUser();
            if (authentication == null && accessor.getSessionAttributes() != null) {
                var saved = accessor.getSessionAttributes().get(SESSION_AUTH_KEY);
                if (saved instanceof Authentication auth) {
                    authentication = auth;
                }
            }
            if (authentication instanceof Authentication auth && auth.getPrincipal() instanceof Long userId) {
                requireUnlockedUser(userId);
            }
        }

        if (accessor.getSessionId() != null) {
            userWebsocketService.refreshConnectedSession(accessor.getSessionId());
        }

        if (accessor.getUser() == null) {
            Map<String, Object> sessionAttrs = accessor.getSessionAttributes();
            if (sessionAttrs != null) {
                Object saved = sessionAttrs.get(SESSION_AUTH_KEY);
                if (saved instanceof Authentication auth) {
                    accessor.setUser(auth);
                    accessor.setLeaveMutable(true);
                    return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
                }
            }
        }

        return message;
    }

    private User requireUnlockedUser(Long userId) {
        var user = userRepository.findById(userId).orElseThrow(InvalidJwtTokenException::new);
        if (!user.isAccountNonLocked()) {
            throw new InvalidJwtTokenException();
        }
        return user;
    }
}
