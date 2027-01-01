package com.secretbox.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.secretbox.ApiTestSupport;
import com.secretbox.auth.service.JwtService;
import com.secretbox.user.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginTest extends ApiTestSupport {

    @Autowired JwtService jwtService;

    @Test
    @DisplayName("로그인하면 감싼 DEK를 그대로 돌려준다")
    void returnsProtectedDek() throws Exception {
        register(email);

        JsonNode body = loginOk(email);

        assertThat(body.get("protectedDek").asText()).isEqualTo(base64("protected-dek"));
        assertThat(body.get("accessToken").asText()).isNotBlank();
    }

    @Test
    @DisplayName("authHash는 받은 값 그대로 저장하지 않는다")
    void storesAuthHashHashed() throws Exception {
        register(email);

        assertThat(alice().getAuthHash()).startsWith("$argon2id$").doesNotContain(AUTH_HASH);
    }

    @Test
    @DisplayName("KDF 파라미터가 약하면 가입을 거부한다")
    void rejectsWeakKdf() throws Exception {
        register(email, 1)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("WEAK_KDF_PARAMS"));
    }

    @Test
    @DisplayName("5번 틀리면 계정을 잠근다")
    void locksAfterFiveFailures() throws Exception {
        register(email);

        for (int i = 0; i < 4; i++) {
            login(email, WRONG_HASH).andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
        }
        assertThat(alice().getLockedUntil()).isNull();

        login(email, WRONG_HASH).andExpect(jsonPath("$.error.code").value("ACCOUNT_LOCKED"));
        assertThat(alice().getLockedUntil()).isAfter(Instant.now());
    }

    @Test
    @DisplayName("잠긴 동안에는 비밀번호가 맞아도 로그인할 수 없다")
    void rejectsCorrectPasswordWhileLocked() throws Exception {
        register(email);
        User user = alice();
        user.setLockedUntil(Instant.now().plusSeconds(60));
        users.save(user);

        login(email, AUTH_HASH)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    @DisplayName("로그인에 성공하면 실패 횟수를 지운다")
    void resetsFailureCount() throws Exception {
        register(email);
        login(email, WRONG_HASH);
        assertThat(alice().getFailedLoginCount()).isEqualTo(1);

        loginOk(email);

        assertThat(alice().getFailedLoginCount()).isZero();
    }

    @Test
    @DisplayName("가입하지 않은 이메일에도 항상 같은 salt를 준다")
    void preLoginHidesUnknownEmail() throws Exception {
        String first = preLoginSalt("nobody@example.com");

        assertThat(preLoginSalt("nobody@example.com")).isEqualTo(first);
        assertThat(preLoginSalt("other@example.com")).isNotEqualTo(first);
    }

    @Test
    @DisplayName("2FA 중간 토큰으로는 API를 쓸 수 없다")
    void twoFactorTokenIsNotAccessToken() throws Exception {
        register(email);
        String token = jwtService.issueTwoFactorToken(alice().getId());

        mvc.perform(get("/api/v1/vault/items").header("Authorization", "Bearer " + token))
            .andExpect(status().is4xxClientError());
    }

    private User alice() {
        return users.findByEmail(email).orElseThrow();
    }

    private String preLoginSalt(String email) throws Exception {
        return read(send(post("/api/v1/auth/pre-login"), Map.of("email", email))
            .andExpect(status().isOk())).get("kdfSalt").asText();
    }
}
