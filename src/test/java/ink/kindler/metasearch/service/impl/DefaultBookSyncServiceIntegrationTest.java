package ink.kindler.metasearch.service.impl;

import ink.kindler.metasearch.TestcontainersConfiguration;
import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.BookSummary;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.repository.BookRepository;
import ink.kindler.metasearch.service.BookSyncService;
import ink.kindler.metasearch.service.SyncResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {"spring.task.scheduling.enabled=false"})
@Import(TestcontainersConfiguration.class)
class DefaultBookSyncServiceIntegrationTest {

  @Autowired
  private BookSyncService bookSyncService;

  @Autowired
  private BookRepository bookRepository;

  @Autowired
  private TransactionTemplate transactionTemplate;

  @BeforeEach
  void cleanDatabase() {
    bookRepository.deleteAll();
  }

  @Test
  void shouldInsertNewBooks() {
    var result = bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A"), book("2", "B")));

    assertThat(result).isEqualTo(new SyncResult(2, 0, 0, 0, 0, false));
    assertThat(bookRepository.countByProvider(Provider.GUTENBERG)).isEqualTo(2);
  }

  @Test
  void shouldKeepIdOfUnchangedBook() {
    bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A")));
    var firstId = idOf("1");

    var result = bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A")));

    assertThat(result).isEqualTo(new SyncResult(0, 0, 1, 0, 0, false));
    assertThat(idOf("1")).isEqualTo(firstId);
  }

  @Test
  void shouldUpdateChangedBookInPlace() {
    bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A")));
    var firstId = idOf("1");

    var result = bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "B")));

    assertThat(result).isEqualTo(new SyncResult(0, 1, 0, 0, 0, false));
    transactionTemplate.executeWithoutResult(status -> {
      var stored = bookRepository.findById(firstId).orElseThrow();
      assertThat(stored.getTitle()).isEqualTo("B");
      assertThat(stored.getSummary().getSummary()).isEqualTo("s-B");
    });
  }

  @Test
  void shouldDeleteBooksMissingFromFeed() {
    bookSyncService.sync(Provider.GUTENBERG, books(10));

    var result = bookSyncService.sync(Provider.GUTENBERG, books(9));

    assertThat(result.deleted()).isEqualTo(1);
    assertThat(result.deletionSkipped()).isFalse();
    assertThat(bookRepository.countByProvider(Provider.GUTENBERG)).isEqualTo(9);
  }

  @Test
  void shouldSkipDeletionWhenFeedLooksTruncated() {
    bookSyncService.sync(Provider.GUTENBERG, books(10));

    var result = bookSyncService.sync(Provider.GUTENBERG, books(5));

    assertThat(result.deleted()).isZero();
    assertThat(result.deletionSkipped()).isTrue();
    assertThat(bookRepository.countByProvider(Provider.GUTENBERG)).isEqualTo(10);
  }

  @Test
  void shouldKeepFirstOfDuplicateSourceIds() {
    var result = bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A"), book("1", "B")));

    assertThat(result.inserted()).isEqualTo(1);
    assertThat(bookRepository.findById(idOf("1")).orElseThrow().getTitle()).isEqualTo("A");
  }

  @Test
  void shouldSkipBookThatFailsAndSyncTheRest() {
    var tooLongTitle = "x".repeat(600);

    var result = bookSyncService.sync(Provider.GUTENBERG, Stream.of(book("1", "A"), book("2", tooLongTitle), book("3", "C")));

    assertThat(result).isEqualTo(new SyncResult(2, 0, 0, 1, 0, false));
    assertThat(bookRepository.countByProvider(Provider.GUTENBERG)).isEqualTo(2);
  }

  @Test
  void shouldNotTouchOtherProviders() {
    var standardEbook = book("se-1", "Dracula");
    standardEbook.setProvider(Provider.STANDARD_EBOOKS);
    bookRepository.save(standardEbook);

    bookSyncService.sync(Provider.GUTENBERG, Stream.empty());

    assertThat(bookRepository.countByProvider(Provider.STANDARD_EBOOKS)).isEqualTo(1);
  }

  private Long idOf(String sourceId) {
    return bookRepository.findSourceRefs(Provider.GUTENBERG).stream()
        .filter(ref -> ref.sourceId().equals(sourceId))
        .findFirst().orElseThrow().id();
  }

  private Stream<Book> books(int count) {
    return IntStream.rangeClosed(1, count).mapToObj(i -> book(String.valueOf(i), "Title " + i));
  }

  private Book book(String sourceId, String title) {
    var book = new Book();
    var summary = new BookSummary();
    summary.setSummary("s-" + title);
    summary.setBook(book);
    book.setSummary(summary);
    book.setSourceId(sourceId);
    book.setTitle(title);
    book.setAuthor("Author " + title);
    book.setCoverImageUrl("https://cover/" + sourceId);
    book.setEpubUrl("https://epub/" + sourceId);
    book.setKoboUrl("https://kobo/" + sourceId);
    book.setMobiUrl("https://mobi/" + sourceId);
    book.setAzwUrl("https://azw/" + sourceId);
    book.setHtmlUrl("https://html/" + sourceId);
    book.setProvider(Provider.GUTENBERG);
    return book;
  }
}
