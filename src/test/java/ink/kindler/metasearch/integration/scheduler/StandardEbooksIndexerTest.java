package ink.kindler.metasearch.integration.scheduler;

import ink.kindler.metasearch.integration.service.StandardEbooksIntegration;
import ink.kindler.metasearch.integration.service.model.StandardEbooksBook;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.service.BookSyncService;
import ink.kindler.metasearch.service.SyncResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StandardEbooksIndexerTest {

  @InjectMocks
  private StandardEbooksIndexer standardEbooksIndexer;

  @Mock
  private StandardEbooksIntegration standardEbooksIntegration;

  @Mock
  private BookSyncService bookSyncService;

  @Test
  void shouldSyncEbooksOfStandardEbooksLibrary() {
    when(standardEbooksIntegration.retrieveAllEbooksFromFeed()).thenReturn(stubStandardEbooksBooks());
    when(bookSyncService.sync(eq(Provider.STANDARD_EBOOKS), any())).thenReturn(new SyncResult(2, 0, 0, 0, 0, false));

    standardEbooksIndexer.indexEbooks();

    verify(bookSyncService).sync(eq(Provider.STANDARD_EBOOKS), any());
  }

  @Test
  void shouldNotSyncWhenStandardEbooksReturnsNoResult() {
    when(standardEbooksIntegration.retrieveAllEbooksFromFeed()).thenReturn(List.of());

    standardEbooksIndexer.indexEbooks();

    verify(bookSyncService, never()).sync(any(), any());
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
