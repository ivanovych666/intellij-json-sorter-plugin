package com.ivanovych666.intellij.plugin.jsonsorter;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class JSONWriterTest {

    private String sortAndWrite(String input, java.util.Comparator<String> comparator) throws Exception {
        JSONReader reader = new JSONReader(input);
        Object value = reader.read();
        return new JSONWriter(comparator, reader.getFormat()).writeDocument(value);
    }

    @Test
    public void writesCompactSortedObject() throws Exception {
        String input = "{\"c\":3,\"a\":1,\"b\":2}";
        assertEquals("{\"a\":1,\"b\":2,\"c\":3}", sortAndWrite(input, String::compareTo));
    }

    @Test
    public void writesPrettySortedObjectWithTwoSpacesAndFinalNewLine() throws Exception {
        String input = "{\n  \"c\": 3,\n  \"a\": 1,\n  \"b\": 2\n}\n";
        String expected = "{\n  \"a\": 1,\n  \"b\": 2,\n  \"c\": 3\n}\n";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void writesPrettySortedObjectWithTabsAndCrlf() throws Exception {
        String input = "{\r\n\t\"z\": 1,\r\n\t\"a\": 2\r\n}";
        String expected = "{\r\n\t\"a\": 2,\r\n\t\"z\": 1\r\n}";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void sortsNestedObjectsRecursivelyAndPreservesArrayOrder() throws Exception {
        String input = "{\n  \"z\": [\n    {\n      \"b\": 1,\n      \"a\": 2\n    },\n    3,\n    1\n  ],\n  \"a\": {\n    \"d\": 4,\n    \"c\": 3\n  }\n}";
        String expected = "{\n  \"a\": {\n    \"c\": 3,\n    \"d\": 4\n  },\n  \"z\": [\n    {\n      \"a\": 2,\n      \"b\": 1\n    },\n    3,\n    1\n  ]\n}";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void preservesScalarFormattingVerbatim() throws Exception {
        String input = "{\"num\":1.00,\"sci\":1e+05,\"negZero\":-0,\"str\":\"\\u0041\"}";
        String expected = "{\"negZero\":-0,\"num\":1.00,\"sci\":1e+05,\"str\":\"\\u0041\"}";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void preservesDuplicateKeysInStableOrder() throws Exception {
        String input = "{\"b\":1,\"a\":2,\"a\":3}";
        assertEquals("{\"a\":2,\"a\":3,\"b\":1}", sortAndWrite(input, String::compareTo));
    }

    @Test
    public void comparesShorterPrefixKeysWithoutQuotes() throws Exception {
        // Issue #4: with quotes included, '"' (34) > ' ' (32), so shorter prefix keys were sorted after longer ones
        String input = "{\"Add aaaa\":\"1\",\"Add bbbb\":\"2\",\"Add zzzz\":\"3\",\"Add\":\"4\"}";
        String expected = "{\"Add\":\"4\",\"Add aaaa\":\"1\",\"Add bbbb\":\"2\",\"Add zzzz\":\"3\"}";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void doesNotReorderArrayElementsForIssue8() throws Exception {
        // Regression test for GitHub issue #8: plugin sorts object keys only, never array element order
        String input = "[{\"_id\":\"AD\"},{\"_id\":\"AT\"},{\"_id\":\"IT\"},{\"_id\":\"BE\"}]";
        assertEquals(input, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void writesEmptyContainersInCompactMode() throws Exception {
        assertEquals("{}", sortAndWrite("{}", String::compareTo));
        assertEquals("[]", sortAndWrite("[]", String::compareTo));
        assertEquals("{\"a\":{},\"b\":[]}", sortAndWrite("{\"b\":[],\"a\":{}}", String::compareTo));
    }

    @Test
    public void writesEmptyContainersInPrettyMode() throws Exception {
        String input = "{\n  \"b\": [],\n  \"a\": {}\n}";
        String expected = "{\n  \"a\": {},\n  \"b\": []\n}";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void keepsMultilineLayoutWithoutIndentation() throws Exception {
        String input = "{\n\"b\":1,\n\"a\":[\n2,\n3\n]\n}\n";
        String expected = "{\n\"a\":[\n2,\n3\n],\n\"b\":1\n}\n";
        assertEquals(expected, sortAndWrite(input, String::compareTo));
    }

    @Test
    public void keepsSingleLineJsonWithFinalNewLineCompact() throws Exception {
        assertEquals("{\"a\":1,\"b\":2}\n", sortAndWrite("{\"b\":2,\"a\":1}\n", String::compareTo));
    }

    @Test
    public void preservesLeadingUtf8Bom() throws Exception {
        assertEquals("\uFEFF{\"a\":1,\"b\":2}", sortAndWrite("\uFEFF{\"b\":2,\"a\":1}", String::compareTo));
    }

    @Test
    public void writesRootScalar() throws Exception {
        assertEquals("42", sortAndWrite("42", String::compareTo));
        assertEquals("\"hello\"", sortAndWrite("\"hello\"", String::compareTo));
        assertEquals("true", sortAndWrite("true", String::compareTo));
    }

    @Test
    public void writesNestedNodeWithParentPadding() throws Exception {
        assertEquals("{\n    \"a\": 2,\n    \"b\": 1\n  }", writeNested("{\n  \"x\": {\n    \"b\": 1,\n    \"a\": 2\n  }\n}\n", "  "));
        assertEquals("{\r\n\t\t\"a\": 2,\r\n\t\t\"b\": 1\r\n\t}", writeNested("{\r\n\t\"x\": {\r\n\t\t\"b\": 1,\r\n\t\t\"a\": 2\r\n\t}\r\n}", "\t"));
    }

    @Test
    public void expandsSingleLineNestedNodeOfMultilineDocument() throws Exception {
        assertEquals("{\n    \"a\": 2,\n    \"b\": 1\n  }", writeNested("{\n  \"x\": {\"b\": 1, \"a\": 2}\n}", "  "));
    }

    @Test
    public void writingDoesNotReorderTheNode() throws Exception {
        JSONReader reader = new JSONReader("{\"b\":1,\"a\":2}");
        JSONObject root = (JSONObject) reader.read();

        new JSONWriter(String::compareTo, reader.getFormat()).writeDocument(root);

        assertEquals("\"b\"", root.get(0).key());
    }

    private String writeNested(String input, String parentPad) throws Exception {
        JSONReader reader = new JSONReader(input);
        JSONObject root = (JSONObject) reader.read();
        return new JSONWriter(String::compareTo, reader.getFormat()).writeFragment(root.get(0).value(), parentPad);
    }
}
