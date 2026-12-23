package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Collects parse failures of one action and shows them in a single notification.
 */
final class ParseErrorReport {

    private static final int MAX_REPORTED_ERRORS = 5;

    private final Project project;
    private final List<String> errors = new ArrayList<>();

    ParseErrorReport(@NotNull Project project) {
        this.project = project;
    }

    /**
     * Records the failure as {@code path (line:column): message}, escaped because notification content is HTML.
     */
    void add(@NotNull Document document, int offset, String message) {
        int line = document.getLineNumber(offset);
        int column = offset - document.getLineStartOffset(line);
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        String path = file == null ? "" : ProjectUtil.calcRelativeToProjectPath(file, project);
        errors.add(StringUtil.escapeXmlEntities(path + " (" + (line + 1) + ":" + (column + 1) + "): " + message));
    }

    boolean isEmpty() {
        return errors.isEmpty();
    }

    void show() {
        String content = errors.stream().limit(MAX_REPORTED_ERRORS).collect(Collectors.joining("<br>"));
        if (errors.size() > MAX_REPORTED_ERRORS) {
            content += "<br>\u2026and " + (errors.size() - MAX_REPORTED_ERRORS) + " more";
        }
        NotificationGroupManager.getInstance()
                .getNotificationGroup("JSON Sorter")
                .createNotification("JSON Sorter: cannot parse JSON", content, NotificationType.WARNING)
                .notify(project);
    }
}
