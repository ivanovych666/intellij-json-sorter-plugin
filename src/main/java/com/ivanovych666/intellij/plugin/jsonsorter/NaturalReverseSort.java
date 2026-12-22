package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.Comparator;

public class NaturalReverseSort extends NaturalSort {

    public Comparator<String> comparator() {
        return super.comparator().reversed();
    }

}