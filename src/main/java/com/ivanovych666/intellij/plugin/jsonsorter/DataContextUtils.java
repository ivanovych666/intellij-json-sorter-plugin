package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.json.JsonFileType;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Locale;

public class DataContextUtils {
    private final DataContext dataContext;

    DataContextUtils(@NotNull DataContext dataContext) {
        this.dataContext = dataContext;
    }

    public Project getProject() {
        return CommonDataKeys.PROJECT.getData(dataContext);
    }

    public Editor getEditor() {
        return CommonDataKeys.EDITOR.getData(dataContext);
    }

    public VirtualFile @NotNull [] getSelectedJsonFiles(boolean returnFirst) {
        Project project = getProject();
        if (project == null) {
            return new VirtualFile[0];
        }
        return findJsonFiles(project, getVirtualFileArray(), returnFirst);
    }

    /**
     * Finds JSON files among {@code selectedFiles} and under selected directories. Does not touch the
     * {@link DataContext}, so it can run in a background read action.
     */
    public VirtualFile @NotNull [] findJsonFiles(@NotNull Project project, VirtualFile @NotNull [] selectedFiles, boolean returnFirst) {
        ArrayList<VirtualFile> list = new ArrayList<>();

        for (VirtualFile selectedFile : selectedFiles) {
            if (selectedFile.isDirectory()) {
                // Ignored content is skipped, unless the selected directory is itself ignored.
                boolean skipIgnored = !isIgnored(project, selectedFile);

                VfsUtilCore.iterateChildrenRecursively(selectedFile, file -> {
                    if (skipIgnored && isIgnored(project, file)) {
                        return false;
                    }
                    return file.isDirectory() || isJson(file);
                }, file -> {
                    if (isJson(file)) {
                        list.add(file);
                        return !returnFirst;
                    }
                    return true;
                });
            } else if (isJson(selectedFile)) {
                list.add(selectedFile);
            }

            if (returnFirst && !list.isEmpty()) {
                break;
            }
        }

        return list.toArray(new VirtualFile[0]);
    }

    public VirtualFile @NotNull [] getVirtualFileArray() {
        VirtualFile[] virtualFileArray = CommonDataKeys.VIRTUAL_FILE_ARRAY.getData(dataContext);
        if (virtualFileArray == null) {
            VirtualFile virtualFile = CommonDataKeys.VIRTUAL_FILE.getData(dataContext);
            if (virtualFile == null) {
                virtualFileArray = new VirtualFile[0];
            } else {
                virtualFileArray = new VirtualFile[]{virtualFile};
            }
        }
        return virtualFileArray;
    }

    /**
     * Excluded from the project, ignored by the IDE (file type settings) or ignored by VCS (e.g. .gitignore).
     */
    private boolean isIgnored(@NotNull Project project, @NotNull VirtualFile file) {
        return ProjectFileIndex.getInstance(project).isExcluded(file)
                || FileTypeManager.getInstance().isFileIgnored(file)
                || ChangeListManager.getInstance(project).isIgnoredFile(file);
    }

    private boolean isJson(@NotNull VirtualFile file) {
        String path = file.getPath();
        FileType type = file.getFileType();
        return JsonFileType.INSTANCE.equals(type) || path.toLowerCase(Locale.ROOT).endsWith(".json");
    }
}
