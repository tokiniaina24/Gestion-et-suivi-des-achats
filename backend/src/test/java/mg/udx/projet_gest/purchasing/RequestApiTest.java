package mg.udx.projet_gest.purchasing;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Demandes d'achat : brouillon, budget, soumission numérotée, immuabilité (doc 09 §9.2). */
@SpringBootTest
@AutoConfigureMockMvc
class RequestApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String PAYLOAD = """
            {
              "subject": "Test demande %s",
              "justification": "Justification suffisamment longue pour satisfaire la règle des vingt caractères.",
              "priority": "NORMALE",
              "estimatedBudget": %s,
              "lines": [
                {
                  "designation": "Ordinateur portable",
                  "quantity": 2,
                  "unit": "UNITE",
                  "estimatedPrice": 2500000
                }
              ]
            }
            """;

    @Test
    void draftHasNoNumberUntilSubmitted() throws Exception {
        String token = login("admin@example.mg", "Admin@2026");
        String suffix = String.valueOf(System.nanoTime());

        String created = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.formatted(suffix, "5000000")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.requestNumber").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String id = JsonPath.read(created, "$.id");

        String submitted = mockMvc.perform(post("/api/v1/purchase-requests/" + id + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE_VALIDATION"))
                .andReturn().getResponse().getContentAsString();

        String number = JsonPath.read(submitted, "$.requestNumber");
        assertThat(number).matches("DA-\\d{4}-\\d{5}");

        // Une demande soumise est figée.
        mockMvc.perform(put("/api/v1/purchase-requests/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.formatted(suffix, "5000000")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void budgetBelowLinesIsRejected() throws Exception {
        String token = login("admin@example.mg", "Admin@2026");

        mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.formatted(System.nanoTime(), "1000000")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUDGET_EXCEEDED"))
                .andExpect(jsonPath("$.fieldErrors.estimatedBudget").exists());
    }

    @Test
    void shortJustificationIsRejected() throws Exception {
        String token = login("admin@example.mg", "Admin@2026");

        mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject": "Justification courte",
                                  "justification": "Trop court",
                                  "priority": "NORMALE",
                                  "estimatedBudget": 1000000,
                                  "lines": [{"designation":"X","quantity":1,"unit":"UNITE","estimatedPrice":1000000}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void listIsPaginatedAndFilterable() throws Exception {
        String token = login("admin@example.mg", "Admin@2026");

        mockMvc.perform(get("/api/v1/purchase-requests?size=5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.content").isArray());
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }
}
