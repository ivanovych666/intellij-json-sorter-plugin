package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SortComparatorsTest {

    private List<String> sortKeys(AbstractSort action, List<String> keys) {
        List<String> copy = new ArrayList<>(keys);
        copy.sort(action.comparator());
        return copy;
    }

    private String sortJson(AbstractSort action, String json) throws Exception {
        JSONReader reader = new JSONReader(json);
        return new JSONWriter(action.comparator(), reader.getFormat()).writeDocument(reader.read());
    }

    @Test
    public void alphabeticalSort() throws Exception {
        AbstractSort action = new AlphabeticalSort();
        assertEquals(
                List.of("B", "a", "a", "a!", "a-b", "b", "c"),
                sortKeys(action, List.of("c", "a-b", "B", "a", "b", "a!", "a"))
        );
        assertEquals("{\"B\":1,\"a\":2,\"b\":3}", sortJson(action, "{\"b\":3,\"a\":2,\"B\":1}"));
    }

    @Test
    public void alphabeticalReverseSort() throws Exception {
        AbstractSort action = new AlphabeticalReverseSort();
        assertEquals(
                List.of("c", "b", "a-b", "a!", "a", "B"),
                sortKeys(action, List.of("c", "a-b", "B", "a", "b", "a!"))
        );
        assertEquals("{\"b\":3,\"a\":2,\"B\":1}", sortJson(action, "{\"B\":1,\"a\":2,\"b\":3}"));
    }

    @Test
    public void alphabeticalCiSort() throws Exception {
        AbstractSort action = new AlphabeticalCiSort();
        // TimSort is stable, so "a" and "A" preserve their relative order
        assertEquals(
                List.of("a", "A", "B", "b", "c"),
                sortKeys(action, List.of("c", "B", "a", "b", "A"))
        );
        assertEquals("{\"a\":1,\"B\":2,\"c\":3}", sortJson(action, "{\"c\":3,\"B\":2,\"a\":1}"));
    }

    @Test
    public void alphabeticalReverseCiSort() throws Exception {
        AbstractSort action = new AlphabeticalReverseCiSort();
        assertEquals(
                List.of("c", "B", "b", "a", "A"),
                sortKeys(action, List.of("c", "B", "a", "b", "A"))
        );
        assertEquals("{\"c\":3,\"B\":2,\"a\":1}", sortJson(action, "{\"a\":1,\"B\":2,\"c\":3}"));
    }

    @Test
    public void naturalSort() throws Exception {
        AbstractSort action = new NaturalSort();
        assertEquals(
                List.of("B2", "item1", "item2", "item10", "item20", "v1.2.2", "v1.2.10"),
                sortKeys(action, List.of("item20", "v1.2.10", "item2", "B2", "item10", "item1", "v1.2.2"))
        );
        assertEquals(
                "{\"item1\":1,\"item2\":2,\"item10\":3}",
                sortJson(action, "{\"item10\":3,\"item2\":2,\"item1\":1}")
        );
    }

    @Test
    public void naturalReverseSort() throws Exception {
        AbstractSort action = new NaturalReverseSort();
        assertEquals(
                List.of("item20", "item10", "item2", "item1", "B2"),
                sortKeys(action, List.of("item2", "B2", "item20", "item1", "item10"))
        );
        assertEquals(
                "{\"item10\":3,\"item2\":2,\"item1\":1}",
                sortJson(action, "{\"item1\":1,\"item2\":2,\"item10\":3}")
        );
    }

    @Test
    public void naturalCiSort() throws Exception {
        AbstractSort action = new NaturalCiSort();
        assertEquals(
                List.of("a1", "A2", "a10", "b2", "B10"),
                sortKeys(action, List.of("B10", "a10", "b2", "A2", "a1"))
        );
        assertEquals(
                "{\"a1\":1,\"A2\":2,\"a10\":3}",
                sortJson(action, "{\"a10\":3,\"A2\":2,\"a1\":1}")
        );
    }

    @Test
    public void naturalReverseCiSort() throws Exception {
        AbstractSort action = new NaturalReverseCiSort();
        assertEquals(
                List.of("B10", "b2", "a10", "A2", "a1"),
                sortKeys(action, List.of("a1", "A2", "b2", "a10", "B10"))
        );
        assertEquals(
                "{\"a10\":3,\"A2\":2,\"a1\":1}",
                sortJson(action, "{\"a1\":1,\"A2\":2,\"a10\":3}")
        );
    }

    @Test
    public void naturalSortComparesNumbersLongerThanTwentyDigits() {
        AbstractSort action = new NaturalSort();
        assertEquals(
                List.of("id2", "id999999999999999999999", "id1234567890123456789012"),
                sortKeys(action, List.of("id1234567890123456789012", "id2", "id999999999999999999999"))
        );
    }

    @Test
    public void naturalSortIgnoresLeadingZerosAndKeepsInputOrderForEqualNumbers() {
        AbstractSort action = new NaturalSort();
        assertEquals(0, action.comparator().compare("a007", "a7"));
        assertEquals(
                List.of("a007", "a7", "a10"),
                sortKeys(action, List.of("a10", "a007", "a7"))
        );
        assertEquals(
                List.of("a7", "a007", "a10"),
                sortKeys(action, List.of("a10", "a7", "a007"))
        );
    }

    @Test
    public void naturalSortComparesDigitsWithNonDigitsByCharacter() {
        AbstractSort action = new NaturalSort();
        assertEquals(List.of("a-", "a2", "ab"), sortKeys(action, List.of("ab", "a2", "a-")));
    }

    @Test
    public void naturalSortHandlesEmptyStringsAndPrefixes() {
        AbstractSort action = new NaturalSort();
        assertEquals(0, action.comparator().compare("", ""));
        assertEquals(
                List.of("", "a", "a1", "a2", "a10"),
                sortKeys(action, List.of("a10", "a1", "", "a2", "a"))
        );
    }

    @Test
    public void caseInsensitiveSortsTreatCaseVariantsAsEqualWithoutExpandingSpecialCharacters() {
        for (AbstractSort action : List.of(new AlphabeticalCiSort(), new NaturalCiSort())) {
            String name = action.getClass().getSimpleName();
            // Greek sigma: small, final and capital forms are the same letter
            assertEquals(name, 0, action.comparator().compare("\u03C3", "\u03C2"));
            assertEquals(name, 0, action.comparator().compare("\u03A3", "\u03C2"));
            // German sharp s: small and capital forms are equal, but it is a single character, not "ss"
            assertEquals(name, 0, action.comparator().compare("\u00DF", "\u1E9E"));
            assertTrue(name, action.comparator().compare("\u00DF", "ss") > 0);
            assertTrue(name, action.comparator().compare("\u00DF", "z") > 0);
        }
    }

    @Test
    public void shorterPrefixKeysSortedProperlyAcrossAllModes() throws Exception {
        // Regression test for GitHub issue #4 across all forward and reverse sort actions
        String input = "{\"Add aaaa\":\"1\",\"Add bbbb\":\"2\",\"Add zzzz\":\"3\",\"Add\":\"4\"}";
        String expectedAsc = "{\"Add\":\"4\",\"Add aaaa\":\"1\",\"Add bbbb\":\"2\",\"Add zzzz\":\"3\"}";
        String expectedDesc = "{\"Add zzzz\":\"3\",\"Add bbbb\":\"2\",\"Add aaaa\":\"1\",\"Add\":\"4\"}";

        for (AbstractSort action : List.of(
                new AlphabeticalSort(),
                new AlphabeticalCiSort(),
                new NaturalSort(),
                new NaturalCiSort()
        )) {
            assertEquals(action.getClass().getSimpleName(), expectedAsc, sortJson(action, input));
        }

        for (AbstractSort action : List.of(
                new AlphabeticalReverseSort(),
                new AlphabeticalReverseCiSort(),
                new NaturalReverseSort(),
                new NaturalReverseCiSort()
        )) {
            assertEquals(action.getClass().getSimpleName(), expectedDesc, sortJson(action, input));
        }
    }

    @Test
    public void allSortActionsUseBackgroundUpdateThread() {
        List<AbstractSort> actions = List.of(
                new AlphabeticalSort(),
                new AlphabeticalReverseSort(),
                new AlphabeticalCiSort(),
                new AlphabeticalReverseCiSort(),
                new NaturalSort(),
                new NaturalReverseSort(),
                new NaturalCiSort(),
                new NaturalReverseCiSort()
        );
        for (AbstractSort action : actions) {
            assertEquals(ActionUpdateThread.BGT, action.getActionUpdateThread());
        }
    }
}
