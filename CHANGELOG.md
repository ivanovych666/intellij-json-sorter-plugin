<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# JSON Sorter

## [Unreleased]

## [2.3.1] - 2026-12-23

- The error notification now has an action for each failed file that opens it at the error position.
- The error notification now lists all failed files, so the "Show all" dialog is removed.

## [2.3.0] - 2026-12-23

- **Changed behavior:** with a selection in the editor, sorting may no longer affect the whole file, unlike before. Only the object or array picked by the selection is sorted, and the rest of the file is left as it is. To sort the whole file, clear the selection or select the whole file.
- Files that cannot be parsed are now reported in a notification (file, line, column and reason) instead of being skipped silently. If there are more than five, "Show all" opens the full list.
- A too deeply nested file is now reported the same way instead of aborting the whole sort.
- Files that cannot be opened as text (for example, too large) are now listed in the notification too.

## [2.2.0] - 2026-12-22

- Fixed natural sort of numbers longer than 20 digits (digit runs are now compared as numbers of any length).
- Fixed pretty-printed output of empty objects and arrays (`{}` and `[]` no longer get a blank line inside).
- Fixed multi-line JSON without indentation being collapsed into a single line.
- Fixed indent detection when the file contains whitespace-only lines.
- Added support for a leading UTF-8 BOM (it is now preserved).
- Sorting several files from the Project tool window can now be undone in a single step.
- Searching for JSON files in selected directories no longer blocks the UI.
- Fixed possible errors for files without a document and when no project is available.

## [2.1.6] - 2026-07-21

- Fixed issue #22 (Compatibility with the IntelliJ 2026.2+)

## [2.1.5] - 2026-04-07

- Fixed issue #20 (Compatibility with the IntelliJ 2026.1+)

## [2.1.4] - 2025-11-18

- Fixed issue #19 (Compatibility with the IntelliJ 2025.3+)

## [2.1.3] - 2025-08-09

- Fixed issue #18 (Compatibility with the IntelliJ 2024.3+)

## [2.1.2] - 2025-03-27

- Fixed issue #17 (Compatibility with the IntelliJ 2025.1)

## [2.1.1] - 2024-10-10

- Fixed issue #16 (Compatibility with the IntelliJ 2024.3)

## [2.1.0] - 2024-09-16

- Added the ability to sort multiple files from selected files and directories from the Project tool window.

## [2.0.0] - 2024-09-09

- Fixed issues #11, #12, #13 (`ActionUpdateThread.OLD_EDT` is deprecated and going to be removed soon).
- Migrated from DevKit plugin to Gradle plugin.

## [1.0.0-beta.3.4] - 2019-12-01

- Fixed issue #7 (Undo doesn't work after a file is sorted).

## [1.0.0-beta.3.3] - 2019-05-24

- Fixed issue #4 (wrong order for shorter keys).

## [1.0.0-beta.3.2] - 2018-12-13

- Fixed issue #1 (problem with escaped double quotes at the beginning of the string).

## [1.0.0-beta.3.1] - 2018-08-28

## [1.0.0-beta.2] - 2018-08-15

## [1.0.0-beta.1] - 2018-08-06

## [1.0.0-beta] - 2018-08-05
