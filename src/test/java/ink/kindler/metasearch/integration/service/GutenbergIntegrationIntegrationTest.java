package ink.kindler.metasearch.integration.service;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import ink.kindler.metasearch.integration.configuration.GutenbergProperties;
import ink.kindler.metasearch.integration.service.impl.DefaultGutenbergIntegration;
import ink.kindler.metasearch.integration.service.model.GutenbergBook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// No Spring context: the integration only needs an HTTP server, not the database
class GutenbergIntegrationIntegrationTest {

  @RegisterExtension
  static WireMockExtension wireMock = WireMockExtension.newInstance()
      .options(wireMockConfig().dynamicPort().usingFilesUnderClasspath("wiremock/stubs"))
      .build();

  private final GutenbergIntegration gutenbergIntegration = integrationFor("/cache/epub/feeds/rdf-files.tar.bz2");

  @Test
  void shouldStreamTextBooksWithSummaries() {
    try (var books = gutenbergIntegration.streamCatalog()) {
      var byNumber = books.collect(Collectors.toMap(GutenbergBook::number, book -> book));

      // 9001 is a sound book and 9002 is malformed, so only the two texts come back
      assertThat(byNumber).containsOnlyKeys("1342", "2");
      var pride = byNumber.get("1342");
      assertThat(pride.title()).isEqualTo("Pride and Prejudice");
      assertThat(pride.author()).isEqualTo("Jane Austen");
      assertThat(pride.summary()).startsWith("\"Pride and Prejudice\" by Jane Austen");
      var billOfRights = byNumber.get("2");
      assertThat(billOfRights.title())
          .isEqualTo("The United States Bill of Rights: The Ten Original Amendments to the Constitution of the United States");
      assertThat(billOfRights.author()).isEqualTo("United States, James Madison");
      assertThat(billOfRights.summary()).isEmpty();
    }
  }

  @Test
  void shouldThrowWhenDownloadFails() {
    var integration = integrationFor("/cache/epub/feeds/broken.tar.bz2");

    assertThatThrownBy(integration::streamCatalog).isInstanceOf(GutenbergCatalogException.class);
  }

  @Test
  void shouldThrowWhenDownloadStalls() throws IOException {
    var before = tempArchives();
    var integration = integrationFor("/cache/epub/feeds/stalled.tar.bz2", Duration.ofSeconds(1));

    assertThatThrownBy(integration::streamCatalog).isInstanceOf(GutenbergCatalogException.class);
    assertThat(tempArchives()).isEqualTo(before);
  }

  @Test
  void shouldDeleteTempFileWhenStreamIsClosed() throws IOException {
    var before = tempArchives();

    try (var books = gutenbergIntegration.streamCatalog()) {
      assertThat(tempArchives()).hasSize(before.size() + 1);
      books.findFirst();
    }

    assertThat(tempArchives()).isEqualTo(before);
  }

  private static GutenbergIntegration integrationFor(String path) {
    return integrationFor(path, Duration.ofMinutes(1));
  }

  private static GutenbergIntegration integrationFor(String path, Duration downloadTimeout) {
    var properties = new GutenbergProperties();
    ReflectionTestUtils.setField(properties, "rdfUrl", wireMock.baseUrl() + path);
    ReflectionTestUtils.setField(properties, "downloadTimeout", downloadTimeout);
    return new DefaultGutenbergIntegration(RestClient.builder(), properties);
  }

  private Set<Path> tempArchives() throws IOException {
    try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
      return files.filter(path -> path.getFileName().toString().startsWith("gutenberg-rdf"))
          .collect(Collectors.toSet());
    }
  }
}
