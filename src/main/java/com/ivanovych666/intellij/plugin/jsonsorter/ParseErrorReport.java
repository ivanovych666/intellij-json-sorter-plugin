package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.notification.Notification;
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

import javax.swing.event.HyperlinkEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Collects parse failures of one action and shows them in a single notification.
 */
final class ParseErrorReport {

    private static final String TITLE = "JSON Sorter: cannot parse JSON";

    private final Project project;
    private final List<Failure> errors = new ArrayList<>();

    /**
     * @param file     the file the link opens; {@code null} if there is no file, so no link
     * @param offset   where to put the caret; {@code -1} if the failure has no position
     * @param location the link text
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

    // setListener() is deprecated, but notification actions cannot put a link inside the text
    @SuppressWarnings("deprecation")
    void show() {
        Notification notification = NotificationGroupManager.getInstance()
                .getNotificationGroup("JSON Sorter")
                .createNotification(TITLE, html(), NotificationType.WARNING)
                .setListener((source, event) -> open(event));
        notification.notify(project);
    }

    private String html() {
        // File names and messages are escaped. The link target is the index of the failure
        return IntStream.range(0, errors.size())
                .mapToObj(i -> {
                    Failure failure = errors.get(i);
                    String location = StringUtil.escapeXmlEntities(failure.location());
                    if (failure.file() != null) {
                        location = "<a href=\"" + i + "\">" + location + "</a>";
                    }
                    return location + ": " + StringUtil.escapeXmlEntities(failure.message());
                })
                .collect(Collectors.joining("<br>"));
    }

    /**
     * Opens the file of the clicked link at the position of its failure.
     */
    private void open(@NotNull HyperlinkEvent event) {
        if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED) {
            return;
        }
        Failure failure = errors.get(Integer.parseInt(event.getDescription()));
        if (failure.file() == null || !failure.file().isValid()) {
            return;
        }
        new OpenFileDescriptor(project, failure.file(), failure.offset()).navigate(true);
    }
}
