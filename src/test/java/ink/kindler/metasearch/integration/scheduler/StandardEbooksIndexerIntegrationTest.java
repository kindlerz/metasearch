package ink.kindler.metasearch.integration.scheduler;

import ink.kindler.metasearch.TestcontainersConfiguration;
import ink.kindler.metasearch.integration.service.StandardEbooksIntegration;
import ink.kindler.metasearch.integration.service.model.StandardEbooksBook;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.service.BookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {"spring.task.scheduling.enabled=false"})
@Import(TestcontainersConfiguration.class)
class StandardEbooksIndexerIntegrationTest {

  @Autowired
  private StandardEbooksIndexer standardEbooksIndexer;

  @MockitoBean
  private StandardEbooksIntegration standardEbooksIntegration;

  @Autowired
  private BookService bookService;

  @BeforeEach
  void cleanDatabase() {
    bookService.deleteAll(Provider.STANDARD_EBOOKS);
  }

  @Test
  void shouldKeepIdsAcrossRuns() {
    when(standardEbooksIntegration.retrieveAllEbooksFromFeed()).thenReturn(stubStandardEbooksBooks());

    standardEbooksIndexer.indexEbooks();
    var firstIds = idsOf("Invisible", "Recollections");
    standardEbooksIndexer.indexEbooks();

    assertThat(idsOf("Invisible", "Recollections")).isEqualTo(firstIds);
    assertThat(bookService.countAvailableBooks(Provider.STANDARD_EBOOKS)).isEqualTo(2);
  }

  @Test
  void shouldUpdateChangedEntry() {
    var books = stubStandardEbooksBooks();
    when(standardEbooksIntegration.retrieveAllEbooksFromFeed()).thenReturn(books);
    standardEbooksIndexer.indexEbooks();
    var invisibleManId = idsOf("Invisible").getFirst();

    var changed = new ArrayList<>(books);
    var original = books.getFirst();
    changed.set(0, new StandardEbooksBook(original.id(), "The Invisible Man: A Grotesque Romance", original.author(),
        original.coverImage(), original.summary(), original.epub(), original.kobo(), original.azw(), original.html(),
        original.updatedAt()));
    when(standardEbooksIntegration.retrieveAllEbooksFromFeed()).thenReturn(changed);
    standardEbooksIndexer.indexEbooks();

    var found = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.STANDARD_EBOOKS, "Grotesque");
    assertThat(found).hasSize(1);
    assertThat(found.getFirst().getId()).isEqualTo(invisibleManId);
    assertThat(bookService.countAvailableBooks(Provider.STANDARD_EBOOKS)).isEqualTo(2);
  }

  private List<Long> idsOf(String... queries) {
    return Arrays.stream(queries)
        .map(query -> bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.STANDARD_EBOOKS, query).getFirst().getId())
        .toList();
  }

  private List<StandardEbooksBook> stubStandardEbooksBooks() {
    return List.of(new StandardEbooksBook(
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man",
            "The Invisible Man",
            "H. G. Wells",
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man/downloads/cover-thumbnail.jpg",
            "Griffin, a scientist...",
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man/downloads/h-g-wells_the-invisible-man.epub?source=feed",
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man/downloads/h-g-wells_the-invisible-man.kepub.epub?source=feed",
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man/downloads/h-g-wells_the-invisible-man.azw3?source=feed",
            "https://standardebooks.org/ebooks/h-g-wells/the-invisible-man/text/single-page",
            Instant.parse("2025-10-08T21:56:51Z")),
        new StandardEbooksBook(
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years",
            "Recollections of Full Years",
            "Helen Herron Taft",
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years/downloads/cover-thumbnail.jpg",
            "Helen Herron Taft served as First Lady...",
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years/downloads/helen-herron-taft_recollections-of-full-years.epub?source=feed",
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years/downloads/helen-herron-taft_recollections-of-full-years.kepub.epub?source=feed",
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years/downloads/helen-herron-taft_recollections-of-full-years.azw3?source=feed",
            "https://standardebooks.org/ebooks/helen-herron-taft/recollections-of-full-years/text/single-page",
            Instant.parse("2025-10-08T02:04:59Z"))
    );
  }
}
