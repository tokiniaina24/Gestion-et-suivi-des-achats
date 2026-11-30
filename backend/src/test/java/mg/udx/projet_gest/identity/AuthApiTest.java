package mg.udx.projet_gest.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours d'authentification et d'autorisation (docs/specs/09 §9.1 et §9.3).
 * Suppose une base PostgreSQL accessible et les migrations appliquées
 * (comme le test de contexte généré par Spring Initializr).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String ADMIN_EMAIL = "admin@example.mg";
    private static final String ADMIN_PASSWORD = "Admin@2026";

    @Test
    void protectedEndpointRejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    @Test
    void loginReturnsTokenAndSessionCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(ADMIN_EMAIL, ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.roles[0]").value("ADMINISTRATEUR"))
                .andReturn();

        assertThat(result.getResponse().getHeader("Set-Cookie"))
                .isNotNull()
                .contains("refresh_token=")
                .contains("HttpOnly");
    }

    @Test
    void wrongPasswordIsRejectedWithGenericMessage() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"mauvais-mot-de-passe"}
                                """.formatted(ADMIN_EMAIL)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("Identifiants invalides."));
    }

    @Test
    void nonAdminCannotListUsers() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String email = "test" + suffix + "@example.mg";

        String adminToken = login(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeNumber": "TST-%s",
                                  "firstName": "Test",
                                  "lastName": "Utilisateur",
                                  "email": "%s",
                                  "roles": ["DEMANDEUR"]
                                }
                                """.formatted(suffix, email)))
                .andExpect(status().isCreated());

        String temporaryPassword;
        MvcResult created = mockMvc.perform(get("/api/v1/users?q=" + email)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andReturn();

        // Le mot de passe temporaire n'est pas relisible : on le réinitialise.
        String userId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(),
                "$.content[0].id");
        MvcResult reset = mockMvc.perform(post("/api/v1/users/" + userId + "/password-reset")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        temporaryPassword = com.jayway.jsonpath.JsonPath.read(reset.getResponse().getContentAsString(),
                "$.temporaryPassword");

        String userToken = login(email, temporaryPassword);

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
