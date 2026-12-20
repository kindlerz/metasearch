package ink.kindler.metasearch.integration.scheduler;

import ink.kindler.metasearch.integration.service.GutenbergCatalogException;
import ink.kindler.metasearch.integration.service.GutenbergIntegration;
import ink.kindler.metasearch.integration.service.model.GutenbergBook;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.service.BookSyncService;
import ink.kindler.metasearch.service.SyncResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GutenbergIndexerTest {

  @InjectMocks
  private GutenbergIndexer gutenbergIndexer;

  @Mock
  private GutenbergIntegration gutenbergIntegration;

  @Mock
  private BookSyncService bookSyncService;

  @Test
  void shouldNotSyncWhenDownloadFails() {
    when(gutenbergIntegration.streamCatalog()).thenThrow(new GutenbergCatalogException("503", null));

    gutenbergIndexer.indexBooks();

    verify(bookSyncService, never()).sync(any(), any());
  }

  @Test
  void shouldCloseCatalogStream() {
    var closed = new AtomicBoolean();
    when(gutenbergIntegration.streamCatalog()).thenReturn(
        Stream.of(new GutenbergBook("1342", "Pride and Prejudice", "Jane Austen", "")).onClose(() -> closed.set(true)));
    when(bookSyncService.sync(eq(Provider.GUTENBERG), any())).thenReturn(new SyncResult(1, 0, 0, 0, 0, false));

    gutenbergIndexer.indexBooks();

    assertThat(closed).isTrue();
  }
}
