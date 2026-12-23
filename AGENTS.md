# AGENTS.md

Guidance for AI coding agents (Claude Code, Gemini, etc.) working in `intellij-json-sorter-plugin`.

## Project Overview

- **Plugin:** JSON Sorter (`com.ivanovych666.intellij.plugin.jsonsorter`), (current version: `pluginVersion` in `gradle.properties`). Based on the JetBrains IntelliJ Platform plugin template.
- **Purpose:** IntelliJ Platform plugin that recursively reorders JSON object keys (alphabetical/natural, case-sensitive/insensitive, ascending/descending) from the editor or Project View context menu.
- **Tech stack:** Pure **Java 21** (JVM toolchain 21; Kotlin Gradle plugin is applied only for the Gradle build, there are no `.kt` files), Gradle and IntelliJ Platform Gradle Plugin 2.x (versions in `gradle.properties` / `gradle/libs.versions.toml`), `configuration-cache` and `build cache` enabled.
- **Compatibility:** `pluginSinceBuild`, `platformVersion` and the (currently commented out, i.e. open-ended) `pluginUntilBuild` are set in `gradle.properties`. Depends on `com.intellij.modules.platform` and `com.intellij.modules.json`.

## Commands

Use the Gradle wrapper (`./gradlew` or `gradlew.bat` on Windows):

- `./gradlew buildPlugin` — build the plugin ZIP into `build/distributions/`
- `./gradlew test --tests "*JSONReaderTest"` — run a single test class
- `./gradlew verifyPlugin` — run JetBrains Plugin Verifier against recommended IDEs (`TemplateWordInPluginId` is muted in `build.gradle.kts` because the published ID cannot be changed)
- `./gradlew check` — run tests (JUnit 4 + `BasePlatformTestCase` under `src/test/`) + Kover XML coverage report
- `./gradlew runIcCurrent` — launch the latest IntelliJ IDEA EAP snapshot with the plugin installed
- `./gradlew runIcOld` — launch the oldest supported IDE (`pluginSinceBuild`) with the plugin

The same tasks exist as IDE run configurations in `.idea/runConfigurations/` and `.run/`.

CI: GitHub Actions workflow `.github/workflows/ci.yml` runs `check` and `verifyPlugin` (separate jobs, `ubuntu-latest`, JDK 21) on pushes to `master`/`dev`, pull requests and manual dispatch.

Note: Local signing artifacts live in `signer/` (ignored via `signer/.gitignore`; `signer/sign.sh` hardcodes the plugin version). Never commit keys or certificates.

## Architecture

All Java sources live in `src/main/java/com/ivanovych666/intellij/plugin/jsonsorter/`; actions are registered in `src/main/resources/META-INF/plugin.xml`.

- **Menu & visibility:**
  - `JSONSorterGroup` is a popup `DefaultActionGroup` added to `EditorPopupMenu` and `ProjectViewPopupMenu`.
  - Runs `update()` on `ActionUpdateThread.BGT` and is visible only when `DataContextUtils.getSelectedJsonFiles(true)` finds at least one JSON file.
- **Actions:**
  - `AbstractSort` is the base class for all 8 sort actions (`Alphabetical*`, `Natural*`, `*Ci*`, `*Reverse*`). Each sort mode is a tiny subclass that only supplies a `Comparator<String>`.
  - With an active `Editor`, sorts its `Document`: only the node picked by the primary caret's selection (see `JSONSelection`), or the whole file without a selection; otherwise (Project View), sorts all JSON files under the selected files/directories via `DataContextUtils.getSelectedJsonFiles(false)` (skips excluded directories unless the selected root directory itself is excluded).
  - Rewrites run inside `WriteCommandAction.runWriteCommandAction` (undoable) only when output differs from input.
  - A file that cannot be parsed is left unchanged and reported as `path (line:column): message`; the location is a link that opens the file at that position (`Notification.setListener`, deprecated but the only way to put links into the text); all failures of one action go into a single balloon listing every failed file (group `JSON Sorter` in `plugin.xml`). Blank files are skipped silently. `AbstractSort.updateContent()` also catches `StackOverflowError` per file, so one too deeply nested file does not abort the whole action.
  - `NaturalSort` / `NaturalCiSort` compare keys character by character, but runs of digits are compared as numbers of any length: leading zeros are ignored, then the longer run is greater, then digits are compared one by one. Keys that are equal this way (e.g. `a07` and `a7`) keep their input order (stable sort). `NaturalCiSort` only overrides `compareChars` (`toLowerCase(toUpperCase(c))`, like `String.compareToIgnoreCase`), so special characters such as `ß` are not expanded to `ss`.
  - Adding a sort mode requires a subclass of `AbstractSort` supplying `Comparator<String>` plus an `<action>` entry in `src/main/resources/META-INF/plugin.xml`.
- **Custom JSON parser/writer (not IntelliJ PSI):**
  - `JSONReader` parses raw text into `JSONObject` (list of `JSONTuple(key, value)`), `JSONArray`, and raw `String` tokens. Keys keep surrounding quotes; keys and scalar values (and duplicate keys) are preserved as original source text, so number/string formatting stays verbatim.
  - `JSONReader.getFormat()` detects `indent`, `newLine`, `finalNewLine`, `multiline` and a leading UTF-8 BOM (`bom`) into `JSONFormat`; the reader skips a leading BOM and the writer restores it.
  - By design the plugin sorts, it does not validate: `JSONReader.readValueAny()` accepts any non-delimiter token as a scalar value (e.g. `tru`, `NaN`, `1.2.3`) and keeps it verbatim.
  - By design the plugin never decodes or changes keys and values: keys are compared exactly as written in the source (only the surrounding quotes are stripped), so escape sequences such as `\u0061` or `\"` are compared as plain text, not as the characters they denote.
  - `JSONObject` / `JSONArray` extend `JSONNode`, which records the node's offsets and its items' offsets.
  - `JSONSelection` picks the node to sort: the deepest one whose brackets enclose the selection (trimmed of whitespace and commas); if the selection touches exactly one of its items and that item's value is an object or array, the value. Otherwise, or when nothing encloses the selection, the whole file is sorted. A node is written with the whole document's format and the indentation of the line it starts on; the text around it is not reformatted, so in an inconsistently formatted file the result can differ from sorting the whole file. After a sort with a selection that changed the text, the sorted node is selected, so that the next sort stays within it.
  - `JSONWriter` recursively sorts `JSONObject` entries (stripping surrounding quotes before comparing; array element order is preserved, only object keys are sorted) and serializes using `JSONFormat` (`multiline` decides whether line breaks are written; empty `indent` means no indentation and no space after `:`).

## Known Issues & Caveats

Keep these in mind when modifying existing code or writing tests:

- **Parser & comparator edge cases:**
  - Trailing commas are rejected, but only as a side effect: `type` is not refreshed after `readChar(',')` in `readValueObject()` / `readValueArray()`, so the loop expects another key/value and fails. Keep this in mind if you touch that loop.
  - Comments (JSONC/JSON5) are not supported.
  - Very deeply nested JSON cannot be sorted, because the reader and writer are recursive; such a file is reported as `Nesting is too deep.`.

## Testing

JUnit 4 and `BasePlatformTestCase` tests live under `src/test/java/com/ivanovych666/intellij/plugin/jsonsorter/`:

- `JSONReaderTest` — parser, format detection, error cases, and GitHub issue #1 regression test.
- `JSONWriterTest` — formatting, recursive sorting, scalar/duplicate preservation, and GitHub issues #4 and #8 regression tests.
- `JSONSelectionTest` — which node a selection picks.
- `SortComparatorsTest` — all 8 sort comparators, `ActionUpdateThread.BGT`, and issue #4 across all modes.
- `PluginActionsTest` — `JSONSorterGroup` visibility, editor sort + undo, invalid JSON handling, selected node sort, Project View recursion/excluded dirs, and `DataContextUtils`.

## Releases & Compatibility

Most releases are IntelliJ Platform compatibility updates. Typical files updated:

- `gradle.properties` — `pluginVersion`, `platformVersion`, `pluginSinceBuild` (and `pluginUntilBuild` if pinned)
- `CHANGELOG.md` — Keep a Changelog format; manifest `changeNotes` are generated from the section matching `pluginVersion` (or `[Unreleased]`)
- `gradle/libs.versions.toml` — Gradle plugin and library versions

The Marketplace plugin description is extracted from the `<!-- Plugin description -->` … `<!-- Plugin description end -->` block in `README.md`; the build fails if those markers are removed or renamed.
