package ink.kindler.metasearch.integration.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@ConfigurationProperties(prefix = "gutenberg")
@Component
public class GutenbergProperties {
  private String rdfUrl;

  public String getRdfUrl() {
    return rdfUrl;
  }

  void setRdfUrl(String rdfUrl) {
    this.rdfUrl = rdfUrl;
  }
}
