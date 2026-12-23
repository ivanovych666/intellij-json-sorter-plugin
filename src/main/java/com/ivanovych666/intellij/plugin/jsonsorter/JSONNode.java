package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * An object or an array together with its place in the source text. Items are kept in source order and can only be
 * added with their offsets, so both always match.
 */
abstract class JSONNode<T> {
    /** Offset of the opening bracket. */
    final int start;
    /** Offset right after the closing bracket. */
    int end;
    private final List<T> items = new ArrayList<>();
    private final List<Integer> itemStarts = new ArrayList<>();

    JSONNode(int start) {
        this.start = start;
    }

    /** Adds an item read from the source at {@code itemStart}. */
    void addItem(int itemStart, T item) {
        itemStarts.add(itemStart);
        items.add(item);
    }

    int size() {
        return items.size();
    }

    boolean isEmpty() {
        return items.isEmpty();
    }

    T get(int index) {
        return items.get(index);
    }

    /** Read-only view of the items. */
    List<T> items() {
        return Collections.unmodifiableList(items);
    }

    /** Offset of the key (object) or the item (array) at {@code index}. */
    int itemStart(int index) {
        return itemStarts.get(index);
    }

    /** The value of the item at {@code index}: a scalar as text, or a nested node. */
    abstract Object value(int index);
}
