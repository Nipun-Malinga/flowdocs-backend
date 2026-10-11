package com.nipun.system.user.websocket;

import com.nipun.system.shared.entities.WebsocketPayload;
import com.nipun.system.shared.utils.UserIdUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.Principal;

@RequiredArgsConstructor
@Service
public class UserWebsocketService {
    private final UserCacheService userRedisCacheService;

    public void addConnectedSessionToCache(String sessionId, Principal principal) {
        var userId = UserIdUtils.getUserIdFromPrincipal(principal);
        userRedisCacheService.putConnectedSession(sessionId, userId);
    }

    public Boolean isUserOnline(Long userId) {
        return userRedisCacheService.isUserOnline(userId);
    }

    public void refreshConnectedSession(String sessionId) {
        userRedisCacheService.refreshConnectedSession(sessionId);
    }

    public WebsocketPayload<Boolean> broadcastConnectedUser(String sessionId) {
        var userId = userRedisCacheService.getConnectedUserIdFromSession(sessionId);

        if (userId == null) return null;

        var userStatus = isUserOnline(userId);
        return new WebsocketPayload<>("/user/" + userId + "/status", userStatus);
    }

    public WebsocketPayload<Boolean> removeConnectedUser(String sessionId) {
        var userId = userRedisCacheService.removeConnectedSession(sessionId);

        if (userId == null) return null;

        return new WebsocketPayload<>("/user/" + userId + "/status", isUserOnline(userId));
    }
}
