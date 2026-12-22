package com.ivanovych666.intellij.plugin.jsonsorter;

public class NaturalCiSort extends NaturalSort {

    @Override
    int compareChars(char a, char b) {
        return Character.compare(
                Character.toLowerCase(Character.toUpperCase(a)),
                Character.toLowerCase(Character.toUpperCase(b)));
    }
}
