package ink.kindler.metasearch.service;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.Provider;

import java.util.stream.Stream;

public interface BookSyncService {
  /**
   * Makes the stored books of the provider match the incoming ones, by source id: inserts new books, updates changed
   * ones in place (keeping their id) and deletes the ones missing from the feed, unless the feed looks truncated.
   */
  SyncResult sync(Provider provider, Stream<Book> incoming);
}
