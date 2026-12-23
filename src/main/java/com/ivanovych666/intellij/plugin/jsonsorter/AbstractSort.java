package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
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
        sortDocuments(project, documents, errors);
    }

    private void editorAction(@NotNull Project project, @NotNull Editor editor) {
        sortDocuments(project, List.of(editor.getDocument()), new ParseErrorReport(project));
    }

    /**
     * Sorts all documents in a single write command, so one Undo reverts the whole batch.
     */
    private void sortDocuments(@NotNull Project project, @NotNull List<Document> documents,
                               @NotNull ParseErrorReport errors) {
        Map<Document, String> updates = new LinkedHashMap<>();
        for (Document document : documents) {
            String updatedText = updateContent(document, errors);
            if (updatedText != null) {
                updates.put(document, updatedText);
            }
        }
        if (!updates.isEmpty()) {
            WriteCommandAction.writeCommandAction(project)
                    .withName("Sort JSON Keys")
                    .run(() -> updates.forEach(Document::setText));
        }
        if (!errors.isEmpty()) {
            errors.show();
        }
    }

    /**
     * @return the sorted text, or {@code null} if there is nothing to change. A parse failure is added to
     * {@code errors}.
     */
    private @Nullable String updateContent(@NotNull Document document, @NotNull ParseErrorReport errors) {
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
            String result = new JSONWriter(comparator(), reader.getFormat()).write(value);
            return text.equals(result) ? null : result;
        } catch (StackOverflowError e) {
            errors.add(document, reader.getPosition(), "Nesting is too deep.");
            return null;
        }
    }
}
