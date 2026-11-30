package mg.udx.projet_gest.purchasing;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours métier complet : demande → validation → devis → commande préparée
 * (docs/specs/09 §9.2 à §9.5).
 */
@SpringBootTest
@AutoConfigureMockMvc
class WorkflowApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void requestValidatedThenQuoteCreatesPreparedOrder() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String suffix = String.valueOf(System.nanoTime());

        // 1. Un demandeur dédié (séparation des tâches respectée).
        String created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNumber":"WF-%s","firstName":"Work","lastName":"Flow",
                                 "email":"wf%s@example.mg","roles":["DEMANDEUR"]}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String userId = JsonPath.read(created, "$.user.id");

        String reset = mockMvc.perform(post("/api/v1/users/" + userId + "/password-reset")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String demandeur = login("wf" + suffix + "@example.mg", JsonPath.read(reset, "$.temporaryPassword"));

        // 2. Demande sous le seuil : un seul niveau de validation.
        String request = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + demandeur)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Test workflow %s",
                                  "justification":"Justification de test suffisamment longue pour la règle.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":2000000,
                                  "lines":[{"designation":"Onduleur","quantity":2,"unit":"UNITE","estimatedPrice":1000000}]
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String requestId = JsonPath.read(request, "$.id");

        mockMvc.perform(post("/api/v1/purchase-requests/" + requestId + "/submit")
                        .header("Authorization", "Bearer " + demandeur))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE_VALIDATION"));

        // 3. Approbation par un autre utilisateur.
        String approvals = mockMvc.perform(get("/api/v1/purchase-requests/" + requestId + "/approvals")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String approvalId = JsonPath.read(approvals, "$[0].id");

        mockMvc.perform(post("/api/v1/approvals/" + approvalId + "/approve")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Conforme\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDEE"));

        // 4. Devis, comparaison, sélection → commande préparée.
        String suppliers = mockMvc.perform(get("/api/v1/suppliers?size=5")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String supplierId = JsonPath.read(suppliers, "$.content[0].id");

        String quote = mockMvc.perform(post("/api/v1/purchase-requests/" + requestId + "/quotes")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplierId":"%s","amount":1800000,"leadTimeDays":10,"comment":"Offre retenue"}
                                """.formatted(supplierId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String quoteId = JsonPath.read(quote, "$.id");

        String order = mockMvc.perform(post("/api/v1/quotes/" + quoteId + "/retain")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPAREE"))
                .andReturn().getResponse().getContentAsString();

        assertThat((String) JsonPath.read(order, "$.orderNumber")).matches("BC-\\d{4}-\\d{4}");
        assertThat(((Number) JsonPath.read(order, "$.totalAmount")).doubleValue()).isEqualTo(1_800_000d);
        String orderId = JsonPath.read(order, "$.id");

        mockMvc.perform(get("/api/v1/purchase-requests/" + requestId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMMANDE_PASSEE"));

        // 5. Cycle de vie de la commande et bon de commande PDF.
        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/send")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENVOYEE"));

        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/send")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/confirm")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMEE"));

        byte[] pdf = mockMvc.perform(get("/api/v1/purchase-orders/" + orderId + "/document")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(1_000);

        // 6. Réceptions partielles : 1/2, dépassement refusé, puis 2/2.
        String lineId = JsonPath.read(mockMvc.perform(get("/api/v1/purchase-orders/" + orderId)
                        .header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString(), "$.lines[0].id");

        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/receptions")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receptionDate":"2026-11-05","deliveryNoteNo":"BL-1",
                                 "lines":[{"orderLineId":"%s","quantityReceived":1,"condition":"NEUF"}]}
                                """.formatted(lineId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARTIELLE"));

        mockMvc.perform(get("/api/v1/purchase-orders/" + orderId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVREE_PARTIELLEMENT"))
                .andExpect(jsonPath("$.lines[0].receivedQuantity").value(1))
                .andExpect(jsonPath("$.lines[0].remainingQuantity").value(1));

        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/receptions")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receptionDate":"2026-11-05",
                                 "lines":[{"orderLineId":"%s","quantityReceived":5}]}
                                """.formatted(lineId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RECEPTION_EXCEDENTAIRE"))
                .andExpect(jsonPath("$.fieldErrors['lines[0].quantityReceived']").exists());

        mockMvc.perform(post("/api/v1/purchase-orders/" + orderId + "/receptions")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receptionDate":"2026-11-06",
                                 "lines":[{"orderLineId":"%s","quantityReceived":1,"condition":"BON"}]}
                                """.formatted(lineId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETE"));

        mockMvc.perform(get("/api/v1/purchase-orders/" + orderId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVREE"))
                .andExpect(jsonPath("$.receiptProgress").value(1.0))
                .andExpect(jsonPath("$.receptions.length()").value(2));

        mockMvc.perform(get("/api/v1/purchase-requests/" + requestId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEPTIONNEE"));

        // 7. Inventaire : une affectation, quota de la ligne, révocation.
        String assignable = mockMvc.perform(get("/api/v1/assignments/assignable-lines")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String createdOrderNumber = JsonPath.read(order, "$.orderNumber");
        List<java.util.Map<String, Object>> assignableLines = JsonPath.read(assignable, "$");
        String receptionLineId = assignableLines.stream()
                .filter(line -> createdOrderNumber.equals(line.get("orderNumber")))
                .map(line -> (String) line.get("receptionLineId"))
                .findFirst()
                .orElseThrow();

        String assignment = mockMvc.perform(post("/api/v1/assignments")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receptionLineId":"%s","condition":"NEUF","notes":"Remise contre décharge"}
                                """.formatted(receptionLineId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        String assignmentId = JsonPath.read(assignment, "$.id");
        assertThat((String) JsonPath.read(assignment, "$.inventoryNumber")).matches("[A-Z]{3,4}-\\d{4}-\\d{3}");

        // Une unité reçue = une affectation : la deuxième dépasse le quota de la ligne.
        mockMvc.perform(post("/api/v1/assignments")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"receptionLineId":"%s"}
                                """.formatted(receptionLineId)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/assignments/" + assignmentId + "/revoke")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Mutation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOQUEE"));

        mockMvc.perform(get("/api/v1/assignments/" + assignmentId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycle.orderNumber").value((String) JsonPath.read(order, "$.orderNumber")))
                .andExpect(jsonPath("$.lifecycle.history.length()").value(1));
    }

    @Test
    void selfValidationIsRejected() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String suffix = String.valueOf(System.nanoTime());

        // Un utilisateur cumulant DEMANDEUR et RESPONSABLE ne peut pas s'auto-valider.
        String created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNumber":"SV-%s","firstName":"Self","lastName":"Validator",
                                 "email":"sv%s@example.mg","roles":["DEMANDEUR","RESPONSABLE"]}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String userId = JsonPath.read(created, "$.user.id");
        String reset = mockMvc.perform(post("/api/v1/users/" + userId + "/password-reset")
                        .header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString();
        String token = login("sv" + suffix + "@example.mg", JsonPath.read(reset, "$.temporaryPassword"));

        String request = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Auto validation %s",
                                  "justification":"Demande de test pour vérifier la séparation des tâches.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":1000000,
                                  "lines":[{"designation":"Clavier","quantity":1,"unit":"UNITE","estimatedPrice":1000000}]
                                }
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String requestId = JsonPath.read(request, "$.id");

        mockMvc.perform(post("/api/v1/purchase-requests/" + requestId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String approvals = mockMvc.perform(get("/api/v1/purchase-requests/" + requestId + "/approvals")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String approvalId = JsonPath.read(approvals, "$[0].id");

        mockMvc.perform(post("/api/v1/approvals/" + approvalId + "/approve")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_VALIDATION"));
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
