package com.nipun.system.user.websocket;

public interface UserCacheService {

    Long getConnectedUserIdFromSession(String sessionId);

    void putConnectedSession(String sessionId, Long userId);

    /** Removes a session atomically and returns its user ID only after the last session is removed. */
    Long removeConnectedSession(String sessionId);

    boolean isUserOnline(Long userId);

    void refreshConnectedSession(String sessionId);
}
