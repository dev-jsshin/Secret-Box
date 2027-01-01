package com.secretbox.auth;

import com.secretbox.ApiTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RefreshTokenTest extends ApiTestSupport {

    @Test
    @DisplayName("갱신하면 새 토큰을 주고 이전 토큰은 못 쓰게 한다")
    void rotates() throws Exception {
        register(email);
        String first = loginOk(email).get("refreshToken").asText();

        String second = read(refresh(first).andExpect(status().isOk())).get("refreshToken").asText();

        assertThat(second).isNotEqualTo(first);
        refresh(first).andExpect(status().isUnauthorized());
        refresh(second).andExpect(status().isOk());
    }

    @Test
    @DisplayName("로그아웃한 토큰은 갱신할 수 없다")
    void rejectsAfterLogout() throws Exception {
        register(email);
        String token = loginOk(email).get("refreshToken").asText();

        send(post("/api/v1/auth/logout"), Map.of("refreshToken", token))
            .andExpect(status().isNoContent());

        refresh(token).andExpect(status().isUnauthorized());
    }

    private ResultActions refresh(String token) throws Exception {
        return send(post("/api/v1/auth/refresh"), Map.of("refreshToken", token));
    }
}
