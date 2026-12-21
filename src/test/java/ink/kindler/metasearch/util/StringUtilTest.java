package ink.kindler.metasearch.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class StringUtilTest {

  @Test
  void shouldRemoveQuotes() {
    var quotedString = "My name is \"John\". My last name is \"Doe\".";

    var unquotedString = StringUtil.removeAllQuote(quotedString);

    assertThat(unquotedString).isEqualTo("My name is John. My last name is Doe.");
  }

  @MethodSource("stringCases")
  @ParameterizedTest
  void shouldCheckWhetherStringHasDesiredLength(String str, boolean isDesiredLength) {
    assertThat(StringUtil.isDesiredLength(str, 5)).isEqualTo(isDesiredLength);
  }

  private static Stream<Arguments> stringCases() {
    return Stream.of(
        Arguments.of("", false),
        Arguments.of(null, false),
        Arguments.of("Hello", true),
        Arguments.of("Hi", true),
        Arguments.of("Discussion", false)
    );
  }

  @MethodSource("gutenbergNames")
  @ParameterizedTest
  void shouldConvertGutenbergNamesToDisplayNames(String gutenbergName, String displayName) {
    assertThat(StringUtil.toDisplayName(gutenbergName)).isEqualTo(displayName);
  }

  private static Stream<Arguments> gutenbergNames() {
    return Stream.of(
        Arguments.of("Austen, Jane", "Jane Austen"),
        Arguments.of("Lewis, C. S. (Clive Staples)", "C. S. Lewis"),
        Arguments.of("King, Martin Luther, Jr.", "Martin Luther King"),
        Arguments.of("Homer", "Homer"),
        Arguments.of("  Twain, Mark  ", "Mark Twain")
    );
  }

  @MethodSource("booleanModeQueries")
  @ParameterizedTest
  void shouldBuildBooleanModeQuery(String raw, String booleanModeQuery) {
    assertThat(StringUtil.toBooleanModeQuery(raw)).isEqualTo(booleanModeQuery);
  }

  private static Stream<Arguments> booleanModeQueries() {
    return Stream.of(
        Arguments.of("Pride and Prejudice", "+pride* +and* +prejudice*"),
        Arguments.of("pride prej", "+pride* +prej*"),
        Arguments.of("The Invisible Man", "+invisible* +man*"),
        Arguments.of("of", ""),
        Arguments.of("C++ & Java!", "+java*"),
        Arguments.of("1984", "+1984*"),
        Arguments.of("Les Misérables", "+les* +misérables*")
    );
  }
}