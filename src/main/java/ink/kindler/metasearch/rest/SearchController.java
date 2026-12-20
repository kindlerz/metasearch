package ink.kindler.metasearch.rest;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.BookOverview;
import ink.kindler.metasearch.rest.model.BookOverviewResponse;
import ink.kindler.metasearch.rest.model.BookResponse;
import ink.kindler.metasearch.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/books")
public class SearchController {

  private final SearchService searchService;

  public SearchController(SearchService searchService) {
    this.searchService = searchService;
  }

  @Operation(summary = "Search books of a provider by title or author")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Matching books, at most 50"),
      @ApiResponse(responseCode = "400", description = "Query is longer than 100 characters", content = @Content)
  })
  @GetMapping("/search")
  public ResponseEntity<List<BookOverviewResponse>> searchBook(
      @Parameter(description = "Library to search in") @RequestParam(name = "provider") Provider provider,
      @Parameter(description = "Title or author to search for, at most 100 characters") @RequestParam(name = "q") String query) {
    if (query.length() > 100) {
      return ResponseEntity.badRequest().build();
    }
    var books = searchService.search(provider, query).parallelStream().map(this::convertToBookOverview).toList();
    return ResponseEntity.ok().body(books);
  }

  @Operation(summary = "Get the details of a book, including download links and summary")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "The book"),
      @ApiResponse(responseCode = "404", description = "No book with this id", content = @Content)
  })
  @GetMapping("/{id}")
  public ResponseEntity<BookResponse> getBookDetailsById(
      @Parameter(description = "Book id returned by the search endpoint") @PathVariable("id") Long id) {
    return searchService.findBookById(id).map(this::convertToBookResponse)
        .map(ResponseEntity::ok)
        .orElse(ResponseEntity.notFound().build());
  }

  private BookOverviewResponse convertToBookOverview(BookOverview bookOverview) {
    return new BookOverviewResponse(
        bookOverview.getId(),
        bookOverview.getTitle(),
        bookOverview.getAuthor(),
        StringUtils.hasLength(bookOverview.getCoverImageUrl()) ? bookOverview.getCoverImageUrl() : bookOverview.getGoogleCoverImageUrl()
    );
  }

  private BookResponse convertToBookResponse(Book book) {
    return new BookResponse(
        book.getId(),
        book.getTitle(),
        book.getAuthor(),
        StringUtils.hasLength(book.getCoverImageUrl()) ? book.getCoverImageUrl() : book.getGoogleCoverImageUrl(),
        book.getEpubUrl(),
        book.getKoboUrl(),
        book.getMobiUrl(),
        book.getAzwUrl(),
        book.getHtmlUrl(),
        book.getSummary().getSummary()
    );
  }
}
