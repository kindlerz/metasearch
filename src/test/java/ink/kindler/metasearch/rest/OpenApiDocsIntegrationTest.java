package ink.kindler.metasearch.rest;

import ink.kindler.metasearch.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"spring.task.scheduling.enabled=false"})
@AutoConfigureRestTestClient
class OpenApiDocsIntegrationTest {

  @Autowired
  private RestTestClient restTestClient;

  @Test
  void shouldServeApiDocs() {
    var body = restTestClient.get().uri("/v3/api-docs")
        .exchange()
        .expectStatus().isOk()
        .expectBody(String.class)
        .returnResult()
        .getResponseBody();

    assertThat(body).contains("/v1/books/search", "/v1/books/{id}", "GUTENBERG_AUSTRALIA");
  }

  @Test
  void shouldServeSwaggerUi() {
    restTestClient.get().uri("/swagger-ui/index.html")
        .exchange()
        .expectStatus().isOk();
  }
}
