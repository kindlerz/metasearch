package ink.kindler.metasearch.util;

import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class StringUtil {
  private StringUtil() {

  }

  public static String removeAllQuote(String str) {
    return StringUtils.replace(str, "\"", "");
  }

  public static boolean isDesiredLength(String str, int maxLength) {
    return StringUtils.hasLength(str) && str.length() <= maxLength;
  }

  // InnoDB's default FULLTEXT stopwords; a required stopword term would match nothing
  private static final Set<String> STOPWORDS = Set.of("a", "about", "an", "are", "as", "at", "be", "by", "com", "de",
      "en", "for", "from", "how", "i", "in", "is", "it", "la", "of", "on", "or", "that", "the", "this", "to", "was",
      "what", "when", "where", "who", "will", "with", "und", "www");
  private static final int MIN_TOKEN_SIZE = 3; // innodb_ft_min_token_size default

  // Every usable word becomes a required prefix term; splitting on non-letters drops boolean operators
  public static String toBooleanModeQuery(String raw) {
    return Arrays.stream(raw.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
        .filter(word -> word.length() >= MIN_TOKEN_SIZE && !STOPWORDS.contains(word))
        .map(word -> "+" + word + "*")
        .collect(Collectors.joining(" "));
  }

  // Gutenberg stores "Last, First (Full names)"; anything after the second comma (Jr., dates) is dropped
  public static String toDisplayName(String gutenbergName) {
    var parts = gutenbergName.replaceAll("\\([^)]*\\)", "").split(",");
    if (parts.length < 2) {
      return gutenbergName.trim();
    }
    return parts[1].trim() + " " + parts[0].trim();
  }
}
