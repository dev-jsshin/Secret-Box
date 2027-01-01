package com.secretbox.vault;

import com.fasterxml.jackson.databind.JsonNode;
import com.secretbox.ApiTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VaultAccessTest extends ApiTestSupport {

    private static final String ITEMS = "/api/v1/vault/items";

    @Test
    @DisplayName("다른 사용자의 항목은 보거나 바꿀 수 없다")
    void isolatesUsers() throws Exception {
        register(EMAIL);
        register("bob@example.com");
        String alice = bearer(EMAIL);
        String bob = bearer("bob@example.com");

        String id = read(send(post(ITEMS).header("Authorization", alice), Map.of(
            "itemType", "login", "encryptedData", base64("secret"), "encryptedIv", base64("iv")
        )).andExpect(status().isCreated())).get("id").asText();

        assertThat(items(bob)).isEmpty();
        send(put(ITEMS + "/" + id).header("Authorization", bob), Map.of(
            "encryptedData", base64("changed"), "encryptedIv", base64("iv"), "expectedVersion", 0
        )).andExpect(status().is4xxClientError());
        mvc.perform(get(ITEMS + "/" + id + "/history").header("Authorization", bob))
            .andExpect(status().is4xxClientError());
        mvc.perform(delete(ITEMS + "/" + id).header("Authorization", bob))
            .andExpect(status().is4xxClientError());

        assertThat(items(alice)).hasSize(1);
        assertThat(items(alice).get(0).get("encryptedData").asText()).isEqualTo(base64("secret"));
    }

    private String bearer(String email) throws Exception {
        return "Bearer " + loginOk(email).get("accessToken").asText();
    }

    private JsonNode items(String bearer) throws Exception {
        return read(mvc.perform(get(ITEMS).header("Authorization", bearer))
            .andExpect(status().isOk())).get("items");
    }
}
