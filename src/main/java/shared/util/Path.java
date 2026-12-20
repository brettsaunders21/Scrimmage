package shared.util;

import java.io.File;

/**
 * Filepath parser for cross-systems
 */
public class Path {

  private static final String SOURCE_RESOURCES = parse("src", "main", "resources");

  public static String getResourcesPath() {
    return System.getProperty("scrimmage.resources", SOURCE_RESOURCES);
  }

  /**
   * Parses a string array into a valid filepath for the user's system
   *
   * @param args String array of folder names
   * @return String representing valid filepath
   */
  public static String parse(String... args) {
    StringBuilder buffer = new StringBuilder();
    for (int i = 0; i < args.length - 1; i++) {
      buffer.append(args[i] + File.separator);
    }
    buffer.append(args[args.length - 1]);
    return buffer.toString();
  }

  /**
   * Parses a filepath using File.seperator
   *
   * @param path Filepath to parse
   * @return Filepath valid for user's system
   */
  public static String convert(String path) {
    String converted = path.replace('/', File.separatorChar).trim();
    if (converted.startsWith(SOURCE_RESOURCES + File.separator)) {
      return getResourcesPath() + converted.substring(SOURCE_RESOURCES.length());
    }
    return converted;
  }
}
