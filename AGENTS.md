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
  - With an active `Editor`, sorts its `Document`; otherwise (Project View), sorts all JSON files under the selected files/directories via `DataContextUtils.getSelectedJsonFiles(false)` (skips excluded directories unless the selected root directory itself is excluded).
  - Rewrites run inside `WriteCommandAction.runWriteCommandAction` (undoable) only when output differs from input.
  - Parse errors are silently ignored (no change).
  - Adding a sort mode requires a subclass of `AbstractSort` supplying `Comparator<String>` plus an `<action>` entry in `src/main/resources/META-INF/plugin.xml`.
- **Custom JSON parser/writer (not IntelliJ PSI):**
  - `JSONReader` parses raw text into `JSONObject` (list of `JSONTuple(key, value)`), `JSONArray`, and raw `String` tokens. Keys keep surrounding quotes; keys and scalar values (and duplicate keys) are preserved as original source text, so number/string formatting stays verbatim.
  - `JSONReader.getFormat()` detects `indent`, `newLine`, and `finalNewLine` into `JSONFormat`.
  - `JSONWriter` recursively sorts `JSONObject` entries (stripping surrounding quotes before comparing; array element order is preserved, only object keys are sorted) and serializes using `JSONFormat` (empty `indent` produces compact output).

## Known Issues & Caveats

Keep these in mind when modifying existing code or writing tests:

- **Formatting bugs:**
  - `JSONWriter.write()` formats empty `{}` and `[]` across three lines with a blank line inside (`{\n\n  }`, `[\n\n  ]`) when `indent` is non-empty.
  - Multi-line JSON without indentation (e.g., `{\n"b":1,\n"a":2\n}`) has an empty `indent` and gets collapsed to a single line.
  - `JSONReader.getFormat()` uses `[\n\r]+([\t ]+)`, which can pick up whitespace from a blank line instead of the real indent.
- **Null-safety & undo:**
  - `AbstractSort.projectAction()` does not check `fileDocumentManager.getDocument(file)` for `null` (binary/oversized files can cause NPE).
  - `DataContextUtils.getSelectedJsonFiles()` and `AbstractSort.documentAction()` assume `project != null` (can fail in LightEdit/no-project contexts).
  - Bulk Project View sorting calls `WriteCommandAction.runWriteCommandAction` per file instead of wrapping all updates into a single undoable command.
  - `projectAction()` iterates directories synchronously on the EDT; `documentAction()` commits PSI even though parsing operates solely on `Document` text.
- **Parser & comparator edge cases:**
  - `JSONReader.readValueAny()` accepts arbitrary non-delimiter tokens without validating JSON scalars; trailing commas are rejected (since `type` is not refreshed after `readChar(',')`).
  - Parse failures are silently swallowed in `AbstractSort.updateContent()` (`catch (Exception ignore)`).
  - UTF-8 BOM (`\uFEFF`) and comments (JSONC/JSON5) are not supported; deeply nested JSON can trigger `StackOverflowError` due to recursion.
  - `JSONWriter`'s comparator strips quotes but does not unescape JSON string escapes (e.g., `\u0061`).
  - `NaturalSort` / `NaturalCiSort` pad digits to 20 characters (`String.format("%20s", ...)`, breaking for 21+-digit numbers) and recompile `Pattern.compile("\\d+")` on every comparison.
  - Reverse sorters use `-a.compareTo(b)` instead of `Comparator.reverseOrder()` / `b.compareTo(a)`.
- **Code cleanup opportunities:**
  - `NaturalCiSort` duplicates `normalize()` from `NaturalSort` instead of extending it.
  - `JSONWriter` unnecessarily extends `JSONFormat` while copying its fields into `private final` fields.
  - `DataContextUtils.isJson()` uses `toLowerCase()` without `Locale.ROOT`.
  - `AbstractSort` has unused wildcard imports and calls `getEditor()` twice in the editor path.
- **Known missing feature (open issue):**
  - Sorting only a selected JSON node / selection is not supported — sorting always rewrites the entire file (GitHub issue #9: "Execute on selected node only.").

## Testing

JUnit 4 and `BasePlatformTestCase` tests live under `src/test/java/com/ivanovych666/intellij/plugin/jsonsorter/`:

- `JSONReaderTest` — parser, format detection, error cases, and GitHub issue #1 regression test.
- `JSONWriterTest` — formatting, recursive sorting, scalar/duplicate preservation, and GitHub issues #4 and #8 regression tests.
- `SortComparatorsTest` — all 8 sort comparators, `NaturalSort.normalize()`, `ActionUpdateThread.BGT`, and issue #4 across all modes.
- `PluginActionsTest` — `JSONSorterGroup` visibility, editor sort + undo, invalid JSON handling, Project View recursion/excluded dirs, and `DataContextUtils`.

## Releases & Compatibility

Most releases are IntelliJ Platform compatibility updates. Typical files updated:

- `gradle.properties` — `pluginVersion`, `platformVersion`, `pluginSinceBuild` (and `pluginUntilBuild` if pinned)
- `CHANGELOG.md` — Keep a Changelog format; manifest `changeNotes` are generated from the section matching `pluginVersion` (or `[Unreleased]`)
- `gradle/libs.versions.toml` — Gradle plugin and library versions

The Marketplace plugin description is extracted from the `<!-- Plugin description -->` … `<!-- Plugin description end -->` block in `README.md`; the build fails if those markers are removed or renamed.
