package com.ivanovych666.intellij.plugin.jsonsorter;

import org.jetbrains.annotations.NotNull;

/**
 * Finds the node to sort for a text selection.
 */
final class JSONSelection {

    private JSONSelection() {
    }

    /**
     * Takes the deepest node whose brackets enclose the selection. If the selection touches exactly one item of that
     * node and the item's value is a node itself, the value is the target. {@code root} is returned when no brackets
     * enclose the selection.
     */
    static @NotNull Object find(@NotNull String text, @NotNull Object root, int selectionStart, int selectionEnd) {
        int start = selectionStart;
        int end = selectionEnd;
        while (start < end && isSeparator(text.charAt(start))) {
            start++;
        }
        while (end > start && isSeparator(text.charAt(end - 1))) {
            end--;
        }

        if (!(root instanceof JSONNode<?> node) || !encloses(node, start, end)) {
            return root;
        }
        JSONNode<?> child = enclosingChild(node, start, end);
        while (child != null) {
            node = child;
            child = enclosingChild(node, start, end);
        }

        int touchedCount = 0;
        int touched = -1;
        for (int i = 0, size = node.size(); i < size; i++) {
            int itemStart = node.itemStart(i);
            int nextStart = i + 1 < size ? node.itemStart(i + 1) : node.end - 1;
            if (itemStart < end && nextStart > start) {
                touchedCount++;
                touched = i;
            }
        }
        return touchedCount == 1 && node.value(touched) instanceof JSONNode<?> value ? value : node;
    }

    private static JSONNode<?> enclosingChild(JSONNode<?> node, int start, int end) {
        for (int i = 0, size = node.size(); i < size; i++) {
            if (node.value(i) instanceof JSONNode<?> child && encloses(child, start, end)) {
                return child;
            }
        }
        return null;
    }

    private static boolean encloses(JSONNode<?> node, int start, int end) {
        return node.start < start && end < node.end;
    }

    private static boolean isSeparator(char c) {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == ',';
    }
}
