package ink.kindler.metasearch.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfiguration {

  @Bean
  public OpenAPI apiInfo() {
    return new OpenAPI().info(new Info().title("Metasearch API documentation")
        .description("Search public domain libraries indexed by Kindler")
        .version("v1")
        .contact(new Contact().name("Kasra Madadipouya").url("https://kindler.ink")));
  }
}
