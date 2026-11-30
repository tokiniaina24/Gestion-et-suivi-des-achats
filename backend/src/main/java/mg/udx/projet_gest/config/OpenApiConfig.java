package mg.udx.projet_gest.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI projetGestOpenApi(@Value("${app.info.version}") String version) {
        return new OpenAPI()
                .info(new Info()
                        .title("Gestion et suivi des achats — API")
                        .version(version)
                        .description("""
                                API REST du suivi des achats et acquisitions de biens.
                                Contrat détaillé : docs/specs/05-api-rest.md
                                """)
                        .contact(new Contact().name("Équipe projet").email("admin@example.mg"))
                        .license(new License().name("Usage interne")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .schemaRequirement("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT"));
    }
}
