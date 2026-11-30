package mg.udx.projet_gest.search;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** S10 : notifications, recherche globale, export CSV, journal d'audit. */
@SpringBootTest
@AutoConfigureMockMvc
class Sprint10ApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void submissionNotifiesValidatorAndSearchFindsRequest() throws Exception {
        String demandeur = login("demandeur@example.mg", "Demo@2026x");
        String responsable = login("responsable@example.mg", "Demo@2026x");

        String created = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + demandeur)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Notification et recherche %d",
                                  "justification":"Demande de test pour la recherche globale et les notifications.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":250000,
                                  "lines":[{"designation":"Câble HDMI","quantity":1,"unit":"UNITE","estimatedPrice":250000}]
                                }
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String requestId = JsonPath.read(created, "$.id");

        mockMvc.perform(post("/api/v1/purchase-requests/" + requestId + "/submit")
                        .header("Authorization", "Bearer " + demandeur))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestNumber").isNotEmpty());

        String requestNumber = JsonPath.read(mockMvc.perform(get("/api/v1/purchase-requests/" + requestId)
                        .header("Authorization", "Bearer " + demandeur))
                .andReturn().getResponse().getContentAsString(), "$.requestNumber");

        String inbox = mockMvc.perform(get("/api/v1/notifications?unread=true&size=20")
                        .header("Authorization", "Bearer " + responsable))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<java.util.Map<String, Object>> notifications = JsonPath.read(inbox, "$.content");
        assertThat(notifications).anyMatch(notification ->
                "DEMANDE_SOUMISE".equals(notification.get("type"))
                        && String.valueOf(notification.get("title")).contains(requestNumber));

        String hits = mockMvc.perform(get("/api/v1/search").param("q", requestNumber)
                        .header("Authorization", "Bearer " + demandeur))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((List<Object>) JsonPath.read(hits, "$")).isNotEmpty();

        mockMvc.perform(post("/api/v1/notifications/read-all")
                        .header("Authorization", "Bearer " + responsable))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + responsable))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void exportCsvAndAuditLogRespectRoles() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String demandeur = login("demandeur@example.mg", "Demo@2026x");

        String csv = mockMvc.perform(get("/api/v1/exports/requests.csv")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("Numéro;Date;Objet");
        assertThat(csv).contains("DA-");

        mockMvc.perform(get("/api/v1/audit-log")
                        .header("Authorization", "Bearer " + demandeur))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/audit-log?action=SUBMIT&size=5")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("SUBMIT"));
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
