package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Strict, tiny JSON reader and writer for the ledger wire format.
 *
 * <p>Only the subset the ledger messages need is supported: objects, arrays, strings, numbers,
 * booleans and null. Documents are capped at {@value #MAX_LENGTH} characters and at {@value
 * #MAX_DEPTH} nested containers, duplicate keys are rejected, and every failure is an {@link
 * InvalidLedgerInputException}.
 */
public final class Json {

  /** Largest accepted document, in characters. */
  public static final int MAX_LENGTH = 65_536;

  /** Largest accepted nesting of objects and arrays. */
  public static final int MAX_DEPTH = 8;

  /** Stable code of the failures raised by this class. */
  public static final String INVALID_JSON = "LEDGER_INVALID_JSON";

  private Json() {}

  /**
   * Parses a document into maps, lists, strings, decimals, booleans and null.
   *
   * @param document the JSON text
   * @return the parsed value
   * @throws InvalidLedgerInputException when the document is malformed or too large
   */
  public static Object parse(String document) {
    return new Reader(document).readDocument();
  }

  /**
   * Parses a document that must be a JSON object.
   *
   * @param document the JSON text
   * @return the parsed object
   * @throws InvalidLedgerInputException when the document is not an object or is malformed
   */
  public static Map<String, Object> parseObject(String document) {
    return new Reader(document).readTopLevelObject();
  }

  /**
   * Writes a value as compact JSON.
   *
   * @param value maps with string keys, lists, strings, decimals, integers, booleans or null
   * @return the JSON text
   * @throws InvalidLedgerInputException when the value nests too deeply or has another type
   */
  public static String write(Object value) {
    StringBuilder out = new StringBuilder();
    writeValue(value, out, 0);
    return out.toString();
  }

  static String requireString(Map<String, Object> node, String field) {
    Object value = node.get(field);
    if (!(value instanceof String text)) {
      throw error("field '" + field + "' must be a string");
    }
    return text;
  }

  static String optionalString(Map<String, Object> node, String field, String fallback) {
    Object value = node.get(field);
    if (value == null) {
      return fallback;
    }
    if (!(value instanceof String text)) {
      throw error("field '" + field + "' must be a string");
    }
    return text;
  }

  static List<Object> requireArray(Map<String, Object> node, String field) {
    Object value = node.get(field);
    if (!(value instanceof List<?> list)) {
      throw error("field '" + field + "' must be an array");
    }
    List<Object> copy = new ArrayList<>(list.size());
    for (Object element : list) {
      copy.add(element);
    }
    return copy;
  }

  static Map<String, Object> requireObject(Object value, String field) {
    if (!(value instanceof Map<?, ?> map)) {
      throw error("field '" + field + "' must be an object");
    }
    Map<String, Object> copy = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      if (!(entry.getKey() instanceof String key)) {
        throw error("field '" + field + "' has a non-string key");
      }
      copy.put(key, entry.getValue());
    }
    return copy;
  }

  static BigDecimal requireDecimal(Map<String, Object> node, String field) {
    Object value = node.get(field);
    if (value instanceof BigDecimal number) {
      return number;
    }
    if (value instanceof String text && text.strip().length() <= 32) {
      try {
        return new BigDecimal(text.strip());
      } catch (NumberFormatException failure) {
        throw error("field '" + field + "' must be a decimal");
      }
    }
    throw error("field '" + field + "' must be a decimal");
  }

  private static InvalidLedgerInputException error(String message) {
    return new InvalidLedgerInputException(INVALID_JSON, message);
  }

  private static void writeValue(Object value, StringBuilder out, int depth) {
    if (depth > MAX_DEPTH) {
      throw error("document nested deeper than " + MAX_DEPTH);
    }
    if (value == null) {
      out.append("null");
      return;
    }
    if (value instanceof String text) {
      writeString(text, out);
      return;
    }
    if (value instanceof BigDecimal number) {
      out.append(number.toPlainString());
      return;
    }
    if (value instanceof Integer number) {
      out.append(number.intValue());
      return;
    }
    if (value instanceof Boolean flag) {
      out.append(flag.booleanValue() ? "true" : "false");
      return;
    }
    if (value instanceof Map<?, ?> map) {
      writeObject(map, out, depth);
      return;
    }
    if (value instanceof List<?> list) {
      writeArray(list, out, depth);
      return;
    }
    throw error("unsupported value of type " + value.getClass().getName());
  }

  private static void writeObject(Map<?, ?> map, StringBuilder out, int depth) {
    out.append('{');
    boolean first = true;
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      if (!(entry.getKey() instanceof String key)) {
        throw error("object keys must be strings");
      }
      if (!first) {
        out.append(',');
      }
      first = false;
      writeString(key, out);
      out.append(':');
      writeValue(entry.getValue(), out, depth + 1);
    }
    out.append('}');
  }

  private static void writeArray(List<?> list, StringBuilder out, int depth) {
    out.append('[');
    for (int i = 0; i < list.size(); i++) {
      if (i > 0) {
        out.append(',');
      }
      writeValue(list.get(i), out, depth + 1);
    }
    out.append(']');
  }

  private static void writeString(String value, StringBuilder out) {
    out.append('"');
    for (int i = 0; i < value.length(); i++) {
      char character = value.charAt(i);
      switch (character) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\b' -> out.append("\\b");
        case '\f' -> out.append("\\f");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (character < 0x20) {
            out.append("\\u").append(hex4(character));
          } else {
            out.append(character);
          }
        }
      }
    }
    out.append('"');
  }

  private static String hex4(char value) {
    String hex = Integer.toHexString(value);
    return "0".repeat(4 - hex.length()) + hex;
  }

  /** Recursive-descent reader over one bounded document. */
  private static final class Reader {

    private final String source;
    private int index;

    private Reader(String source) {
      if (source == null) {
        throw new NullPointerException("document");
      }
      if (source.length() > MAX_LENGTH) {
        throw error("document exceeds " + MAX_LENGTH + " characters");
      }
      this.source = source;
    }

    private Object readDocument() {
      Object value = readValue(0);
      skipWhitespace();
      if (index != source.length()) {
        throw error("trailing content at position " + index);
      }
      return value;
    }

    private Map<String, Object> readTopLevelObject() {
      skipWhitespace();
      if (index >= source.length() || source.charAt(index) != '{') {
        throw error("document is not a JSON object");
      }
      Map<String, Object> value = readObject(0);
      skipWhitespace();
      if (index != source.length()) {
        throw error("trailing content at position " + index);
      }
      return value;
    }

    private Object readValue(int depth) {
      if (depth > MAX_DEPTH) {
        throw error("document nested deeper than " + MAX_DEPTH);
      }
      skipWhitespace();
      char character = peek();
      return switch (character) {
        case '{' -> readObject(depth);
        case '[' -> readArray(depth);
        case '"' -> readString();
        case 't' -> {
          expectLiteral("true");
          yield Boolean.TRUE;
        }
        case 'f' -> {
          expectLiteral("false");
          yield Boolean.FALSE;
        }
        case 'n' -> {
          expectLiteral("null");
          yield null;
        }
        default -> readNumber();
      };
    }

    private Map<String, Object> readObject(int depth) {
      index++;
      Map<String, Object> result = new LinkedHashMap<>();
      skipWhitespace();
      if (peek() == '}') {
        index++;
        return result;
      }
      while (true) {
        skipWhitespace();
        if (peek() != '"') {
          throw error("expected a key at position " + index);
        }
        String key = readString();
        skipWhitespace();
        if (peek() != ':') {
          throw error("expected ':' at position " + index);
        }
        index++;
        Object value = readValue(depth + 1);
        if (result.containsKey(key)) {
          throw error("duplicate key '" + key + "'");
        }
        result.put(key, value);
        skipWhitespace();
        char separator = peek();
        index++;
        if (separator == '}') {
          return result;
        }
        if (separator != ',') {
          throw error("expected ',' or '}' at position " + (index - 1));
        }
      }
    }

    private List<Object> readArray(int depth) {
      index++;
      List<Object> result = new ArrayList<>();
      skipWhitespace();
      if (peek() == ']') {
        index++;
        return result;
      }
      while (true) {
        result.add(readValue(depth + 1));
        skipWhitespace();
        char separator = peek();
        index++;
        if (separator == ']') {
          return result;
        }
        if (separator != ',') {
          throw error("expected ',' or ']' at position " + (index - 1));
        }
      }
    }

    private String readString() {
      index++;
      StringBuilder out = new StringBuilder();
      while (true) {
        if (index >= source.length()) {
          throw error("unterminated string");
        }
        char character = source.charAt(index);
        index++;
        if (character == '"') {
          return out.toString();
        }
        if (character == '\\') {
          out.append(readEscape());
        } else if (character < 0x20) {
          throw error("control character in string");
        } else {
          out.append(character);
        }
      }
    }

    private char readEscape() {
      if (index >= source.length()) {
        throw error("unterminated escape");
      }
      char escape = source.charAt(index);
      index++;
      return switch (escape) {
        case '"' -> '"';
        case '\\' -> '\\';
        case '/' -> '/';
        case 'b' -> '\b';
        case 'f' -> '\f';
        case 'n' -> '\n';
        case 'r' -> '\r';
        case 't' -> '\t';
        case 'u' -> readUnicodeEscape();
        default -> throw error("invalid escape sequence");
      };
    }

    private char readUnicodeEscape() {
      if (index + 4 > source.length()) {
        throw error("truncated unicode escape");
      }
      String hex = source.substring(index, index + 4);
      for (int i = 0; i < hex.length(); i++) {
        char digit = hex.charAt(i);
        boolean valid =
            (digit >= '0' && digit <= '9')
                || (digit >= 'a' && digit <= 'f')
                || (digit >= 'A' && digit <= 'F');
        if (!valid) {
          throw error("invalid unicode escape");
        }
      }
      index += 4;
      return (char) Integer.parseInt(hex, 16);
    }

    private BigDecimal readNumber() {
      int start = index;
      while (index < source.length() && isNumberCharacter(source.charAt(index))) {
        index++;
      }
      if (start == index) {
        throw error("unexpected character at position " + start);
      }
      try {
        return new BigDecimal(source.substring(start, index));
      } catch (NumberFormatException failure) {
        throw error("invalid number at position " + start);
      }
    }

    private static boolean isNumberCharacter(char character) {
      return (character >= '0' && character <= '9')
          || character == '-'
          || character == '+'
          || character == '.'
          || character == 'e'
          || character == 'E';
    }

    private void expectLiteral(String literal) {
      if (!source.startsWith(literal, index)) {
        throw error("unexpected token at position " + index);
      }
      index += literal.length();
    }

    private char peek() {
      if (index >= source.length()) {
        throw error("unexpected end of document");
      }
      return source.charAt(index);
    }

    private void skipWhitespace() {
      while (index < source.length()) {
        char character = source.charAt(index);
        if (character == ' ' || character == '\t' || character == '\n' || character == '\r') {
          index++;
        } else {
          return;
        }
      }
    }
  }
}
