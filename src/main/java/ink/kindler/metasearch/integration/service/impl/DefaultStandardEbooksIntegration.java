package ink.kindler.metasearch.integration.service.impl;

import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndLink;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import ink.kindler.metasearch.integration.configuration.StandardEbooksProperties;
import ink.kindler.metasearch.integration.service.StandardEbooksIntegration;
import ink.kindler.metasearch.integration.service.model.StandardEbooksBook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static ink.kindler.metasearch.util.HtmlUtil.stripHtml;

@Component
public class DefaultStandardEbooksIntegration implements StandardEbooksIntegration {
  private static final Logger logger = LoggerFactory.getLogger(DefaultStandardEbooksIntegration.class);

  private final RestClient restClient;
  private final StandardEbooksProperties standardEbooksProperties;

  public DefaultStandardEbooksIntegration(RestClient.Builder restClientBuilder, StandardEbooksProperties standardEbooksProperties) {
    this.standardEbooksProperties = standardEbooksProperties;
    this.restClient = restClientBuilder
        .defaultHeaders(headers -> headers.setBasicAuth(standardEbooksProperties.getToken(), ""))
        .build();
  }

  @Override
  public List<StandardEbooksBook> retrieveAllEbooksFromFeed() {
    try {
      var body = restClient.get()
          .uri(standardEbooksProperties.getOpdsUrl())
          .accept(MediaType.APPLICATION_ATOM_XML)
          .retrieve()
          .body(Resource.class);
      return convertResponseBodyToFeedEntries(body)
          .parallelStream()
          .map(this::mapToBook).toList();
    } catch (RestClientResponseException exception) {
      logger.error("Request failed with status {}: {}", exception.getStatusCode(), exception.getResponseBodyAsString());
      return List.of();
    }
  }

  private StandardEbooksBook mapToBook(SyndEntry syndEntry) {
    return new StandardEbooksBook(
        syndEntry.getUri(),
        syndEntry.getTitle(),
        syndEntry.getAuthor(),
        findHref(syndEntry, link -> "http://opds-spec.org/image/thumbnail".equals(link.getRel())),
        stripHtml(syndEntry.getContents().getFirst().getValue()),
        // The first epub is the "Recommended compatible epub"; the "Advanced epub" comes after it
        findHref(syndEntry, link -> "application/epub+zip".equals(link.getType())),
        findHref(syndEntry, link -> "application/kepub+zip".equals(link.getType())),
        findHref(syndEntry, link -> "application/x-mobipocket-ebook".equals(link.getType())),
        findHref(syndEntry, link -> "http://opds-spec.org/acquisition/open-access".equals(link.getRel())
            && "application/xhtml+xml".equals(link.getType())),
        syndEntry.getUpdatedDate().toInstant()
    );
  }

  private String findHref(SyndEntry syndEntry, Predicate<SyndLink> match) {
    return syndEntry.getLinks().stream().filter(match).map(SyndLink::getHref).findFirst().orElse(null);
  }

  private List<SyndEntry> convertResponseBodyToFeedEntries(Resource body) {
    return getBodyAsInputStreamQuietly(body).map(this::getEntries).orElse(List.of());
  }

  private List<SyndEntry> getEntries(InputStream inputStream) {
    try {
      return new SyndFeedInput().build(new XmlReader(inputStream)).getEntries();
    } catch (FeedException | IOException exception) {
      logger.error("Failed to convert StandardEbooks response to Syndicate Entries", exception);
      return List.of();
    }
  }

  private Optional<InputStream> getBodyAsInputStreamQuietly(Resource body) {
    try {
      return Optional.of(body.getInputStream());
    } catch (IOException exception) {
      logger.error("Failed to get input stream of StandardEbooks response", exception);
    }
    return Optional.empty();
  }
}