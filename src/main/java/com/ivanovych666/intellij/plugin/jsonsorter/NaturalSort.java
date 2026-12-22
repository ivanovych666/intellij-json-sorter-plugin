package com.ivanovych666.intellij.plugin.jsonsorter;

import java.util.Comparator;

/**
 * Compares keys character by character, but compares runs of digits as numbers of any length:
 * leading zeros are ignored, then a longer run is greater, then the runs are compared digit by digit.
 */
public class NaturalSort extends AbstractSort {

    public Comparator<String> comparator() {
        return this::compareNatural;
    }

    int compareChars(char a, char b) {
        return Character.compare(a, b);
    }

    private int compareNatural(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i);
            char cb = b.charAt(j);
            int result;
            if (isDigit(ca) && isDigit(cb)) {
                int endA = digitRunEnd(a, i);
                int endB = digitRunEnd(b, j);
                result = compareDigitRuns(a, i, endA, b, j, endB);
                i = endA;
                j = endB;
            } else {
                result = compareChars(ca, cb);
                i++;
                j++;
            }
            if (result != 0) {
                return result;
            }
        }
        return Boolean.compare(i < a.length(), j < b.length());
    }

    private static int compareDigitRuns(String a, int startA, int endA, String b, int startB, int endB) {
        int significantA = skipZeros(a, startA, endA);
        int significantB = skipZeros(b, startB, endB);
        int lengthA = endA - significantA;
        int lengthB = endB - significantB;
        if (lengthA != lengthB) {
            return Integer.compare(lengthA, lengthB);
        }
        return a.substring(significantA, endA).compareTo(b.substring(significantB, endB));
    }

    private static int skipZeros(String s, int start, int end) {
        while (start < end && s.charAt(start) == '0') {
            start++;
        }
        return start;
    }

    private static int digitRunEnd(String s, int start) {
        int end = start;
        while (end < s.length() && isDigit(s.charAt(end))) {
            end++;
        }
        return end;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
