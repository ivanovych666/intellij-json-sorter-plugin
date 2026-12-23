package com.ivanovych666.intellij.plugin.jsonsorter;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class JSONReader {

    private static final String BOM = "\uFEFF";

    private final String input;
    private int index;
    private final int length;

    JSONReader(@NotNull String input) {
        this.input = input;
        index = 0;
        length = input.length();
    }

    Object read() throws Exception {
        if (input.startsWith(BOM)) {
            index = BOM.length();
        }
        skipWhitespaces();
        Object value = readValue();

        if (index < length) {
            throw new Exception("Unexpected content.");
        }

        return value;
    }

    /**
     * Offset the reader has reached; after a failed {@link #read()}, the offset of the error.
     */
    int getPosition() {
        return index;
    }

    JSONFormat getFormat() {
        JSONFormat format = new JSONFormat();
        format.bom = input.startsWith(BOM);

        Pattern indentPattern = Pattern.compile("[\n\r]+([\t ]+)(?=\\S)");
        Matcher indentMatcher = indentPattern.matcher(input);
        boolean indentFound = indentMatcher.find();
        if (indentFound) {
            format.indent = indentMatcher.group(1);
        }

        Pattern newLinePattern = Pattern.compile("\n\r|\r\n|\n|\r");
        Matcher newLineMatcher = newLinePattern.matcher(input);
        boolean newLineFound = newLineMatcher.find();
        if (newLineFound) {
            format.newLine = newLineMatcher.group();
        }
        format.multiline = newLinePattern.matcher(input.strip()).find();

        Pattern finalNewLinePattern = Pattern.compile("[\n\r][\t ]*$");
        Matcher finalNewLineMatcher = finalNewLinePattern.matcher(input);
        format.finalNewLine = finalNewLineMatcher.find();

        return format;
    }

    private Object readValue() throws Exception {
        String type = getType();
        return switch (type) {
            case "object" -> readValueObject();
            case "array" -> readValueArray();
            case "string" -> readValueString();
            case "any" -> readValueAny();
            default -> throw new Exception("Expected value.");
        };
    }

    private JSONArray readValueArray() throws Exception {
        JSONArray list = new JSONArray(index);

        readChar('[');

        String type = getType();
        while (!type.equals("arrayEnd")) {
            list.addItem(index, readValue());
            type = getType();
            if (!type.equals("comma")) {
                break;
            }
            readChar(',');
        }

        readCharExact(']');
        list.end = index;
        skipWhitespaces();

        return list;
    }

    private JSONObject readValueObject() throws Exception {
        JSONObject list = new JSONObject(index);

        readChar('{');

        String type = getType();
        while (!type.equals("objectEnd")) {
            int itemStart = index;
            String key = readValueString();
            readChar(':');
            Object val = readValue();
            JSONTuple item = new JSONTuple(key, val);
            list.addItem(itemStart, item);
            type = getType();
            if (!type.equals("comma")) {
                break;
            }
            readChar(',');
        }

        readCharExact('}');
        list.end = index;
        skipWhitespaces();

        return list;
    }

    @NotNull
    private String readValueAny() {
        StringBuilder string = new StringBuilder();
        char c;

        while (index < length) {
            c = input.charAt(index);

            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == ',' || c == '}' || c == ']') {
                break;
            }

            index++;
            string.append(c);
        }

        skipWhitespaces();
        return string.toString();
    }

    @NotNull
    @Contract(pure = true)
    private String getType() {
        char c;
        try {
            c = input.charAt(index);
        } catch (Exception e) {
            return "error";
        }
        if (c == '"') {
            return "string";
        }
        if (c == '{') {
            return "object";
        }
        if (c == '}') {
            return "objectEnd";
        }
        if (c == '[') {
            return "array";
        }
        if (c == ']') {
            return "arrayEnd";
        }
        if (c == ',') {
            return "comma";
        }
        return "any";
    }

    private void readChar(char expected) throws Exception {
        readCharExact(expected);
        skipWhitespaces();
    }

    private void readCharExact(char expected) throws Exception {
        if (index >= length || input.charAt(index) != expected) {
            throw new Exception("Expected `" + expected + "`.");
        }
        index++;
    }

    @NotNull
    private String readValueString() throws Exception {
        StringBuilder string = new StringBuilder();

        readCharExact('"');
        string.append('"');

        boolean escaped = false;
        while (index < length) {
            char c = input.charAt(index);

            if (c == '\n') {
                throw new Exception("Unexpected `\\n`.");
            }

            if (c == '\r') {
                throw new Exception("Unexpected `\\r`.");
            }

            if (c == '"' && !escaped) {
                break;
            }

            index++;
            string.append(c);
            escaped = c == '\\' && !escaped;
        }

        readChar('"');
        string.append('"');
        return string.toString();
    }

    private void skipWhitespaces() {
        while (index < length) {
            char c = input.charAt(index);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                index++;
                continue;
            }
            break;

        }
    }

}
