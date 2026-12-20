package ink.kindler.metasearch.configuration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SwaggerConfigurationTest {

  @Test
  void shouldDescribeApi() {
    var info = new SwaggerConfiguration().apiInfo().getInfo();

    assertThat(info.getTitle()).isEqualTo("Metasearch API documentation");
    assertThat(info.getDescription()).isEqualTo("Search public domain libraries indexed by Kindler");
    assertThat(info.getVersion()).isEqualTo("v1");
    assertThat(info.getContact().getName()).isEqualTo("Kasra Madadipouya");
    assertThat(info.getContact().getUrl()).isEqualTo("https://kindler.ink");
    assertThat(info.getLicense().getName()).isEqualTo("GNU General Public License v3.0 or later");
    assertThat(info.getLicense().getIdentifier()).isEqualTo("GPL-3.0-or-later");
    assertThat(info.getLicense().getUrl()).isEqualTo("https://github.com/kindlerz/metasearch/blob/master/LICENSE");
  }
}
