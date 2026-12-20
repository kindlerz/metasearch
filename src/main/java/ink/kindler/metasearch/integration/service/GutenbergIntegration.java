package ink.kindler.metasearch.integration.service;

import ink.kindler.metasearch.integration.service.model.GutenbergBook;

import java.util.stream.Stream;

public interface GutenbergIntegration {
  /**
   * Downloads the weekly RDF archive and streams its text books. The caller must close the stream,
   * which deletes the downloaded archive.
   *
   * @throws GutenbergCatalogException when the archive can't be downloaded
   */
  Stream<GutenbergBook> streamCatalog();
}
