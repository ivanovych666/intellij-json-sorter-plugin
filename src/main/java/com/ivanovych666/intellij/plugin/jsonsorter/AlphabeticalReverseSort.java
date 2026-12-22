package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.Comparator;

public class AlphabeticalReverseSort extends AlphabeticalSort {

    public Comparator<String> comparator() {
        return super.comparator().reversed();
    }

}