package ink.kindler.metasearch.integration.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@ConfigurationProperties(prefix = "gutenberg")
@Component
public class GutenbergProperties {
  private String rdfUrl;
  private Duration downloadTimeout;

  public String getRdfUrl() {
    return rdfUrl;
  }

  void setRdfUrl(String rdfUrl) {
    this.rdfUrl = rdfUrl;
  }

  public Duration getDownloadTimeout() {
    return downloadTimeout;
  }

  void setDownloadTimeout(Duration downloadTimeout) {
    this.downloadTimeout = downloadTimeout;
  }
}
