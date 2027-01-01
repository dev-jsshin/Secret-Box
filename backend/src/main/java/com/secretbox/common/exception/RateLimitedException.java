package com.secretbox.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.Duration;

@Getter
public class RateLimitedException extends ApiException {

    private final long retryAfterSeconds;

    public RateLimitedException(Duration wait) {
        this(wait.toSeconds() + 1);
    }

    private RateLimitedException(long seconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
            "요청이 너무 많습니다.\n" + seconds + "초 후 다시 시도해주세요.");
        this.retryAfterSeconds = seconds;
    }
}
