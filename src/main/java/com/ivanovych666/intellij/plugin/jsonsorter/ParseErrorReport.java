package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.ui.DialogBuilder;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Collects parse failures of one action and shows them in a single notification.
 */
final class ParseErrorReport {

    private static final int MAX_REPORTED_ERRORS = 5;
    private static final String TITLE = "JSON Sorter: cannot parse JSON";

    private final Project project;
    private final List<String> errors = new ArrayList<>();

    ParseErrorReport(@NotNull Project project) {
        this.project = project;
    }

    /**
     * Records the failure as {@code path (line:column): message}.
     */
    void add(@NotNull Document document, int offset, String message) {
        int line = document.getLineNumber(offset);
        int column = offset - document.getLineStartOffset(line);
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        String path = file == null ? "" : path(file);
        errors.add(path + " (" + (line + 1) + ":" + (column + 1) + "): " + message);
    }

    /**
     * Records a failure that has no position, as {@code path: message}.
     */
    void add(@NotNull VirtualFile file, String message) {
        errors.add(path(file) + ": " + message);
    }

    private String path(@NotNull VirtualFile file) {
        return ProjectUtil.calcRelativeToProjectPath(file, project);
    }

    boolean isEmpty() {
        return errors.isEmpty();
    }

    void show() {
        // Notification content is HTML, so file names and messages are escaped
        String content = errors.stream()
                .limit(MAX_REPORTED_ERRORS)
                .map(StringUtil::escapeXmlEntities)
                .collect(Collectors.joining("<br>"));
        boolean truncated = errors.size() > MAX_REPORTED_ERRORS;
        if (truncated) {
            content += "<br>\u2026and " + (errors.size() - MAX_REPORTED_ERRORS) + " more";
        }
        Notification notification = NotificationGroupManager.getInstance()
                .getNotificationGroup("JSON Sorter")
                .createNotification(TITLE, content, NotificationType.WARNING);
        if (truncated) {
            notification.addAction(NotificationAction.createSimple("Show all", this::showAll));
        }
        notification.notify(project);
    }

    private void showAll() {
        JBTextArea textArea = new JBTextArea(String.join("\n", errors), 20, 80);
        textArea.setEditable(false);
        DialogBuilder dialog = new DialogBuilder(project);
        dialog.setTitle(TITLE);
        dialog.setCenterPanel(new JBScrollPane(textArea));
        dialog.addCloseButton();
        dialog.show();
    }
}
