package ink.kindler.metasearch.integration.scheduler;

import ink.kindler.metasearch.TestcontainersConfiguration;
import ink.kindler.metasearch.WireMockTestConfig;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.service.BookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.wiremock.spring.ConfigureWireMock;
import org.wiremock.spring.EnableWireMock;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@EnableWireMock(@ConfigureWireMock(
    port = 0,
    filesUnderClasspath = "wiremock/stubs",
    configurationCustomizers = WireMockTestConfig.class))
@SpringBootTest(properties = {"spring.task.scheduling.enabled=false"})
class GutenbergIndexerIntegrationTest {

  @Autowired
  private GutenbergIndexer gutenbergIndexer;

  @Autowired
  private BookService bookService;

  @BeforeEach
  void cleanDatabase() {
    bookService.deleteAll(Provider.GUTENBERG);
  }

  @Test
  void shouldIndexGutenbergBooks() {
    gutenbergIndexer.indexBooks();

    assertThat(bookService.countAvailableBooks(Provider.GUTENBERG)).isEqualTo(2);
    var found = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "pride");
    assertThat(found).hasSize(1);
    var book = bookService.getBookById(found.getFirst().getId()).orElseThrow();
    assertThat(book.getEpubUrl()).isEqualTo("https://www.gutenberg.org/ebooks/1342.epub3.images");
    assertThat(book.getCoverImageUrl()).isEqualTo("https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg");
    assertThat(book.getSummary().getSummary()).startsWith("\"Pride and Prejudice\"");
  }

  @Test
  void shouldKeepIdsOnSecondRun() {
    gutenbergIndexer.indexBooks();
    var firstId = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "pride").getFirst().getId();

    gutenbergIndexer.indexBooks();

    var secondId = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "pride").getFirst().getId();
    assertThat(secondId).isEqualTo(firstId);
    assertThat(bookService.countAvailableBooks(Provider.GUTENBERG)).isEqualTo(2);
  }
}
