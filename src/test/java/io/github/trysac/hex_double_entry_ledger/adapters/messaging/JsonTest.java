package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

  @Test
  void parsesNestedDocuments() {
    Map<String, Object> root =
        Json.parseObject("{\"a\":\"text\",\"b\":[1,2.5,true,null],\"c\":{\"d\":\"e\"}}");
    assertEquals("text", root.get("a"));
    List<?> list = (List<?>) root.get("b");
    assertEquals(
        List.of(new BigDecimal("1"), new BigDecimal("2.5"), Boolean.TRUE), list.subList(0, 3));
    assertNull(list.get(3));
    assertEquals(Map.of("d", "e"), root.get("c"));
  }

  @Test
  void parsesEscapesAndUnicode() {
    assertEquals("a\"b\\c\nd\te", Json.parse("\"a\\\"b\\\\c\\nd\\te\""));
    assertEquals("A", Json.parse("\"\\u0041\""));
    assertEquals("/", Json.parse("\"\\/\""));
    assertEquals("\f\b\r", Json.parse("\"\\f\\b\\r\""));
  }

  @Test
  void parsesTopLevelScalars() {
    assertEquals(BigDecimal.ONE, Json.parse(" 1 "));
    assertEquals(Boolean.FALSE, Json.parse("false"));
    assertNull(Json.parse("null"));
  }

  @Test
  void rejectsMalformedDocuments() {
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("[]"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("{\"a\":1"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("{\"a\":1}x"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("{\"a\":1,\"a\":2}"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("{a:1}"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parseObject("{\"a\" 1}"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse(""));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("[1,]"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("[1 2]"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("\"unterminated"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("\"\\q\""));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("\"\\u00zz\""));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("\"\\u00"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("\"a\u0001b\""));
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse("nope"));
    assertThrows(NullPointerException.class, () -> Json.parse(null));
  }

  @Test
  void enforcesTheSizeAndDepthLimits() {
    assertThrows(
        InvalidLedgerInputException.class,
        () -> Json.parse("\"" + "a".repeat(Json.MAX_LENGTH) + "\""));
    String deep = "[".repeat(Json.MAX_DEPTH + 2) + "]".repeat(Json.MAX_DEPTH + 2);
    assertThrows(InvalidLedgerInputException.class, () -> Json.parse(deep));
  }

  @Test
  void writesCompactJson() {
    Map<String, Object> node = new LinkedHashMap<>();
    node.put("text", "a\"b\\c\n\u0001");
    node.put("number", new BigDecimal("10.00"));
    node.put("count", 2);
    node.put("flag", Boolean.TRUE);
    node.put("list", List.of("x"));
    node.put("nothing", null);
    String json = Json.write(node);
    assertTrue(json.contains("\"number\":10.00"));
    assertEquals(node.get("text"), Json.parseObject(json).get("text"));
    assertEquals(Boolean.TRUE, Json.parseObject(json).get("flag"));
  }

  @Test
  void rejectsUnsupportedValues() {
    assertThrows(InvalidLedgerInputException.class, () -> Json.write(new Object()));
    Map<Object, Object> badKey = new LinkedHashMap<>();
    badKey.put(1, "x");
    assertThrows(InvalidLedgerInputException.class, () -> Json.write(badKey));
  }

  @Test
  void rejectsInvalidFieldAccess() {
    Map<String, Object> node = new LinkedHashMap<>();
    node.put("text", 1);
    node.put("list", "x");
    node.put("decimal", "not a number");
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireString(node, "text"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireString(node, "missing"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireArray(node, "list"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireObject("x", "list"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireDecimal(node, "decimal"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.requireDecimal(node, "list"));
    assertEquals("fallback", Json.optionalString(node, "missing", "fallback"));
    assertThrows(InvalidLedgerInputException.class, () -> Json.optionalString(node, "text", "x"));
  }
}
