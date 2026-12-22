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
import com.intellij.psi.*;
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
        if (dataContextUtils.getProject() == null) {
            return;
        }
        Editor editor = dataContextUtils.getEditor();
        if (editor == null) {
            projectAction(dataContextUtils);
        } else {
            editorAction(dataContextUtils);
        }
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    private void projectAction(@NotNull DataContextUtils dataContextUtils) {
        Project project = dataContextUtils.getProject();
        VirtualFile[] selectedFiles = dataContextUtils.getVirtualFileArray();
        // Directory traversal can be slow, so it runs under a cancellable progress instead of freezing the EDT
        VirtualFile[] jsonFiles = ProgressManager.getInstance().run(
                new Task.WithResult<VirtualFile[], RuntimeException>(project, "Searching for JSON Files", true) {
                    @Override
                    protected VirtualFile[] compute(@NotNull ProgressIndicator indicator) {
                        return ReadAction.compute(() -> dataContextUtils.findJsonFiles(project, selectedFiles, false));
                    }
                });

        FileDocumentManager fileDocumentManager = FileDocumentManager.getInstance();
        List<Document> documents = new ArrayList<>();
        for (VirtualFile file : jsonFiles) {
            Document document = fileDocumentManager.getDocument(file);
            if (document != null) {
                documents.add(document);
            }
        }
        sortDocuments(project, documents);
    }

    private void editorAction(@NotNull DataContextUtils dataContextUtils) {
        Document document = dataContextUtils.getEditor().getDocument();
        sortDocuments(dataContextUtils.getProject(), List.of(document));
    }

    /**
     * Sorts all documents in a single write command, so one Undo reverts the whole batch.
     */
    private void sortDocuments(@NotNull Project project, @NotNull List<Document> documents) {
        PsiDocumentManager psiDocumentManager = PsiDocumentManager.getInstance(project);
        Map<Document, String> updates = new LinkedHashMap<>();
        for (Document document : documents) {
            psiDocumentManager.commitDocument(document);
            String updatedText = updateContent(document.getText());
            if (updatedText != null) {
                updates.put(document, updatedText);
            }
        }
        if (!updates.isEmpty()) {
            WriteCommandAction.writeCommandAction(project)
                    .withName("Sort JSON Keys")
                    .run(() -> updates.forEach(Document::setText));
        }
    }

    private @Nullable String updateContent(String text) {
        String result = null;
        try {
            JSONReader reader = new JSONReader(text);
            Object value = reader.read();
            JSONWriter writer = new JSONWriter(comparator(), reader.getFormat());
            result = writer.write(value);
        } catch (Exception ignore) {
        }
        return text.equals(result) ? null : result;
    }
}
