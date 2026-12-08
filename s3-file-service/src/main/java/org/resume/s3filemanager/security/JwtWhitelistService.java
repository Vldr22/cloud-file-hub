package org.resume.s3filemanager.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.resume.s3filemanager.constant.SecurityConstants;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Хранит активный JWT пользователя в Redis до истечения TTL или выхода из системы.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JwtWhitelistService {

    private final RedissonClient redissonClient;

    /**
     * Сохраняет текущий JWT пользователя в Redis с заданным TTL.
     */
    public void saveToken(String username, String token, long ttlSeconds) {
        RBucket<String> bucket = getTokenBucket(username);
        bucket.set(token, Duration.ofSeconds(ttlSeconds));
        log.info("Token saved with TTL: {} seconds", ttlSeconds);
    }

    /**
     * Считает токен действительным, только если он совпадает с сохранённым в Redis.
     */
    public boolean isValid(String username, String token) {
        String storedToken = getToken(username);
        boolean isValid = token != null && token.equals(storedToken);

        if (!isValid) {
            log.warn("Token validation failed");
        }

        return isValid;
    }

    /**
     * Удаляет сохранённый токен пользователя при выходе из системы.
     */
    public void deleteToken(String username) {
        RBucket<String> bucket = getTokenBucket(username);
        bucket.delete();
        log.info("Token deleted");
    }

    private String getToken(String username) {
        RBucket<String> bucket = getTokenBucket(username);
        return bucket.get();
    }

    private RBucket<String> getTokenBucket(String username) {
        String key = SecurityConstants.JWT_PREFIX + username;
        return redissonClient.getBucket(key);
    }
}
