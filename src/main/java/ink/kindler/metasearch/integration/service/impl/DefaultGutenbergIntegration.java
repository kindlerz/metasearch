package ink.kindler.metasearch.integration.service.impl;

import ink.kindler.metasearch.integration.configuration.GutenbergProperties;
import ink.kindler.metasearch.integration.service.GutenbergCatalogException;
import ink.kindler.metasearch.integration.service.GutenbergIntegration;
import ink.kindler.metasearch.integration.service.model.GutenbergBook;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.slf4j.Logger;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static ink.kindler.metasearch.util.StringUtil.toDisplayName;

@Component
public class DefaultGutenbergIntegration implements GutenbergIntegration {
  private static final Logger logger = LoggerFactory.getLogger(DefaultGutenbergIntegration.class);
  private static final int MAX_TITLE_LENGTH = 512;
  private static final int MAX_AUTHOR_LENGTH = 255;
  private static final String RDF_NAMESPACE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";

  private final RestClient restClient;
  private final GutenbergProperties gutenbergProperties;
  private final XMLInputFactory xmlInputFactory;

  public DefaultGutenbergIntegration(RestClient.Builder restClientBuilder, GutenbergProperties gutenbergProperties) {
    this.gutenbergProperties = gutenbergProperties;
    // Caps the whole download, body included, so a stalled transfer can't hold the single scheduler thread forever
    this.restClient = restClientBuilder
        .requestFactory(ClientHttpRequestFactoryBuilder.jdk()
            .build(HttpClientSettings.defaults().withReadTimeout(gutenbergProperties.getDownloadTimeout())))
        .defaultHeader(HttpHeaders.USER_AGENT, "metasearch (+https://kindler.ink)")
        .build();
    // The archive comes from the internet, so no DTDs and no external entities (XXE)
    this.xmlInputFactory = XMLInputFactory.newFactory();
    xmlInputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    xmlInputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
  }

  @Override
  public Stream<GutenbergBook> streamCatalog() {
    var archive = download();
    try {
      var tar = new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(Files.newInputStream(archive))));
      return StreamSupport.stream(Spliterators.spliteratorUnknownSize(new BookIterator(tar), Spliterator.ORDERED | Spliterator.NONNULL), false)
          .onClose(() -> {
            closeQuietly(tar);
            deleteQuietly(archive);
          });
    } catch (IOException exception) {
      deleteQuietly(archive);
      throw new GutenbergCatalogException("Failed to open the Gutenberg RDF archive", exception);
    }
  }

  private Path download() {
    Path archive = null;
    HttpStatusCode status;
    try {
      archive = Files.createTempFile("gutenberg-rdf", ".tar.bz2");
      var target = archive;
      status = restClient.get()
          .uri(gutenbergProperties.getRdfUrl())
          .exchange((request, response) -> {
            if (response.getStatusCode().is2xxSuccessful()) {
              Files.copy(response.getBody(), target, StandardCopyOption.REPLACE_EXISTING);
            }
            return response.getStatusCode();
          });
    } catch (IOException | RestClientException exception) {
      if (archive != null) {
        deleteQuietly(archive);
      }
      throw new GutenbergCatalogException("Failed to download the Gutenberg RDF archive", exception);
    }
    if (!status.is2xxSuccessful()) {
      deleteQuietly(archive);
      throw new GutenbergCatalogException("Gutenberg RDF archive download returned " + status, null);
    }
    return archive;
  }

  private GutenbergBook parse(InputStream rdf) throws XMLStreamException {
    // The JDK parser closes its input at the end of a document, which would close the whole tar stream
    var reader = xmlInputFactory.createXMLStreamReader(new FilterInputStream(rdf) {
      @Override
      public void close() {
        // the tar stream is closed by the stream's onClose
      }
    });
    try {
      String number = null;
      String type = null;
      String title = null;
      String summary = null;
      var authors = new ArrayList<String>();
      var inCreator = false;
      var inType = false;
      while (reader.hasNext()) {
        var event = reader.next();
        if (event == XMLStreamConstants.END_ELEMENT) {
          switch (reader.getLocalName()) {
            case "creator" -> inCreator = false;
            case "type" -> inType = false;
            default -> { }
          }
        }
        if (event != XMLStreamConstants.START_ELEMENT) {
          continue;
        }
        // Local names are unique enough in Gutenberg RDF; translators and editors sit outside dcterms:creator
        switch (reader.getLocalName()) {
          case "ebook" -> number = reader.getAttributeValue(RDF_NAMESPACE, "about");
          case "creator" -> inCreator = true;
          case "type" -> inType = true;
          case "name" -> {
            if (inCreator) {
              authors.add(toDisplayName(reader.getElementText()));
            }
          }
          case "value" -> {
            if (inType) {
              type = reader.getElementText().trim();
            }
          }
          case "title" -> {
            if (title == null) {
              title = reader.getElementText().trim().replaceAll("\\s*\\R\\s*", ": ");
            }
          }
          case "marc520" -> {
            if (summary == null) {
              summary = reader.getElementText().trim();
            }
          }
          default -> { }
        }
      }
      if (number == null || title == null || !"Text".equals(type)) {
        return null;
      }
      return new GutenbergBook(
          number.substring(number.lastIndexOf('/') + 1),
          truncate(title, MAX_TITLE_LENGTH),
          authors.isEmpty() ? "Unknown" : truncate(String.join(", ", authors), MAX_AUTHOR_LENGTH),
          summary == null ? "" : summary);
    } finally {
      reader.close();
    }
  }

  private static String truncate(String value, int maxLength) {
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }

  private static void closeQuietly(InputStream stream) {
    try {
      stream.close();
    } catch (IOException exception) {
      logger.warn("Failed to close the Gutenberg RDF archive", exception);
    }
  }

  private static void deleteQuietly(Path archive) {
    try {
      Files.deleteIfExists(archive);
    } catch (IOException exception) {
      logger.error("Failed to delete the Gutenberg RDF archive {}", archive, exception);
    }
  }

  private final class BookIterator implements Iterator<GutenbergBook> {
    private final TarArchiveInputStream tar;
    private GutenbergBook next;

    private BookIterator(TarArchiveInputStream tar) {
      this.tar = tar;
    }

    @Override
    public boolean hasNext() {
      try {
        while (next == null) {
          var entry = tar.getNextEntry();
          if (entry == null) {
            return false;
          }
          if (!entry.isFile() || !entry.getName().endsWith(".rdf")) {
            continue;
          }
          try {
            next = parse(tar);
          } catch (XMLStreamException exception) {
            logger.warn("Skipping malformed Gutenberg RDF entry {}: {}", entry.getName(), exception.getMessage());
          }
        }
        return true;
      } catch (IOException exception) {
        throw new UncheckedIOException("Failed to read the Gutenberg RDF archive", exception);
      }
    }

    @Override
    public GutenbergBook next() {
      if (!hasNext()) {
        throw new NoSuchElementException();
      }
      var book = next;
      next = null;
      return book;
    }
  }
}
