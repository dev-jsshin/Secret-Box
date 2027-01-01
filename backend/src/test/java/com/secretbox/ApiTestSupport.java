package com.secretbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.secretbox.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestSupport {

    protected static final String AUTH_HASH = base64("auth-hash");
    protected static final String WRONG_HASH = base64("wrong-hash");

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository users;
    @Autowired private JdbcTemplate jdbc;

    /** 요청 제한이 테스트끼리 섞이지 않도록 테스트마다 다른 IP와 이메일을 쓴다. */
    protected String ip;
    protected String email;

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE users CASCADE");
        int n = SEQUENCE.incrementAndGet();
        ip = "10.0." + n / 256 + "." + n % 256;
        email = "alice" + n + "@example.com";
    }

    protected static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes());
    }

    protected ResultActions send(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return mvc.perform(request
            .header("X-Forwarded-For", ip)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body)));
    }

    protected ResultActions register(String email, int kdfIterations) throws Exception {
        return send(post("/api/v1/auth/register"), Map.of(
            "email", email,
            "authHash", AUTH_HASH,
            "kdfSalt", base64("0123456789abcdef"),
            "kdfIterations", kdfIterations,
            "kdfMemoryKb", 65536,
            "kdfParallelism", 4,
            "protectedDek", base64("protected-dek"),
            "protectedDekIv", base64("iv-12-bytes!")
        ));
    }

    protected void register(String email) throws Exception {
        register(email, 3).andExpect(status().isCreated());
    }

    protected ResultActions login(String email, String authHash) throws Exception {
        return send(post("/api/v1/auth/login"), Map.of("email", email, "authHash", authHash));
    }

    protected JsonNode loginOk(String email) throws Exception {
        return read(login(email, AUTH_HASH).andExpect(status().isOk()));
    }

    protected JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
