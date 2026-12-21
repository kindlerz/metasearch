package ink.kindler.metasearch.persistent.repository;

import ink.kindler.metasearch.TestcontainersConfiguration;
import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.BookSummary;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.BookOverview;
import ink.kindler.metasearch.service.impl.DefaultBookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class BookRepositoryIntegrationTest {

  @Autowired
  private BookRepository bookRepository;

  @Autowired
  private BookSummaryRepository bookSummaryRepository;

  @BeforeEach
  void cleanDatabase() {
    bookRepository.deleteAll();
  }

  @Test
  void shouldFindBooksByProviderAndAuthorOrTitleLike() {
    var books = List.of(
        stubBook( "The Adventures of Tom Sawyer", "Mark Twain", Provider.STANDARD_EBOOKS),
        stubBook("Adventures of Huckleberry Finn", "Mark Twain", Provider.GUTENBERG),
        stubBook("Mark Zuckerberg", "Mark Zuckerberg", Provider.STANDARD_EBOOKS),
        stubBook("Nineteen Eighty-Four (1984)", "George Orwell", Provider.STANDARD_EBOOKS),
        stubBook("The Mark of Zorro", "Johnston McCulley", Provider.STANDARD_EBOOKS)
    );
    bookRepository.saveAll(books);

    var foundBooks = bookRepository.searchBooks(Provider.STANDARD_EBOOKS, "mArK", PageRequest.of(0, 10));

    assertThat(foundBooks).hasSize(3);

    assertThat(foundBooks.get(0).getTitle()).isEqualTo("The Mark of Zorro");
    assertThat(foundBooks.get(0).getAuthor()).isEqualTo("Johnston McCulley");

    assertThat(foundBooks.get(1).getTitle()).isEqualTo("The Adventures of Tom Sawyer");
    assertThat(foundBooks.get(1).getAuthor()).isEqualTo("Mark Twain");

    assertThat(foundBooks.get(2).getTitle()).isEqualTo("Mark Zuckerberg");
    assertThat(foundBooks.get(2).getAuthor()).isEqualTo("Mark Zuckerberg");
  }

  @Test
  void shouldDeleteAllEbooksByProvider() {
    var books = List.of(
        stubBook( "The Adventures of Tom Sawyer", "Mark Twain", Provider.STANDARD_EBOOKS),
        stubBook("Adventures of Huckleberry Finn", "Mark Twain", Provider.GUTENBERG),
        stubBook("Mark Zuckerberg", "Mark Zuckerberg", Provider.STANDARD_EBOOKS)
    );

    bookRepository.saveAll(books);
    bookRepository.deleteAllByProvider(Provider.STANDARD_EBOOKS);

    var availableBooks = bookRepository.findAll();

    assertThat(availableBooks).size().isEqualTo(1);
    assertThat(availableBooks.getFirst().getTitle()).isEqualTo("Adventures of Huckleberry Finn");
  }

  @Test
  void shouldDeleteBooksAndSummariesOfProviderInBulk() {
    bookRepository.saveAll(List.of(
        stubBook("The Adventures of Tom Sawyer", "Mark Twain", Provider.STANDARD_EBOOKS),
        stubBook("Mark Zuckerberg", "Mark Zuckerberg", Provider.STANDARD_EBOOKS),
        stubBook("Adventures of Huckleberry Finn", "Mark Twain", Provider.GUTENBERG)
    ));

    int deleted = bookRepository.deleteAllByProvider(Provider.STANDARD_EBOOKS);

    assertThat(deleted).isEqualTo(2);
    assertThat(bookRepository.countByProvider(Provider.STANDARD_EBOOKS)).isZero();
    assertThat(bookRepository.countByProvider(Provider.GUTENBERG)).isEqualTo(1);
    assertThat(bookSummaryRepository.count()).isEqualTo(1);
  }

  @Test
  void shouldReturnSourceRefsOfProviderOnly() {
    var withSource = stubBook("Dracula", "Bram Stoker", Provider.STANDARD_EBOOKS);
    withSource.setSourceId("se-1");
    withSource.setSourceHash("h1");
    var gutenberg = stubBook("Pride and Prejudice", "Jane Austen", Provider.GUTENBERG);
    gutenberg.setSourceId("1342");
    bookRepository.saveAll(List.of(
        withSource,
        stubBook("The Mark of Zorro", "Johnston McCulley", Provider.STANDARD_EBOOKS),
        gutenberg
    ));

    var refs = bookRepository.findSourceRefs(Provider.STANDARD_EBOOKS);

    assertThat(refs).hasSize(1);
    assertThat(refs.getFirst().id()).isEqualTo(withSource.getId());
    assertThat(refs.getFirst().sourceId()).isEqualTo("se-1");
    assertThat(refs.getFirst().sourceHash()).isEqualTo("h1");
  }

  @Test
  void shouldCountAvailableBooksByProvider() {
    var books = List.of(
        stubBook( "The Adventures of Tom Sawyer", "Mark Twain", Provider.STANDARD_EBOOKS),
        stubBook("Adventures of Huckleberry Finn", "Mark Twain", Provider.GUTENBERG),
        stubBook("Mark Zuckerberg", "Mark Zuckerberg", Provider.STANDARD_EBOOKS)
    );

    bookRepository.saveAll(books);

    int availableBookCount = bookRepository.countByProvider(Provider.STANDARD_EBOOKS);

    assertThat(availableBookCount).isEqualTo(2);
  }

  // FULLTEXT only sees committed rows, so these tests run outside the test-managed (rolled back) transaction
  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldMatchPartialWords() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("pride prej")).containsExactly("Pride and Prejudice");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldRankExactTitleFirst() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("dracula")).containsExactly("Dracula", "Dracula's Guest", "The Annotated Dracula");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldMatchAuthor() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("twain")).containsExactly("The Adventures of Tom Sawyer");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldRequireAllWords() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("mark zorro")).containsExactly("The Mark of Zorro");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldFallBackToLikeForStopwordOnlyQuery() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("of")).contains("The Mark of Zorro", "The Adventures of Tom Sawyer");
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldMatchAccentedPrefix() {
    saveFullTextFixture();

    assertThat(searchGutenbergTitles("misé")).containsExactly("Les Misérables");
  }

  private void saveFullTextFixture() {
    bookRepository.saveAll(List.of(
        stubBook("Dracula", "Bram Stoker", Provider.GUTENBERG),
        stubBook("Dracula's Guest", "Bram Stoker", Provider.GUTENBERG),
        stubBook("The Annotated Dracula", "Abe Author", Provider.GUTENBERG),
        stubBook("Pride and Prejudice", "Jane Austen", Provider.GUTENBERG),
        stubBook("The Mark of Zorro", "Johnston McCulley", Provider.GUTENBERG),
        stubBook("The Adventures of Tom Sawyer", "Mark Twain", Provider.GUTENBERG),
        stubBook("Les Misérables", "Victor Hugo", Provider.GUTENBERG),
        stubBook("Dracula", "Bram Stoker", Provider.STANDARD_EBOOKS)
    ));
  }

  private List<String> searchGutenbergTitles(String query) {
    return new DefaultBookService(bookRepository)
        .searchBooksByProviderAndTitleOrAuthorMatching(Provider.GUTENBERG, query)
        .stream().map(BookOverview::getTitle).toList();
  }

  private Book stubBook(String title, String author, Provider bookProvider) {
    var book = new Book();
    book.setTitle(title);
    book.setAuthor(author);
    book.setSummary(stubBookSummary(book));
    book.setCoverImageUrl("https://coverimageurl.com");
    book.setEpubUrl("https://epuburl.com");
    book.setKoboUrl("https://kobourl.com");
    book.setMobiUrl("https://mobiurl.com");
    book.setAzwUrl("https://azwurl.com");
    book.setHtmlUrl("https://htmlurl.com");
    book.setProvider(bookProvider);
    return book;
  }

  private BookSummary stubBookSummary(Book book) {
    var bookSummary = new BookSummary();
    bookSummary.setSummary("Test summary");
    bookSummary.setBook(book);
    return bookSummary;
  }
}