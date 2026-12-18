# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

IntelliJ Platform plugin "JSON Sorter" that reorders JSON object keys (alphabetical/natural, case-sensitive/insensitive, ascending/descending). Written in Java (Kotlin plugin is applied only for the Gradle build), JVM toolchain 21, built with the IntelliJ Platform Gradle Plugin 2.x. Based on the JetBrains plugin template.

## Commands

Use the Gradle wrapper (`./gradlew` or `gradlew.bat` on Windows):

- `./gradlew buildPlugin` — build the plugin ZIP into `build/distributions/`
- `./gradlew runIcCurrent` — launch the latest IntelliJ IDEA EAP snapshot with the plugin installed
- `./gradlew runIcOld` — launch the oldest supported IDE (`pluginSinceBuild`) with the plugin
- `./gradlew verifyPlugin` — run JetBrains Plugin Verifier against recommended IDEs (compatibility check)
- `./gradlew check` — tests (JUnit 4 + `BasePlatformTestCase` under `src/test/`) + Kover coverage report.

The same tasks exist as IDE run configurations in `.idea/runConfigurations/` and `.run/`.

## Architecture

All code is in `src/main/java/com/ivanovych666/intellij/plugin/jsonsorter/`; actions are registered in `src/main/resources/META-INF/plugin.xml`.

- **Actions:** `JSONSorterGroup` is a popup group added to the editor and project-view context menus; it is visible only when the selection contains at least one JSON file. Each sort mode is a tiny subclass of `AbstractSort` that only supplies a `Comparator<String>`. Adding a sort mode = new subclass + `<action>` entry in `plugin.xml`.
- **Flow (`AbstractSort`):** with an editor, sorts the current document; without one (project view), sorts every JSON file found under the selected files/directories (`DataContextUtils.getSelectedJsonFiles`, which skips excluded dirs unless the selection itself is excluded). Rewrites run in a `WriteCommandAction` (undoable), and only when the text actually changes. Parse errors are silently ignored (no change).
- **Custom JSON parser/writer — not IntelliJ PSI:** `JSONReader` parses text into `JSONObject` (list of `JSONTuple(key, value)`) / `JSONArray` / raw `String` tokens. Keys and scalar values are kept as their original source text (keys include quotes; the writer strips them before comparing), so number/string formatting is preserved verbatim. `JSONReader.getFormat()` detects indent, line separator and trailing newline into `JSONFormat`; `JSONWriter` re-serializes using that format (no indent detected → compact output).

## Releases / compatibility

Most changes are compatibility updates for new IntelliJ versions. A release typically touches:
- `gradle.properties`: `pluginVersion`, `platformVersion`, `pluginSinceBuild` / `pluginUntilBuild`
- `CHANGELOG.md` (Keep a Changelog format) — change notes in the plugin manifest are generated from the entry matching `pluginVersion`
- `gradle/libs.versions.toml` for plugin/library versions

The plugin description shown on the Marketplace is extracted from the `<!-- Plugin description -->` block in `README.md`; the build fails if those markers are missing.
