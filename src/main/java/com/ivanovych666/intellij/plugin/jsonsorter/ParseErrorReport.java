package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Collects parse failures of one action and shows them in a single notification.
 */
final class ParseErrorReport {

    private static final String TITLE = "JSON Sorter: cannot parse JSON";

    private final Project project;
    private final List<Failure> errors = new ArrayList<>();

    /**
     * @param file     the file the action opens; {@code null} if there is no file, so no action
     * @param offset   where to put the caret; {@code -1} if the failure has no position
     * @param location the action text
     */
    private record Failure(@Nullable VirtualFile file, int offset, String location, String message) {
    }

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
        errors.add(new Failure(file, offset, path + " (" + (line + 1) + ":" + (column + 1) + ")", message));
    }

    /**
     * Records a failure that has no position, as {@code path: message}.
     */
    void add(@NotNull VirtualFile file, String message) {
        errors.add(new Failure(file, -1, path(file), message));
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
                .map(failure -> StringUtil.escapeXmlEntities(failure.location() + ": " + failure.message()))
                .collect(Collectors.joining("<br>"));
        Notification notification = NotificationGroupManager.getInstance()
                .getNotificationGroup("JSON Sorter")
                .createNotification(TITLE, content, NotificationType.WARNING);
        for (Failure failure : errors) {
            if (failure.file() != null) {
                notification.addAction(openAction(failure.file(), failure.offset(), failure.location()));
            }
        }
        notification.notify(project);
    }

    private NotificationAction openAction(@NotNull VirtualFile file, int offset, @NotNull String text) {
        NotificationAction action = NotificationAction.createSimple(text, () -> {
            if (file.isValid()) {
                new OpenFileDescriptor(project, file, offset).navigate(true);
            }
        });
        // An underscore in a file name must not be taken for a mnemonic
        action.getTemplatePresentation().setText(text, false);
        return action;
    }
}
