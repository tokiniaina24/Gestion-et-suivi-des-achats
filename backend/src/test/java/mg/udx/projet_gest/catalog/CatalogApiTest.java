package mg.udx.projet_gest.catalog;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Référentiels : unicité, suppression protégée, contrôle d'accès (doc 05 §5.5). */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void categoryWithItemsCannotBeDeleted() throws Exception {
        String token = adminToken();
        String suffix = String.valueOf(System.nanoTime() % 1_000_000);

        String category = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"T%s","label":"Catégorie test","position":99,"active":true}
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String categoryId = JsonPath.read(category, "$.id");

        String item = mockMvc.perform(post("/api/v1/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"T%s-A","label":"Article test","unit":"UNITE","categoryId":"%s","active":true}
                                """.formatted(suffix, categoryId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String itemId = JsonPath.read(item, "$.id");

        mockMvc.perform(delete("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/items/" + itemId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/categories/" + categoryId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void duplicateCategoryCodeIsRejected() throws Exception {
        String token = adminToken();
        String code = "D" + (System.nanoTime() % 1_000_000);

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","label":"Unique","position":50,"active":true}
                                """.formatted(code)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","label":"Doublon","position":51,"active":true}
                                """.formatted(code)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void demandeurCannotWriteReferentials() throws Exception {
        String admin = adminToken();
        String suffix = String.valueOf(System.nanoTime());
        String email = "lecteur" + suffix + "@example.mg";

        String created = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNumber":"LEC-%s","firstName":"Lecteur","lastName":"Test",
                                 "email":"%s","roles":["DEMANDEUR"]}
                                """.formatted(suffix, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String userId = JsonPath.read(created, "$.user.id");

        String reset = mockMvc.perform(post("/api/v1/users/" + userId + "/password-reset")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String temporaryPassword = JsonPath.read(reset, "$.temporaryPassword");

        String token = login(email, temporaryPassword);

        mockMvc.perform(get("/api/v1/items?size=5").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"NO","label":"Interdit","position":0,"active":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private String adminToken() throws Exception {
        return login("admin@example.mg", "Admin@2026");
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
