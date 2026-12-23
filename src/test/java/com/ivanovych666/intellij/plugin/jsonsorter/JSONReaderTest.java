package com.ivanovych666.intellij.plugin.jsonsorter;

import org.junit.Test;

import static org.junit.Assert.*;

public class JSONReaderTest {

    @Test
    public void parsesEmptyObject() throws Exception {
        Object result = new JSONReader("{}").read();
        assertTrue(result instanceof JSONObject);
        assertTrue(((JSONObject) result).isEmpty());
    }

    @Test
    public void parsesEmptyArray() throws Exception {
        Object result = new JSONReader("[]").read();
        assertTrue(result instanceof JSONArray);
        assertTrue(((JSONArray) result).isEmpty());
    }

    @Test
    public void parsesFlatObjectWithVariousScalars() throws Exception {
        String json = "{\"str\":\"hello\",\"int\":42,\"neg\":-7,\"dec\":3.140,\"exp\":1e5,\"bool\":true,\"f\":false,\"n\":null}";
        JSONObject obj = (JSONObject) new JSONReader(json).read();

        assertEquals(8, obj.size());
        assertEquals(new JSONTuple("\"str\"", "\"hello\""), obj.get(0));
        assertEquals(new JSONTuple("\"int\"", "42"), obj.get(1));
        assertEquals(new JSONTuple("\"neg\"", "-7"), obj.get(2));
        assertEquals(new JSONTuple("\"dec\"", "3.140"), obj.get(3));
        assertEquals(new JSONTuple("\"exp\"", "1e5"), obj.get(4));
        assertEquals(new JSONTuple("\"bool\"", "true"), obj.get(5));
        assertEquals(new JSONTuple("\"f\"", "false"), obj.get(6));
        assertEquals(new JSONTuple("\"n\"", "null"), obj.get(7));
    }

    @Test
    public void parsesNestedObjectsAndArrays() throws Exception {
        String json = " { \n\t \"arr\" : [ 1 , { \"b\" : 2 , \"a\" : [ ] } ] \r\n } ";
        JSONObject root = (JSONObject) new JSONReader(json).read();

        assertEquals(1, root.size());
        assertEquals("\"arr\"", root.get(0).key());

        JSONArray arr = (JSONArray) root.get(0).value();
        assertEquals(2, arr.size());
        assertEquals("1", arr.get(0));

        JSONObject inner = (JSONObject) arr.get(1);
        assertEquals(2, inner.size());
        assertEquals("\"b\"", inner.get(0).key());
        assertEquals("2", inner.get(0).value());
        assertEquals("\"a\"", inner.get(1).key());
        assertTrue(inner.get(1).value() instanceof JSONArray);
        assertTrue(((JSONArray) inner.get(1).value()).isEmpty());
    }

    @Test
    public void parsesRootArray() throws Exception {
        JSONArray arr = (JSONArray) new JSONReader("[{\"b\":1,\"a\":2},\"x\",true]").read();
        assertEquals(3, arr.size());
        assertTrue(arr.get(0) instanceof JSONObject);
        assertEquals("\"x\"", arr.get(1));
        assertEquals("true", arr.get(2));
    }

    @Test
    public void parsesEscapedStringsAndQuotes() throws Exception {
        // Includes escaped quote at start of value (issue #1), escaped backslash before closing quote, unicode escape
        String json = "{\"\\\"k\":\"\\\"start\",\"path\":\"C:\\\\\",\"uni\":\"\\u0041\"}";
        JSONObject obj = (JSONObject) new JSONReader(json).read();

        assertEquals(3, obj.size());
        assertEquals("\"\\\"k\"", obj.get(0).key());
        assertEquals("\"\\\"start\"", obj.get(0).value());
        assertEquals("\"path\"", obj.get(1).key());
        assertEquals("\"C:\\\\\"", obj.get(1).value());
        assertEquals("\"uni\"", obj.get(2).key());
        assertEquals("\"\\u0041\"", obj.get(2).value());
    }

    @Test
    public void parsesIssue1EscapedDoubleQuotesAtStart() throws Exception {
        // Regression test for GitHub issue #1: escaped quotes at the start of keys and values
        String json = """
                {
                  "a": [],
                  "b": {
                    "\\" breaking test": "\\"  hard test",
                    "\\" and you failed": "sorry"
                  }
                }""";
        JSONObject root = (JSONObject) new JSONReader(json).read();
        assertEquals(2, root.size());

        JSONObject nested = (JSONObject) root.get(1).value();
        assertEquals(2, nested.size());
        assertEquals("\"\\\" breaking test\"", nested.get(0).key());
        assertEquals("\"\\\"  hard test\"", nested.get(0).value());
        assertEquals("\"\\\" and you failed\"", nested.get(1).key());
        assertEquals("\"sorry\"", nested.get(1).value());
    }

    @Test
    public void parsesEmptyStringKeyAndValue() throws Exception {
        JSONObject obj = (JSONObject) new JSONReader("{\"\":\"\"}").read();
        assertEquals(1, obj.size());
        assertEquals("\"\"", obj.get(0).key());
        assertEquals("\"\"", obj.get(0).value());
    }

    @Test
    public void preservesDuplicateKeys() throws Exception {
        JSONObject obj = (JSONObject) new JSONReader("{\"a\":1,\"b\":2,\"a\":3}").read();
        assertEquals(3, obj.size());
        assertEquals(new JSONTuple("\"a\"", "1"), obj.get(0));
        assertEquals(new JSONTuple("\"b\"", "2"), obj.get(1));
        assertEquals(new JSONTuple("\"a\"", "3"), obj.get(2));
    }

    @Test
    public void reportsErrorMessageAndPosition() {
        assertError("{\"a\": }", "Expected value.", 6);
        assertError("[1,]", "Expected value.", 3);
        assertError("{\"a\":1} x", "Unexpected content.", 8);
        assertError("{\"a\" 1}", "Expected `:`.", 5);
    }

    @Test
    public void reportsTruncatedInputAtItsEnd() {
        assertError("{\"a\":1", "Expected `}`.", 6);
        assertError("[1, 2", "Expected `]`.", 5);
        assertError("\"abc", "Expected `\"`.", 4);
    }

    private static void assertError(String input, String message, int position) {
        JSONReader reader = new JSONReader(input);
        Exception error = assertThrows(Exception.class, reader::read);
        assertEquals(message, error.getMessage());
        assertEquals(position, reader.getPosition());
    }

    @Test(expected = Exception.class)
    public void failsOnTrailingCommaInObject() throws Exception {
        new JSONReader("{\"a\":1,}").read();
    }

    @Test(expected = Exception.class)
    public void failsOnTrailingCommaInArray() throws Exception {
        new JSONReader("[1,2,]").read();
    }

    @Test(expected = Exception.class)
    public void failsOnEmptyInput() throws Exception {
        new JSONReader("").read();
    }

    @Test(expected = Exception.class)
    public void failsOnWhitespaceOnlyInput() throws Exception {
        new JSONReader("   \n\t  ").read();
    }

    @Test(expected = Exception.class)
    public void failsOnUnexpectedTrailingContent() throws Exception {
        new JSONReader("{\"a\":1} extra").read();
    }

    @Test(expected = Exception.class)
    public void failsOnUnclosedObject() throws Exception {
        new JSONReader("{\"a\":1").read();
    }

    @Test(expected = Exception.class)
    public void failsOnUnclosedArray() throws Exception {
        new JSONReader("[1, 2").read();
    }

    @Test(expected = Exception.class)
    public void failsOnUnclosedString() throws Exception {
        new JSONReader("{\"a\":\"unterminated}").read();
    }

    @Test(expected = Exception.class)
    public void failsOnMissingColon() throws Exception {
        new JSONReader("{\"a\" 1}").read();
    }

    @Test(expected = Exception.class)
    public void failsOnRawNewlineInString() throws Exception {
        new JSONReader("{\"a\":\"line1\nline2\"}").read();
    }

    @Test(expected = Exception.class)
    public void failsOnRawCarriageReturnInString() throws Exception {
        new JSONReader("{\"a\":\"line1\rline2\"}").read();
    }

    @Test(expected = Exception.class)
    public void failsOnNonStringObjectKey() throws Exception {
        new JSONReader("{a:1}").read();
    }

    @Test
    public void readsJsonWithLeadingUtf8Bom() throws Exception {
        JSONReader reader = new JSONReader("\uFEFF{\"a\":1}");
        assertEquals(1, ((JSONObject) reader.read()).size());
        assertTrue(reader.getFormat().bom);
    }

    @Test
    public void detectsNoBomWhenAbsent() {
        assertFalse(new JSONReader("{\"a\":1}").getFormat().bom);
    }

    @Test(expected = Exception.class)
    public void failsOnBomInsideContent() throws Exception {
        new JSONReader("{\uFEFF\"a\":1}").read();
    }

    @Test
    public void detectsCompactFormat() {
        JSONFormat format = new JSONReader("{\"b\":1,\"a\":2}").getFormat();
        assertEquals("", format.indent);
        assertEquals("\n", format.newLine);
        assertFalse(format.finalNewLine);
    }

    @Test
    public void detectsSpaceIndentLfAndFinalNewLine() {
        JSONFormat format = new JSONReader("{\n  \"b\": 1,\n  \"a\": 2\n}\n").getFormat();
        assertEquals("  ", format.indent);
        assertEquals("\n", format.newLine);
        assertTrue(format.finalNewLine);
    }

    @Test
    public void detectsTabIndentCrlfWithoutFinalNewLine() {
        JSONFormat format = new JSONReader("{\r\n\t\"b\": 1,\r\n\t\"a\": 2\r\n}").getFormat();
        assertEquals("\t", format.indent);
        assertEquals("\r\n", format.newLine);
        assertFalse(format.finalNewLine);
    }

    @Test
    public void detectsCrNewLineAndFourSpaceIndent() {
        JSONFormat format = new JSONReader("{\r    \"a\": 1\r}\r").getFormat();
        assertEquals("    ", format.indent);
        assertEquals("\r", format.newLine);
        assertTrue(format.finalNewLine);
    }

    @Test
    public void detectsFinalNewLineWithTrailingSpaces() {
        JSONFormat format = new JSONReader("{\n  \"a\": 1\n}\n  ").getFormat();
        assertTrue(format.finalNewLine);
    }

    @Test
    public void ignoresWhitespaceOnlyLinesWhenDetectingIndent() {
        JSONFormat format = new JSONReader("{\n \t \n    \"a\": 1,\n    \"b\": 2\n}").getFormat();
        assertEquals("    ", format.indent);
    }

    @Test
    public void detectsEmptyIndentForMultilineUnindentedJson() {
        JSONFormat format = new JSONReader("{\n\"b\":1,\n\"a\":2\n}").getFormat();
        assertEquals("", format.indent);
        assertEquals("\n", format.newLine);
        assertFalse(format.finalNewLine);
        assertTrue(format.multiline);
    }

    @Test
    public void singleLineJsonWithFinalNewLineIsNotMultiline() {
        JSONFormat format = new JSONReader("{\"b\":1,\"a\":2}\n").getFormat();
        assertFalse(format.multiline);
        assertTrue(format.finalNewLine);
    }

    @Test
    public void recordsNodeAndItemPositions() throws Exception {
        String json = " { \"a\" : [ 1 , { } ] , \"b\" : 2 } ";
        JSONObject root = (JSONObject) new JSONReader(json).read();

        assertEquals(json.indexOf('{'), root.start);
        assertEquals(json.lastIndexOf('}') + 1, root.end);
        assertEquals(json.indexOf("\"a\""), root.itemStart(0));
        assertEquals(json.indexOf("\"b\""), root.itemStart(1));

        JSONArray array = (JSONArray) root.get(0).value();
        assertEquals(json.indexOf('['), array.start);
        assertEquals(json.indexOf(']') + 1, array.end);
        assertEquals(json.indexOf('1'), array.itemStart(0));
        assertEquals(json.indexOf("{ }"), array.itemStart(1));

        JSONObject empty = (JSONObject) array.get(1);
        assertEquals(json.indexOf("{ }"), empty.start);
        assertEquals(json.indexOf("{ }") + 3, empty.end);
        assertTrue(empty.isEmpty());
    }

    @Test
    public void recordsPositionsCountingLeadingBom() throws Exception {
        JSONArray root = (JSONArray) new JSONReader("\uFEFF[1]").read();

        assertEquals(1, root.start);
        assertEquals(4, root.end);
        assertEquals(2, root.itemStart(0));
    }
}
