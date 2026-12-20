package ink.kindler.metasearch.integration.scheduler;

import ink.kindler.metasearch.integration.service.GutenbergCatalogException;
import ink.kindler.metasearch.integration.service.GutenbergIntegration;
import ink.kindler.metasearch.integration.service.model.GutenbergBook;
import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.BookSummary;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.service.BookSyncService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GutenbergIndexer {
  private final Logger logger = LoggerFactory.getLogger(GutenbergIndexer.class);
  private final GutenbergIntegration gutenbergIntegration;
  private final BookSyncService bookSyncService;

  public GutenbergIndexer(GutenbergIntegration gutenbergIntegration, BookSyncService bookSyncService) {
    this.gutenbergIntegration = gutenbergIntegration;
    this.bookSyncService = bookSyncService;
  }

  @Scheduled(cron = "${gutenberg.cron}", zone = "Europe/Berlin")
  @SchedulerLock(name = "GutenbergIndexer", lockAtMostFor = "3h")
  public void indexBooks() {
    logger.info("Started Gutenberg indexer");
    try (var books = gutenbergIntegration.streamCatalog()) {
      var result = bookSyncService.sync(Provider.GUTENBERG, books.map(this::convertToBook));
      logger.info("Finished Gutenberg indexer: {}", result);
    } catch (GutenbergCatalogException exception) {
      logger.error("Gutenberg catalog unavailable, skipping the database update", exception);
    }
  }

  private Book convertToBook(GutenbergBook gutenbergBook) {
    var number = gutenbergBook.number();
    var book = new Book();
    var bookSummary = new BookSummary();
    bookSummary.setSummary(gutenbergBook.summary());
    bookSummary.setBook(book);
    book.setSourceId(number);
    book.setTitle(gutenbergBook.title());
    book.setAuthor(gutenbergBook.author());
    book.setSummary(bookSummary);
    book.setCoverImageUrl("https://www.gutenberg.org/cache/epub/%s/pg%s.cover.medium.jpg".formatted(number, number));
    book.setEpubUrl("https://www.gutenberg.org/ebooks/%s.epub3.images".formatted(number));
    book.setAzwUrl("https://www.gutenberg.org/ebooks/%s.kf8.images".formatted(number));
    book.setMobiUrl("https://www.gutenberg.org/ebooks/%s.kindle.images".formatted(number));
    book.setHtmlUrl("https://www.gutenberg.org/ebooks/%s.html.images".formatted(number));
    book.setProvider(Provider.GUTENBERG);
    return book;
  }
}
