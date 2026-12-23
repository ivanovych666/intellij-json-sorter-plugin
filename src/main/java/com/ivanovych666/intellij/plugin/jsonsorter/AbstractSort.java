package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Caret;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.SingleRootFileViewProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractSort extends AnAction {

    abstract Comparator<String> comparator();

    private record Replacement(int start, int end, String text) {
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent anActionEvent) {
        DataContext dataContext = anActionEvent.getDataContext();
        DataContextUtils dataContextUtils = new DataContextUtils(dataContext);
        Project project = dataContextUtils.getProject();
        if (project == null) {
            return;
        }
        Editor editor = dataContextUtils.getEditor();
        if (editor == null) {
            projectAction(project, dataContextUtils);
        } else {
            editorAction(project, editor);
        }
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    private void projectAction(@NotNull Project project, @NotNull DataContextUtils dataContextUtils) {
        VirtualFile[] selectedFiles = dataContextUtils.getVirtualFileArray();
        // Directory traversal can be slow, so it runs under a cancellable progress instead of freezing the EDT
        VirtualFile[] jsonFiles = ProgressManager.getInstance().run(
                new Task.WithResult<VirtualFile[], RuntimeException>(project, "Searching for JSON Files", true) {
                    @Override
                    protected VirtualFile[] compute(@NotNull ProgressIndicator indicator) {
                        return ReadAction.nonBlocking(() -> dataContextUtils.findJsonFiles(project, selectedFiles, false))
                                .executeSynchronously();
                    }
                });

        FileDocumentManager fileDocumentManager = FileDocumentManager.getInstance();
        List<Document> documents = new ArrayList<>();
        ParseErrorReport errors = new ParseErrorReport(project);
        for (VirtualFile file : jsonFiles) {
            // For a file over the size limit the IDE gives a truncated read-only document, which must not be sorted
            if (SingleRootFileViewProvider.isTooLargeForContentLoading(file)) {
                errors.add(file, "File is too large.");
                continue;
            }
            Document document = fileDocumentManager.getDocument(file);
            if (document != null) {
                documents.add(document);
            } else {
                errors.add(file, "Cannot be opened as text.");
            }
        }
        sortDocuments(project, documents, null, errors);
    }

    private void editorAction(@NotNull Project project, @NotNull Editor editor) {
        Caret caret = editor.getCaretModel().getPrimaryCaret();
        sortDocuments(project, List.of(editor.getDocument()), caret.hasSelection() ? caret : null,
                new ParseErrorReport(project));
    }

    /**
     * Sorts all documents in a single write command, so one Undo reverts the whole batch.
     *
     * @param selectedCaret the caret whose selection picks what to sort; {@code null} sorts whole documents
     */
    private void sortDocuments(@NotNull Project project, @NotNull List<Document> documents,
                               @Nullable Caret selectedCaret, @NotNull ParseErrorReport errors) {
        TextRange selection = selectedCaret == null ? null : selectedCaret.getSelectionRange();
        Map<Document, Replacement> updates = new LinkedHashMap<>();
        for (Document document : documents) {
            Replacement replacement = updateContent(document, selection, errors);
            if (replacement != null) {
                updates.put(document, replacement);
            }
        }
        if (!updates.isEmpty()) {
            WriteCommandAction.writeCommandAction(project)
                    .withName("Sort JSON Keys")
                    .run(() -> updates.forEach((document, replacement) -> {
                        document.replaceString(replacement.start(), replacement.end(), replacement.text());
                        if (selectedCaret != null) {
                            // Selects what was sorted, so that the next sort stays within it. It is done inside the
                            // command, otherwise the first Undo would only restore the selection
                            selectedCaret.setSelection(replacement.start(),
                                    replacement.start() + replacement.text().length());
                        }
                    }));
        }
        if (!errors.isEmpty()) {
            errors.show();
        }
    }

    /**
     * Sorts the node picked by {@code selection}, or the whole text if there is no selection.
     *
     * @return the range to replace with its sorted text, or {@code null} if there is nothing to change. A parse
     * failure is added to {@code errors}.
     */
    private @Nullable Replacement updateContent(@NotNull Document document, @Nullable TextRange selection,
                                                @NotNull ParseErrorReport errors) {
        String text = document.getText();
        if (text.isBlank()) {
            return null;
        }
        JSONReader reader = new JSONReader(text);
        // The reader and the writer are recursive. An overflow fails only this file, not the whole action
        try {
            Object value;
            try {
                value = reader.read();
            } catch (Exception e) {
                errors.add(document, reader.getPosition(), e.getMessage());
                return null;
            }
            JSONWriter writer = new JSONWriter(comparator(), reader.getFormat());
            Object target = selection == null ? value
                    : JSONSelection.find(text, value, selection.getStartOffset(), selection.getEndOffset());
            Replacement replacement = target != value && target instanceof JSONNode<?> node
                    ? new Replacement(node.start, node.end, writer.writeFragment(node, lineIndent(text, node.start)))
                    : new Replacement(0, text.length(), writer.writeDocument(value));
            boolean unchanged = text.substring(replacement.start(), replacement.end()).equals(replacement.text());
            return unchanged ? null : replacement;
        } catch (StackOverflowError e) {
            errors.add(document, reader.getPosition(), "Nesting is too deep.");
            return null;
        }
    }

    private static String lineIndent(@NotNull String text, int offset) {
        int indentStart = text.lastIndexOf('\n', offset) + 1;
        int indentEnd = indentStart;
        while (text.charAt(indentEnd) == ' ' || text.charAt(indentEnd) == '\t') {
            indentEnd++;
        }
        return text.substring(indentStart, indentEnd);
    }
}
