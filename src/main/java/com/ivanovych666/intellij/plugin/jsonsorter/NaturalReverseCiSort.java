package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.Comparator;

public class NaturalReverseCiSort extends NaturalCiSort {

    public Comparator<String> comparator() {
        return super.comparator().reversed();
    }

}