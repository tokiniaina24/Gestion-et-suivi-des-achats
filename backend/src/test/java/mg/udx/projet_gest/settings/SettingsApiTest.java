package mg.udx.projet_gest.settings;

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

/**
 * Paramétrage applicatif (FR-AD1) : accès administrateur, validation des valeurs
 * et effet réel du seuil de validation sur le nombre de niveaux d'approbation.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SettingsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void settingsAreAdminOnly() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");

        mockMvc.perform(get("/api/v1/settings"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/settings")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key=='workflow.single_level_max_amount')].value").value("5000000"))
                .andExpect(jsonPath("$[?(@.key=='notifications.in_app_enabled')].type").value("BOOLEAN"));
    }

    @Test
    void invalidValueIsRejectedWithFieldError() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");

        mockMvc.perform(put("/api/v1/settings/workflow.levels_above_threshold")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"value":"7"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.value").exists());

        mockMvc.perform(put("/api/v1/settings/workflow.single_level_max_amount")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"value":"beaucoup"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void thresholdChangeDrivesApprovalLevels() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String suffix = String.valueOf(System.nanoTime());
        String demandeur = createRequester(admin, suffix);

        String requestId = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + demandeur)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Test seuil paramétrable %s",
                                  "justification":"Vérification du seuil de validation lu dans les paramètres.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":6000000,
                                  "lines":[{"designation":"Serveur","quantity":1,"unit":"UNITE","estimatedPrice":6000000}]
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(requestId, "$.id");

        try {
            // Seuil par défaut (5 000 000) : 6 000 000 impose deux niveaux.
            mockMvc.perform(post("/api/v1/purchase-requests/" + id + "/submit")
                            .header("Authorization", "Bearer " + demandeur))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/purchase-requests/" + id + "/approvals")
                            .header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));
        } finally {
            mockMvc.perform(put("/api/v1/settings/workflow.single_level_max_amount")
                            .header("Authorization", "Bearer " + admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"value":"10000000"}
                                    """))
                    .andExpect(status().isOk());
        }

        // Seuil relevé à 10 000 000 : une seule validation, sans redémarrage.
        String secondId = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + demandeur)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Test seuil relevé %s",
                                  "justification":"Seconde demande avec un seuil paramétré plus haut.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":6000000,
                                  "lines":[{"designation":"Serveur","quantity":1,"unit":"UNITE","estimatedPrice":6000000}]
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = JsonPath.read(secondId, "$.id");
        mockMvc.perform(post("/api/v1/purchase-requests/" + second + "/submit")
                        .header("Authorization", "Bearer " + demandeur))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE_VALIDATION"));
        mockMvc.perform(get("/api/v1/purchase-requests/" + second + "/approvals")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Remise du seuil d'origine pour ne pas influencer les autres tests.
        mockMvc.perform(put("/api/v1/settings/workflow.single_level_max_amount")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"value":"5000000"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("5000000"));
    }

    private String createRequester(String admin, String suffix) throws Exception {
        String created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNumber":"ST-%s","firstName":"Set","lastName":"Tings",
                                 "email":"st%s@example.mg","roles":["DEMANDEUR"]}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String userId = JsonPath.read(created, "$.user.id");
        String reset = mockMvc.perform(post("/api/v1/users/" + userId + "/password-reset")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return login("st" + suffix + "@example.mg", JsonPath.read(reset, "$.temporaryPassword"));
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");
        assertThat(token).isNotBlank();
        return token;
    }
}
