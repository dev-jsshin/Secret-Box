package com.secretbox.auth.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.secretbox.common.exception.RateLimitedException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

/**
 * 계정별 로그인 시도 제한 (분당 5회).
 *
 * RateLimitFilter는 IP만 보므로 IP를 바꿔가며 한 계정을 노리면 막지 못한다.
 * 특히 2FA 코드는 계정 잠금 대상이 아니라서 여기서 막아야 한다.
 */
@Component
public class LoginRateLimiter {

    private static final int ATTEMPTS_PER_MINUTE = 5;

    // 없는 이메일로도 버킷이 생기므로 개수와 수명을 제한한다.
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofMinutes(2))
        .maximumSize(100_000)
        .build();

    public void checkPassword(String email) {
        check("password|" + email.trim().toLowerCase(Locale.ROOT));
    }

    public void checkTwoFactor(UUID userId) {
        check("2fa|" + userId);
    }

    private void check(String key) {
        var probe = buckets.get(key, k -> newBucket()).tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            throw new RateLimitedException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    private static Bucket newBucket() {
        return Bucket.builder()
            .addLimit(Bandwidth.builder()
                .capacity(ATTEMPTS_PER_MINUTE)
                .refillIntervally(ATTEMPTS_PER_MINUTE, Duration.ofMinutes(1))
                .build())
            .build();
    }
}
