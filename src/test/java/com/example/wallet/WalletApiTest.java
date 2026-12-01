package com.example.wallet;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class WalletApiTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    private String createAccount(String owner) throws Exception {
        String body = mvc.perform(post("/api/v1/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"owner\":\"" + owner + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void deposit(String id, long amount) throws Exception {
        mvc.perform(post("/api/v1/accounts/" + id + "/deposits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":" + amount + "}"))
                .andExpect(status().isCreated());
    }

    @Test
    void createDepositTransferAndReadBalance() throws Exception {
        String a = createAccount("Asha");
        String b = createAccount("Ravi");
        deposit(a, 10_000);

        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"from\":\"" + a + "\",\"to\":\"" + b + "\",\"amount\":2500}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromBalance").value(7500))
                .andExpect(jsonPath("$.toBalance").value(2500));

        mvc.perform(get("/api/v1/accounts/" + a)).andExpect(jsonPath("$.balance").value(7500));
        mvc.perform(get("/api/v1/accounts/" + b)).andExpect(jsonPath("$.balance").value(2500));
    }

    @Test
    void overdrawingTransferIsRefusedWith422() throws Exception {
        String a = createAccount("Asha");
        String b = createAccount("Ravi");
        deposit(a, 500);

        mvc.perform(post("/api/v1/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"from\":\"" + a + "\",\"to\":\"" + b + "\",\"amount\":501}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("insufficient_funds"));

        mvc.perform(get("/api/v1/accounts/" + a)).andExpect(jsonPath("$.balance").value(500));
    }

    @Test
    void retriedDepositWithSameKeyCountsOnce() throws Exception {
        String a = createAccount("Asha");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/accounts/" + a + "/deposits")
                            .header("Idempotency-Key", "dep-" + a)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":700}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(get("/api/v1/accounts/" + a)).andExpect(jsonPath("$.balance").value(700));
    }

    @Test
    void badInputIsRejectedWith400() throws Exception {
        String a = createAccount("Asha");
        for (String bad : new String[]{"{\"amount\":0}", "{\"amount\":-5}", "{\"amount\":1.5}",
                "{\"amount\":\"100\"}", "{}"}) {
            mvc.perform(post("/api/v1/accounts/" + a + "/deposits")
                            .contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void unknownAccountIs404() throws Exception {
        mvc.perform(get("/api/v1/accounts/does-not-exist")).andExpect(status().isNotFound());
    }
}
