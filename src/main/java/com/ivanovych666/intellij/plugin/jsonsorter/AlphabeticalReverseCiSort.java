package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.Comparator;

public class AlphabeticalReverseCiSort extends AlphabeticalCiSort {

    public Comparator<String> comparator() {
        return super.comparator().reversed();
    }

}