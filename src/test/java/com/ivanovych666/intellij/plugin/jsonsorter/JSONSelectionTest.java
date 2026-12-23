package com.ivanovych666.intellij.plugin.jsonsorter;

import org.junit.Test;

import static org.junit.Assert.assertSame;

public class JSONSelectionTest {

    private static final String RULES = """
            {
                  "semi": "error",
                  "eqeqeq": "warn",
                  "options": ["a", {"d": 1, "c": 2}]
                }""";

    private static final String ENV = """
            {
                  "node": true,
                  "browser": true
                }""";

    private static final String TEXT = "{\n  \"extends\": \"airbnb\",\n  \"rules\": " + RULES
            + ",\n  \"env\": " + ENV + "\n}\n";

    private final JSONObject root;
    private final JSONObject rules;
    private final JSONObject env;

    public JSONSelectionTest() throws Exception {
        root = (JSONObject) new JSONReader(TEXT).read();
        rules = (JSONObject) root.get(1).value();
        env = (JSONObject) root.get(2).value();
    }

    @Test
    public void selectedKeyTargetsItsValue() {
        assertTarget(rules, "rules");
    }

    @Test
    public void selectedPropertyTargetsItsValue() {
        assertTarget(rules, "\"rules\": " + RULES);
        assertTarget(rules, "  \"rules\": " + RULES + ",\n  ");
    }

    @Test
    public void selectedBracesTargetThatNode() {
        assertTarget(rules, RULES);
        assertTarget(env, ENV);
    }

    @Test
    public void severalItemsTargetTheirParent() {
        assertTarget(rules, "\"semi\": \"error\",\n      \"eqeqeq\": \"warn\",");
    }

    @Test
    public void singleScalarItemTargetsItsParent() {
        assertTarget(rules, "warn");
        assertTarget(env, "\"node\": true");
    }

    @Test
    public void objectInsideArrayIsTargeted() {
        JSONArray options = (JSONArray) rules.get(2).value();
        assertTarget(options.get(1), "{\"d\": 1, \"c\": 2}");
        assertTarget(options.get(1), "\"d\": 1, \"c\"");
    }

    @Test
    public void selectionJustInsideBracesTargetsThatNode() {
        assertTarget(rules, RULES.substring(1, RULES.length() - 1));
    }

    @Test
    public void severalTopLevelPropertiesTargetRoot() {
        assertTarget(root, TEXT.substring(TEXT.indexOf("\"rules\""), TEXT.lastIndexOf('}')));
    }

    @Test
    public void selectionWithOuterBraceTargetsRoot() {
        assertTarget(root, TEXT);
        assertTarget(root, TEXT.substring(0, TEXT.indexOf("airbnb")));
    }

    @Test
    public void rootScalarStaysRoot() throws Exception {
        Object scalar = new JSONReader("42").read();
        assertSame(scalar, JSONSelection.find("42", scalar, 0, 1));
    }

    private void assertTarget(Object expected, String selected) {
        int start = TEXT.indexOf(selected);
        assertSame(selected, expected, JSONSelection.find(TEXT, root, start, start + selected.length()));
    }
}
