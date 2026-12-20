package ink.kindler.metasearch.util;

import org.springframework.util.StringUtils;

public class StringUtil {
  private StringUtil() {

  }

  public static String removeAllQuote(String str) {
    return StringUtils.replace(str, "\"", "");
  }

  public static boolean isDesiredLength(String str, int maxLength) {
    return StringUtils.hasLength(str) && str.length() <= maxLength;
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
