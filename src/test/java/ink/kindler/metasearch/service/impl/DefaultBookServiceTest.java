package ink.kindler.metasearch.service.impl;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.BookOverview;
import ink.kindler.metasearch.persistent.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultBookServiceTest {

  @InjectMocks
  private DefaultBookService bookService;

  @Mock
  private BookRepository bookRepository;

  @Test
  void shouldPersistBook() {
    var book = mock(Book.class);

    bookService.saveBook(book);

    verify(bookRepository).save(book);
  }

  @Test
  void shouldPersistBooks() {
    var books = List.of(mock(Book.class), mock(Book.class));

    bookService.saveBooks(books);

    verify(bookRepository).saveAll(books);
  }

  @Test
  void shouldSearchBooksWithFullText() {
    var foundBooks = List.of(mock(BookOverview.class), mock(BookOverview.class));

    when(bookRepository.searchBooksFullText("GUTENBERG", "+pride* +prej*", "pride prej", PageRequest.of(0, 50)))
        .thenReturn(foundBooks);

    var result = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "pride prej");

    assertThat(result).isEqualTo(foundBooks);
  }

  @Test
  void shouldFallBackToLikeSearchWhenNoWordIsUsable() {
    var foundBooks = List.of(mock(BookOverview.class));

    when(bookRepository.searchBooks(Provider.GUTENBERG, "of", PageRequest.of(0, 50))).thenReturn(foundBooks);

    var result = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "of");

    assertThat(result).isEqualTo(foundBooks);
    verify(bookRepository, never()).searchBooksFullText(any(), any(), any(), any());
  }

  @Test
  void shouldFallBackToLikeSearchWhenFullTextFindsNothing() {
    var foundBooks = List.of(mock(BookOverview.class));

    when(bookRepository.searchBooksFullText("GUTENBERG", "+國演義*", "國演義", PageRequest.of(0, 50))).thenReturn(List.of());
    when(bookRepository.searchBooks(Provider.GUTENBERG, "國演義", PageRequest.of(0, 50))).thenReturn(foundBooks);

    var result = bookService.searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, "國演義");

    assertThat(result).isEqualTo(foundBooks);
  }

  @Test
  void shouldFindBookById() {
    var foundBook = Optional.of(mock(Book.class));

    when(bookRepository.findById(1L)).thenReturn(foundBook);

    var result = bookService.getBookById(1L);

    assertThat(result).isEqualTo(foundBook);
  }

  @Test
  void shouldDeleteAllBooks() {
    bookService.deleteAll(Provider.STANDARD_EBOOKS);

    verify(bookRepository).deleteAllByProvider(Provider.STANDARD_EBOOKS);
  }

  @Test
  void shouldCountAvailableBooksByProvider() {
    bookService.countAvailableBooks(Provider.STANDARD_EBOOKS);

    verify(bookRepository).countByProvider(Provider.STANDARD_EBOOKS);
  }

}