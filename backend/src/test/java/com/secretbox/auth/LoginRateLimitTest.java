package com.secretbox.auth;

import com.secretbox.ApiTestSupport;
import com.secretbox.auth.service.JwtService;
import com.secretbox.user.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginRateLimitTest extends ApiTestSupport {

    @Autowired JwtService jwtService;

    @Test
    @DisplayName("IP를 바꿔도 같은 이메일은 분당 5번까지만 시도할 수 있다")
    void limitsByEmailAcrossIps() throws Exception {
        for (int i = 0; i < 5; i++) {
            ip = "10.1.0." + i;
            login("target@example.com", WRONG_HASH).andExpect(status().isUnauthorized());
        }

        ip = "10.1.0.5";
        login("Target@example.com", WRONG_HASH)
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
        login("other@example.com", WRONG_HASH).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("2FA 코드도 계정당 분당 5번까지만 시도할 수 있다")
    void limitsTwoFactorAcrossIps() throws Exception {
        register("totp@example.com");
        User user = users.findByEmail("totp@example.com").orElseThrow();
        user.setTotpSecret("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        user.setTwoFactorEnabled(true);
        users.save(user);
        var body = Map.of(
            "twoFactorToken", jwtService.issueTwoFactorToken(user.getId()),
            "code", "not-a-code");

        for (int i = 0; i < 5; i++) {
            ip = "10.2.0." + i;
            send(post("/api/v1/auth/login-2fa"), body).andExpect(status().isUnauthorized());
        }

        ip = "10.2.0.5";
        send(post("/api/v1/auth/login-2fa"), body).andExpect(status().isTooManyRequests());
    }
}
