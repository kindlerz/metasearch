package ink.kindler.metasearch.service.impl;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.BookOverview;
import ink.kindler.metasearch.persistent.repository.BookRepository;
import ink.kindler.metasearch.service.BookService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static ink.kindler.metasearch.util.StringUtil.toBooleanModeQuery;

@Service
public class DefaultBookService implements BookService {
  private final BookRepository bookRepository;

  public DefaultBookService(BookRepository bookRepository) {
    this.bookRepository = bookRepository;
  }

  @Override
  public void saveBook(Book book) {
    bookRepository.save(book);
  }

  @Override
  public void saveBooks(List<Book> books) {
    bookRepository.saveAll(books);
  }

  @Override
  public List<BookOverview> searchBooksByProviderAndTitleOrAuthorMatching(Provider provider, String query) {
    var booleanQuery = toBooleanModeQuery(query);
    var found = booleanQuery.isEmpty()
        ? List.<BookOverview>of()
        : bookRepository.searchBooksFullText(provider.name(), booleanQuery, query, PageRequest.of(0, 50));
    // Fall back to LIKE when full-text can't match: stopword-only queries, or text InnoDB tokenizes differently (CJK, NFD)
    return found.isEmpty() ? bookRepository.searchBooks(provider, query, PageRequest.of(0, 50)) : found;
  }

  @Override
  public Optional<Book> getBookById(Long id) {
    return bookRepository.findById(id);
  }

  @Transactional
  @Override
  public void deleteAll(Provider provider) {
    bookRepository.deleteAllByProvider(provider);
  }

  @Override
  public int countAvailableBooks(Provider provider) {
    return bookRepository.countByProvider(provider);
  }
}
