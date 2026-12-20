package ink.kindler.metasearch.service.impl;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.BookSummary;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.SourceRef;
import ink.kindler.metasearch.persistent.repository.BookRepository;
import ink.kindler.metasearch.service.BookSyncService;
import ink.kindler.metasearch.service.SyncResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class DefaultBookSyncService implements BookSyncService {
  private static final Logger logger = LoggerFactory.getLogger(DefaultBookSyncService.class);
  private static final int CHUNK_SIZE = 500;
  private static final int DELETE_CHUNK_SIZE = 1000;
  // A feed with fewer books than this share of the stored ones is treated as truncated
  private static final double MIN_FEED_SHARE_FOR_DELETION = 0.9;

  private final BookRepository bookRepository;
  private final TransactionTemplate transactionTemplate;

  public DefaultBookSyncService(BookRepository bookRepository, PlatformTransactionManager transactionManager) {
    this.bookRepository = bookRepository;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  @Override
  public SyncResult sync(Provider provider, Stream<Book> incoming) {
    var existing = bookRepository.findSourceRefs(provider).stream()
        .collect(Collectors.toMap(SourceRef::sourceId, Function.identity()));
    var seen = new HashSet<String>();
    var counts = new int[4]; // inserted, updated, unchanged, failed

    var chunk = new ArrayList<Book>(CHUNK_SIZE);
    var iterator = incoming.iterator();
    while (iterator.hasNext()) {
      var book = iterator.next();
      if (book.getSourceId() != null && seen.add(book.getSourceId())) { // duplicates in the feed: keep the first
        chunk.add(book);
      } else if (book.getSourceId() == null) {
        logger.warn("Skipping {} book without source id: {}", provider, book.getTitle());
        counts[3]++;
      }
      if (chunk.size() == CHUNK_SIZE || (!iterator.hasNext() && !chunk.isEmpty())) {
        syncChunk(provider, chunk, existing, counts);
        chunk.clear();
      }
    }

    var missingIds = existing.values().stream()
        .filter(ref -> !seen.contains(ref.sourceId()))
        .map(SourceRef::id)
        .toList();
    var deletionSkipped = !existing.isEmpty() && seen.size() < existing.size() * MIN_FEED_SHARE_FOR_DELETION;
    var deleted = 0;
    if (deletionSkipped) {
      logger.warn("{} feed has {} books but {} are stored; looks truncated, skipping deletion of {} books",
          provider, seen.size(), existing.size(), missingIds.size());
    } else {
      deleted = deleteInChunks(missingIds);
    }

    var result = new SyncResult(counts[0], counts[1], counts[2], counts[3], deleted, deletionSkipped);
    logger.info("Synced {} books: {}", provider, result);
    return result;
  }

  // Each chunk commits on its own, so a large feed never becomes one huge transaction. If the chunk fails, its books
  // are retried one by one, so one bad book is skipped instead of stopping the whole sync.
  private void syncChunk(Provider provider, List<Book> chunk, Map<String, SourceRef> existing, int[] counts) {
    try {
      var outcomes = transactionTemplate.execute(status -> chunk.stream().map(book -> syncBook(provider, book, existing)).toList());
      Objects.requireNonNull(outcomes).forEach(outcome -> counts[outcome]++);
    } catch (RuntimeException chunkFailure) {
      for (var book : chunk) {
        try {
          counts[Objects.requireNonNull(transactionTemplate.execute(status -> syncBook(provider, book, existing)))]++;
        } catch (RuntimeException bookFailure) {
          logger.warn("Skipping {} book {} that failed to sync: {}", provider, book.getSourceId(), bookFailure.getMessage());
          counts[3]++;
        }
      }
    }
  }

  // Returns the index of the counter to increase: 0 inserted, 1 updated, 2 unchanged
  private int syncBook(Provider provider, Book book, Map<String, SourceRef> existing) {
    var hash = hashOf(book);
    var ref = existing.get(book.getSourceId());
    if (ref == null) {
      // Insert a fresh copy: a rolled-back insert leaves its generated id on the entity, which would break a retry
      var copy = new Book();
      copy.setProvider(provider);
      copy.setSourceId(book.getSourceId());
      copy.setGoogleCoverImageUrl(book.getGoogleCoverImageUrl());
      var summary = new BookSummary();
      summary.setBook(copy);
      copy.setSummary(summary);
      copyContent(book, copy);
      copy.setSourceHash(hash);
      bookRepository.save(copy);
      return 0;
    }
    if (hash.equals(ref.sourceHash())) {
      return 2;
    }
    var stored = bookRepository.findById(ref.id()).orElseThrow();
    copyContent(book, stored);
    stored.setSourceHash(hash);
    bookRepository.save(stored);
    return 1;
  }

  private int deleteInChunks(List<Long> ids) {
    var deleted = 0;
    for (int from = 0; from < ids.size(); from += DELETE_CHUNK_SIZE) {
      var part = ids.subList(from, Math.min(from + DELETE_CHUNK_SIZE, ids.size()));
      deleted += Objects.requireNonNull(transactionTemplate.execute(status -> bookRepository.deleteByIdIn(part)));
    }
    return deleted;
  }

  private static void copyContent(Book from, Book to) {
    to.setTitle(from.getTitle());
    to.setAuthor(from.getAuthor());
    to.setCoverImageUrl(from.getCoverImageUrl());
    to.setEpubUrl(from.getEpubUrl());
    to.setKoboUrl(from.getKoboUrl());
    to.setMobiUrl(from.getMobiUrl());
    to.setAzwUrl(from.getAzwUrl());
    to.setHtmlUrl(from.getHtmlUrl());
    to.getSummary().setSummary(from.getSummary().getSummary());
  }

  private static String hashOf(Book book) {
    var content = Stream.of(book.getTitle(), book.getAuthor(), book.getCoverImageUrl(), book.getEpubUrl(),
            book.getKoboUrl(), book.getMobiUrl(), book.getAzwUrl(), book.getHtmlUrl(), book.getSummary().getSummary())
        .map(value -> Objects.toString(value, ""))
        .collect(Collectors.joining("\u0000"));
    try {
      var digest = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is always available in the JDK", exception);
    }
  }
}
