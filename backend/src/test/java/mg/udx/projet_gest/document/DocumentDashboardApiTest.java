package mg.udx.projet_gest.document;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pièces jointes et tableau de bord (S9). */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentDashboardApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentLifecycleFollowsEntityAccess() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String requestId = createRequest(admin);

        MockMultipartFile file = new MockMultipartFile("file", "devis.pdf", "application/pdf",
                "%PDF-1.5 contenu de test".getBytes());

        String uploaded = mockMvc.perform(multipart("/api/v1/documents")
                        .file(file)
                        .param("entityType", "DEMANDE")
                        .param("entityId", requestId)
                        .param("docType", "DEVIS")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalName").value("devis.pdf"))
                .andReturn().getResponse().getContentAsString();
        String documentId = JsonPath.read(uploaded, "$.id");

        mockMvc.perform(get("/api/v1/documents")
                        .param("entityType", "DEMANDE")
                        .param("entityId", requestId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/documents/" + documentId + "/content")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        MockMultipartFile executable = new MockMultipartFile("file", "virus.exe",
                "application/x-msdownload", "MZ".getBytes());
        mockMvc.perform(multipart("/api/v1/documents")
                        .file(executable)
                        .param("entityType", "DEMANDE")
                        .param("entityId", requestId)
                        .param("docType", "AUTRE")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

        mockMvc.perform(delete("/api/v1/documents/" + documentId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/documents")
                        .param("entityType", "DEMANDE")
                        .param("entityId", requestId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void dashboardAggregatesAreScoped() throws Exception {
        String admin = login("admin@example.mg", "Admin@2026");
        String body = mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requests.total").isNumber())
                .andExpect(jsonPath("$.orders.delivered").isNumber())
                .andExpect(jsonPath("$.byCategory").isArray())
                .andReturn().getResponse().getContentAsString();

        assertThat(((Number) JsonPath.read(body, "$.totalPurchases")).doubleValue()).isGreaterThanOrEqualTo(0d);

        mockMvc.perform(get("/api/v1/dashboard/purchases-by-month").param("months", "6")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));

        mockMvc.perform(get("/api/v1/dashboard/pending")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validations").isNumber());
    }

    private String createRequest(String token) throws Exception {
        String body = mockMvc.perform(post("/api/v1/purchase-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "subject":"Support documentaire %d",
                                  "justification":"Demande créée pour vérifier les pièces jointes et leur périmètre.",
                                  "priority":"NORMALE",
                                  "estimatedBudget":500000,
                                  "lines":[{"designation":"Cartouche","quantity":2,"unit":"UNITE","estimatedPrice":250000}]
                                }
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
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
