package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class JSONWriter {

    private final Comparator<JSONTuple> comparator;
    private final String indent;
    private final String newLine;
    private final String prefix;
    private final String finalNewLine;
    private final String space;

    JSONWriter(Comparator<String> comparator, JSONFormat format) {
        this.comparator = (JSONTuple a, JSONTuple b) -> {
            String as = a.key();
            String bs = b.key();
            return comparator.compare(
                    as.substring(1, as.length() - 1),
                    bs.substring(1, bs.length() - 1)
            );
        };

        this.indent = format.indent;

        this.newLine = format.multiline ? format.newLine : "";
        this.space = format.indent.isEmpty() ? "" : " ";

        this.prefix = format.bom ? "\uFEFF" : "";
        this.finalNewLine = format.finalNewLine ? format.newLine : "";
    }

    /**
     * Writes a whole file: with its BOM and final line break.
     */
    String writeDocument(Object value) {
        return prefix + writeFragment(value, "") + finalNewLine;
    }

    /**
     * Writes a node that replaces its source text inside a file: {@code parentPad} is the indentation of the line it
     * starts on.
     */
    String writeFragment(Object value, String parentPad) {
        StringBuilder stringBuilder = new StringBuilder();
        write(stringBuilder, value, parentPad);
        return stringBuilder.toString();
    }

    private void write(StringBuilder stringBuilder, Object value, String parentPad) {
        String pad = parentPad + indent;

        if (value instanceof String) {
            stringBuilder.append((String) value);
        } else if (value instanceof JSONObject list) {
            if (list.isEmpty()) {
                stringBuilder.append("{}");
                return;
            }
            stringBuilder.append('{').append(newLine);

            List<JSONTuple> sorted = new ArrayList<>(list.items());
            sorted.sort(comparator);

            for (int i = 0, size = sorted.size(); i < size; i++) {
                if (i > 0) {
                    stringBuilder.append(',').append(newLine);
                }
                JSONTuple keyValue = sorted.get(i);

                String key = keyValue.key();
                Object val = keyValue.value();

                stringBuilder.append(pad).append(key).append(':').append(space);

                write(stringBuilder, val, pad);
            }

            stringBuilder.append(newLine).append(parentPad).append('}');
        } else if (value instanceof JSONArray list) {
            if (list.isEmpty()) {
                stringBuilder.append("[]");
                return;
            }
            stringBuilder.append('[').append(newLine);

            for (int i = 0, size = list.size(); i < size; i++) {
                if (i > 0) {
                    stringBuilder.append(',').append(newLine);
                }
                Object item = list.get(i);
                stringBuilder.append(pad);
                write(stringBuilder, item, pad);
            }

            stringBuilder.append(newLine).append(parentPad).append(']');
        }

    }

}
