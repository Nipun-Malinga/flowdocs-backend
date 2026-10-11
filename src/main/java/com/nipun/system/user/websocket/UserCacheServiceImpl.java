package com.nipun.system.user.websocket;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

@RequiredArgsConstructor
@Service
public class UserCacheServiceImpl implements UserCacheService {

    private static final int TRANSACTION_RETRY_LIMIT = 16;
    private final StringRedisTemplate redisTemplate;

    @Value("${cache.names.user.websocket.user-connection.users}")
    private String usersCache;
    @Value("${cache.names.user.websocket.user-connection.sessions}")
    private String sessionsCache;
    @Value("${cache.names.user.websocket.cache-ttl}")
    private int cacheExpireTtl;

    @Override
    public Long getConnectedUserIdFromSession(String sessionId) {
        var userId = redisTemplate.opsForValue().get(sessionKey(sessionId));
        return userId == null ? null : Long.valueOf(userId);
    }

    @Override
    public void putConnectedSession(String sessionId, Long userId) {
        recordSession(sessionId, userId, true);
    }

    @Override
    public void refreshConnectedSession(String sessionId) {
        var userId = getConnectedUserIdFromSession(sessionId);
        if (userId != null) {
            recordSession(sessionId, userId, false);
        }
    }

    @Override
    public Long removeConnectedSession(String sessionId) {
        var userId = getConnectedUserIdFromSession(sessionId);
        if (userId == null) return null;

        var results = updateSession(sessionId, userId, false, operations -> {
            operations.delete(sessionKey(sessionId));
            operations.opsForZSet().remove(userSessionsKey(userId), sessionId);
            operations.opsForZSet().removeRangeByScore(userSessionsKey(userId),
                    Double.NEGATIVE_INFINITY, Instant.now().getEpochSecond());
            operations.opsForZSet().zCard(userSessionsKey(userId));
        });

        // Only the last disconnect produces an offline transition; duplicates are ignored.
        return !results.isEmpty() && Long.valueOf(0).equals(results.getLast()) ? userId : null;
    }

    @Override
    public boolean isUserOnline(Long userId) {
        // Scores are whole expiry seconds, so only scores strictly after now are active.
        var remaining = redisTemplate.opsForZSet().count(userSessionsKey(userId),
                Instant.now().getEpochSecond() + 1, Double.POSITIVE_INFINITY);
        return remaining != null && remaining > 0;
    }

    private void recordSession(String sessionId, Long userId, boolean allowCreate) {
        var ttl = Duration.ofMinutes(cacheExpireTtl);
        updateSession(sessionId, userId, allowCreate, operations -> {
            var now = Instant.now().getEpochSecond();
            operations.opsForValue().set(sessionKey(sessionId), userId.toString(), ttl);
            operations.opsForZSet().removeRangeByScore(userSessionsKey(userId), Double.NEGATIVE_INFINITY, now);
            operations.opsForZSet().add(userSessionsKey(userId), sessionId, now + ttl.toSeconds());
            operations.expire(userSessionsKey(userId), ttl);
        });
    }

    private List<Object> updateSession(String sessionId, Long userId, boolean allowCreate,
                                       Consumer<RedisOperations<String, String>> commands) {
        for (var attempt = 0; attempt < TRANSACTION_RETRY_LIMIT; attempt++) {
            var results = redisTemplate.execute(new SessionCallback<List<Object>>() {
                @Override
                @SuppressWarnings("unchecked")
                public <K, V> List<Object> execute(@NonNull RedisOperations<K, V> redisOperations) {
                    // StringRedisTemplate binds this callback's operations to one connection.
                    var operations = (RedisOperations<String, String>) redisOperations;
                    var transactionStarted = false;
                    try {
                        operations.watch(List.of(sessionKey(sessionId), userSessionsKey(userId)));
                        var owner = operations.opsForValue().get(sessionKey(sessionId));
                        if ((owner == null && !allowCreate) || (owner != null && !owner.equals(userId.toString()))) {
                            operations.unwatch();
                            return List.of();
                        }

                        transactionStarted = true;
                        operations.multi();
                        commands.accept(operations);
                        var committed = operations.exec();
                        transactionStarted = false;
                        // Spring Data maps an aborted WATCH transaction to an empty result list.
                        return committed.isEmpty() ? null : committed;
                    } catch (RuntimeException exception) {
                        try {
                            if (transactionStarted) operations.discard();
                            else operations.unwatch();
                        } catch (RuntimeException cleanupException) {
                            exception.addSuppressed(cleanupException);
                        }
                        throw exception;
                    }
                }
            });
            if (results != null) return results;
        }
        throw new ConcurrencyFailureException("Could not update WebSocket presence after concurrent session changes.");
    }

    private String sessionKey(String sessionId) {
        return sessionsCache + "::{websocket-presence}:session:" + sessionId;
    }

    private String userSessionsKey(Long userId) {
        return usersCache + "::{websocket-presence}:user:" + userId;
    }
}
