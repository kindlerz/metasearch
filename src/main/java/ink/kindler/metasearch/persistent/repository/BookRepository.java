package ink.kindler.metasearch.persistent.repository;

import ink.kindler.metasearch.persistent.entity.Book;
import ink.kindler.metasearch.persistent.entity.Provider;
import ink.kindler.metasearch.persistent.projection.BookOverview;
import ink.kindler.metasearch.persistent.projection.SourceRef;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

  @Query("""
        SELECT b.id AS id,
            b.title AS title,
            b.author AS author,
            b.coverImageUrl AS coverImageUrl,
            b.googleCoverImageUrl As googleCoverImageUrl
        FROM Book b
        WHERE b.provider = :provider
          AND (LOWER(b.author) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(b.title) LIKE LOWER(CONCAT('%', :query, '%')))
        ORDER BY b.author ASC, b.title ASC
      """)
  List<BookOverview> searchBooks(@Param("provider") Provider provider, @Param("query") String query, Pageable pageable);

  // Exact title first, then title prefix, then full-text relevance
  @Query(value = """
        SELECT b.id AS id,
            b.title AS title,
            b.author AS author,
            b.cover_image_url AS coverImageUrl,
            b.google_cover_image_url AS googleCoverImageUrl
        FROM book b
        WHERE b.provider = :provider
          AND MATCH(b.title, b.author) AGAINST(:booleanQuery IN BOOLEAN MODE)
        ORDER BY LOWER(b.title) = LOWER(:rawQuery) DESC,
            LOWER(b.title) LIKE CONCAT(LOWER(:rawQuery), '%') DESC,
            MATCH(b.title, b.author) AGAINST(:booleanQuery IN BOOLEAN MODE) DESC,
            b.title ASC
      """, nativeQuery = true)
  List<BookOverview> searchBooksFullText(@Param("provider") String provider, @Param("booleanQuery") String booleanQuery,
      @Param("rawQuery") String rawQuery, Pageable pageable);

  // Bulk delete; book_summary rows go through the ON DELETE CASCADE foreign key
  @Modifying
  @Query("DELETE FROM Book b WHERE b.provider = :provider")
  int deleteAllByProvider(@Param("provider") Provider provider);

  @Modifying
  @Query("DELETE FROM Book b WHERE b.id IN :ids")
  int deleteByIdIn(@Param("ids") Collection<Long> ids);

  @Query("SELECT new ink.kindler.metasearch.persistent.projection.SourceRef(b.id, b.sourceId, b.sourceHash) FROM Book b WHERE b.provider = :provider AND b.sourceId IS NOT NULL")
  List<SourceRef> findSourceRefs(@Param("provider") Provider provider);

  int countByProvider(Provider provider);
}
