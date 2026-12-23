package com.ivanovych666.intellij.plugin.jsonsorter;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.command.undo.UndoManager;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.util.io.FileUtilRt;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.PsiTestUtil;
import com.intellij.testFramework.TestActionEvent;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class PluginActionsTest extends BasePlatformTestCase {

    public void testGroupUsesBackgroundUpdateThread() {
        assertEquals(ActionUpdateThread.BGT, new JSONSorterGroup().getActionUpdateThread());
    }

    public void testGroupVisibilityForJsonAndNonJsonFiles() {
        PsiFile jsonFile = myFixture.configureByText("data.json", "{\"b\":1,\"a\":2}");
        PsiFile txtFile = myFixture.configureByText("notes.txt", "hello");

        JSONSorterGroup group = new JSONSorterGroup();

        AnActionEvent jsonEvent = TestActionEvent.createTestEvent(
                group,
                SimpleDataContext.builder()
                        .add(CommonDataKeys.PROJECT, getProject())
                        .add(CommonDataKeys.VIRTUAL_FILE, jsonFile.getVirtualFile())
                        .build()
        );
        group.update(jsonEvent);
        assertTrue(jsonEvent.getPresentation().isEnabledAndVisible());

        AnActionEvent txtEvent = TestActionEvent.createTestEvent(
                group,
                SimpleDataContext.builder()
                        .add(CommonDataKeys.PROJECT, getProject())
                        .add(CommonDataKeys.VIRTUAL_FILE, txtFile.getVirtualFile())
                        .build()
        );
        group.update(txtEvent);
        assertFalse(txtEvent.getPresentation().isEnabledAndVisible());
    }

    public void testGroupVisibilityForDirectories() {
        myFixture.addFileToProject("withJson/nested/a.json", "{\"b\":1,\"a\":2}");
        myFixture.addFileToProject("noJson/readme.txt", "hello");

        VirtualFile withJsonDir = myFixture.findFileInTempDir("withJson");
        VirtualFile noJsonDir = myFixture.findFileInTempDir("noJson");
        assertNotNull(withJsonDir);
        assertNotNull(noJsonDir);

        JSONSorterGroup group = new JSONSorterGroup();

        AnActionEvent visibleEvent = TestActionEvent.createTestEvent(
                group,
                SimpleDataContext.builder()
                        .add(CommonDataKeys.PROJECT, getProject())
                        .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{withJsonDir})
                        .build()
        );
        group.update(visibleEvent);
        assertTrue(visibleEvent.getPresentation().isEnabledAndVisible());

        AnActionEvent hiddenEvent = TestActionEvent.createTestEvent(
                group,
                SimpleDataContext.builder()
                        .add(CommonDataKeys.PROJECT, getProject())
                        .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{noJsonDir})
                        .build()
        );
        group.update(hiddenEvent);
        assertFalse(hiddenEvent.getPresentation().isEnabledAndVisible());
    }

    public void testEditorSortAndUndo() {
        String original = "{\n  \"c\": 3,\n  \"a\": 1,\n  \"b\": 2\n}";
        String sorted = "{\n  \"a\": 1,\n  \"b\": 2,\n  \"c\": 3\n}";
        PsiFile file = myFixture.configureByText("sample.json", original);

        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();

        action.actionPerformed(TestActionEvent.createTestEvent(action, context));
        myFixture.checkResult(sorted);

        myFixture.performEditorAction(IdeActions.ACTION_UNDO);
        myFixture.checkResult(original);
    }

    public void testEditorSortsOnlySelectedNodeAndUndo() {
        String original = "{\n  \"z\": 1,\n  \"rules\": {\n    \"b\": {\"d\": 1, \"c\": 2},\n    \"a\": 2\n  },\n  \"env\": { \"y\": 1, \"x\": 2 }\n}\n";
        String sorted = "{\n  \"z\": 1,\n  \"rules\": {\n    \"a\": 2,\n    \"b\": {\n      \"c\": 2,\n      \"d\": 1\n    }\n  },\n  \"env\": { \"y\": 1, \"x\": 2 }\n}\n";
        PsiFile file = myFixture.configureByText("rules.json",
                original.replace("\"rules\"", "\"<selection>rules</selection>\""));

        sortEditor(file);
        myFixture.checkResult(sorted);

        // Sorting the already sorted node changes nothing
        sortEditor(file);
        myFixture.checkResult(sorted);

        myFixture.performEditorAction(IdeActions.ACTION_UNDO);
        myFixture.checkResult(original);
    }

    public void testEditorSortsWholeFileWhenSelectionCoversIt() {
        PsiFile file = myFixture.configureByText("all.json", "<selection>{\"b\":{\"d\":1,\"c\":2},\"a\":2}</selection>");

        sortEditor(file);

        myFixture.checkResult("{\"a\":2,\"b\":{\"c\":2,\"d\":1}}");
    }

    public void testEditorSortWithSelectionInInvalidJsonLeavesDocumentUnchanged() {
        String invalid = "{ \"x\": { \"b\": 1, \"a\": 2 }, }";
        PsiFile file = myFixture.configureByText("broken.json", invalid.replace("\"x\"", "\"<selection>x</selection>\""));

        List<Notification> notifications = collectNotifications();
        sortEditor(file);

        myFixture.checkResult(invalid);
        assertEquals(1, notifications.size());
    }

    public void testEditorSelectsSortedNodeSoNextSortStaysInIt() {
        PsiFile file = myFixture.configureByText("again.json",
                "{\n  \"z\": 1,\n  \"r\": {\n    \"c\": 1,\n    <selection>\"b\": 2</selection>,\n    \"a\": 3\n  }\n}");

        sortEditor(file);

        myFixture.checkResult("{\n  \"z\": 1,\n  \"r\": <selection>{\n    \"a\": 3,\n    \"b\": 2,\n    \"c\": 1\n  }</selection>\n}");
    }

    private void sortEditor(PsiFile file) {
        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();
        action.actionPerformed(TestActionEvent.createTestEvent(action, context));
    }

    public void testWithoutProjectNothingIsSortedAndNoJsonFilesFound() {
        String original = "{\"b\":1,\"a\":2}";
        PsiFile file = myFixture.configureByText("noproject.json", original);

        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();

        assertEquals(0, new DataContextUtils(context).getSelectedJsonFiles(false).length);
        action.actionPerformed(TestActionEvent.createTestEvent(action, context));
        myFixture.checkResult(original);
    }

    public void testEditorSortInvalidJsonLeavesDocumentUnchanged() {
        String invalid = "{ \"b\": 1, \"a\": }";
        PsiFile file = myFixture.configureByText("broken.json", invalid);

        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();

        List<Notification> notifications = collectNotifications();
        action.actionPerformed(TestActionEvent.createTestEvent(action, context));
        myFixture.checkResult(invalid);

        assertEquals(1, notifications.size());
        assertEquals(NotificationType.WARNING, notifications.get(0).getType());
        String content = notifications.get(0).getContent();
        assertTrue(content, content.endsWith("broken.json (1:16): Expected value."));
    }

    public void testErrorActionOpensFileAtErrorPosition() {
        PsiFile broken = myFixture.addFileToProject("link/broken_file.json", "{\n\t\"a\": }");

        List<Notification> notifications = collectNotifications();
        sortDirectory("link");

        Notification notification = notifications.get(0);
        AnAction openFile = notification.getActions().get(0);
        assertTrue(openFile.getTemplateText(), openFile.getTemplateText().endsWith("broken_file.json (2:7)"));
        Notification.fire(notification, openFile, null);

        Editor editor = FileEditorManager.getInstance(getProject()).getSelectedTextEditor();
        assertNotNull(editor);
        assertEquals(broken.getVirtualFile(),
                FileDocumentManager.getInstance().getFile(editor.getDocument()));
        assertEquals(8, editor.getCaretModel().getOffset());
    }

    public void testProjectViewReportsAllInvalidFilesInOneNotification() {
        PsiFile valid = myFixture.addFileToProject("mixed/valid.json", "{\"b\":1,\"a\":2}");
        myFixture.addFileToProject("mixed/first.json", "{\n  \"a\": }");
        myFixture.addFileToProject("mixed/second.json", "[1,]");

        List<Notification> notifications = collectNotifications();
        sortDirectory("mixed");

        assertEquals("{\"a\":2,\"b\":1}",
                FileDocumentManager.getInstance().getDocument(valid.getVirtualFile()).getText());
        assertEquals(1, notifications.size());
        String content = notifications.get(0).getContent();
        assertTrue(content, content.contains("first.json (2:8): Expected value."));
        assertTrue(content, content.contains("second.json (1:4): Expected value."));
        assertEquals(2, notifications.get(0).getActions().size());
    }

    public void testTooDeeplyNestedFileDoesNotStopSortingOthers() {
        PsiFile valid = myFixture.addFileToProject("deep/valid.json", "{\"b\":1,\"a\":2}");
        myFixture.addFileToProject("deep/nested.json", "[".repeat(100_000) + "]".repeat(100_000));

        List<Notification> notifications = collectNotifications();
        sortDirectory("deep");

        assertEquals("{\"a\":2,\"b\":1}",
                FileDocumentManager.getInstance().getDocument(valid.getVirtualFile()).getText());
        assertEquals(1, notifications.size());
        String content = notifications.get(0).getContent();
        assertTrue(content, content.contains("nested.json (1:"));
        assertTrue(content, content.endsWith("Nesting is too deep."));
    }

    public void testFileWithoutDocumentIsReported() {
        myFixture.addFileToProject("big/huge.json", " ".repeat(FileUtilRt.getUserContentLoadLimit() + 1));

        List<Notification> notifications = collectNotifications();
        sortDirectory("big");

        assertEquals(1, notifications.size());
        String content = notifications.get(0).getContent();
        assertTrue(content, content.endsWith("huge.json: File is too large."));
    }

    public void testNotificationListsAllFiles() {
        for (int i = 0; i < 7; i++) {
            myFixture.addFileToProject("many/" + i + ".json", "[1,]");
        }

        List<Notification> notifications = collectNotifications();
        sortDirectory("many");

        assertEquals(1, notifications.size());
        String[] lines = notifications.get(0).getContent().split("<br>");
        assertEquals(7, lines.length);
        assertEquals(7, notifications.get(0).getActions().size());
    }

    public void testValidAndBlankFilesAreNotReported() {
        myFixture.addFileToProject("fine/valid.json", "{\"b\":1,\"a\":2}");
        myFixture.addFileToProject("fine/empty.json", "");
        myFixture.addFileToProject("fine/blank.json", " \n ");

        List<Notification> notifications = collectNotifications();
        sortDirectory("fine");

        assertEmpty(notifications);
    }

    private List<Notification> collectNotifications() {
        List<Notification> notifications = new ArrayList<>();
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, new Notifications() {
                    @Override
                    public void notify(@NotNull Notification notification) {
                        notifications.add(notification);
                    }
                });
        return notifications;
    }

    private void sortDirectory(String path) {
        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{myFixture.findFileInTempDir(path)})
                .build();
        action.actionPerformed(TestActionEvent.createTestEvent(action, context));
    }

    public void testProjectViewSortRecursivelyAndSkipsExcludedUnlessSelected() {
        PsiFile first = myFixture.addFileToProject("root/first.json", "{\"item10\":1,\"item2\":2,\"item1\":3}");
        PsiFile nested = myFixture.addFileToProject("root/sub/nested.json", "{\"b\":1,\"a\":2}");
        PsiFile excluded = myFixture.addFileToProject("root/excluded/skip.json", "{\"b\":1,\"a\":2}");
        PsiFile textFile = myFixture.addFileToProject("root/note.txt", "{\"b\":1,\"a\":2}");

        VirtualFile rootDir = myFixture.findFileInTempDir("root");
        VirtualFile excludedDir = myFixture.findFileInTempDir("root/excluded");
        assertNotNull(rootDir);
        assertNotNull(excludedDir);

        PsiTestUtil.addExcludedRoot(getModule(), excludedDir);
        try {
            NaturalSort action = new NaturalSort();
            DataContext rootContext = SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{rootDir})
                    .build();

            action.actionPerformed(TestActionEvent.createTestEvent(action, rootContext));

            FileDocumentManager fdm = FileDocumentManager.getInstance();
            assertEquals("{\"item1\":3,\"item2\":2,\"item10\":1}", fdm.getDocument(first.getVirtualFile()).getText());
            assertEquals("{\"a\":2,\"b\":1}", fdm.getDocument(nested.getVirtualFile()).getText());
            assertEquals("{\"b\":1,\"a\":2}", fdm.getDocument(excluded.getVirtualFile()).getText());
            assertEquals("{\"b\":1,\"a\":2}", fdm.getDocument(textFile.getVirtualFile()).getText());

            // Selecting the excluded directory directly sorts JSON files inside it
            DataContext excludedContext = SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{excludedDir})
                    .build();

            action.actionPerformed(TestActionEvent.createTestEvent(action, excludedContext));
            assertEquals("{\"a\":2,\"b\":1}", fdm.getDocument(excluded.getVirtualFile()).getText());
        } finally {
            PsiTestUtil.removeExcludedRoot(getModule(), excludedDir);
        }
    }

    public void testProjectViewSkipsIdeIgnoredFilesUnlessSelected() {
        String unsorted = "{\"b\":1,\"a\":2}";
        String sorted = "{\"a\":2,\"b\":1}";
        PsiFile normal = myFixture.addFileToProject("ign/normal.json", unsorted);
        PsiFile ignoredFile = myFixture.addFileToProject("ign/skipme.json", unsorted);
        PsiFile insideIgnoredDir = myFixture.addFileToProject("ign/skipdir/inner.json", unsorted);

        VirtualFile rootDir = myFixture.findFileInTempDir("ign");
        VirtualFile ignoredDir = myFixture.findFileInTempDir("ign/skipdir");

        FileTypeManager ftm = FileTypeManager.getInstance();
        String oldIgnored = ftm.getIgnoredFilesList();
        WriteAction.runAndWait(() -> ftm.setIgnoredFilesList(oldIgnored + ";skipme.json;skipdir"));
        try {
            NaturalSort action = new NaturalSort();
            FileDocumentManager fdm = FileDocumentManager.getInstance();

            // Selecting the parent directory skips ignored file and ignored directory
            action.actionPerformed(TestActionEvent.createTestEvent(action, SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{rootDir})
                    .build()));
            assertEquals(sorted, fdm.getDocument(normal.getVirtualFile()).getText());
            assertEquals(unsorted, fdm.getDocument(ignoredFile.getVirtualFile()).getText());
            assertEquals(unsorted, fdm.getDocument(insideIgnoredDir.getVirtualFile()).getText());

            // Selecting the ignored file directly sorts it
            action.actionPerformed(TestActionEvent.createTestEvent(action, SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{ignoredFile.getVirtualFile()})
                    .build()));
            assertEquals(sorted, fdm.getDocument(ignoredFile.getVirtualFile()).getText());

            // Selecting the ignored directory sorts everything inside it
            action.actionPerformed(TestActionEvent.createTestEvent(action, SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{ignoredDir})
                    .build()));
            assertEquals(sorted, fdm.getDocument(insideIgnoredDir.getVirtualFile()).getText());
        } finally {
            WriteAction.runAndWait(() -> ftm.setIgnoredFilesList(oldIgnored));
        }
    }

    public void testProjectViewBulkSortIsUndoneInOneStep() {
        PsiFile first = myFixture.addFileToProject("bulk/first.json", "{\"b\":1,\"a\":2}");
        PsiFile second = myFixture.addFileToProject("bulk/second.json", "{\"d\":1,\"c\":2}");
        VirtualFile dir = myFixture.findFileInTempDir("bulk");

        AlphabeticalSort action = new AlphabeticalSort();
        DataContext context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{dir})
                .build();
        action.actionPerformed(TestActionEvent.createTestEvent(action, context));

        FileDocumentManager fdm = FileDocumentManager.getInstance();
        Document firstDoc = fdm.getDocument(first.getVirtualFile());
        Document secondDoc = fdm.getDocument(second.getVirtualFile());
        assertEquals("{\"a\":2,\"b\":1}", firstDoc.getText());
        assertEquals("{\"c\":2,\"d\":1}", secondDoc.getText());

        UndoManager undoManager = UndoManager.getInstance(getProject());
        FileEditor firstEditor = FileEditorManager.getInstance(getProject()).openFile(first.getVirtualFile(), false)[0];
        assertTrue(undoManager.isUndoAvailable(firstEditor));
        undoManager.undo(firstEditor);

        assertEquals("{\"b\":1,\"a\":2}", firstDoc.getText());
        assertEquals("{\"d\":1,\"c\":2}", secondDoc.getText());
    }

    public void testDataContextUtilsSelectionModes() {
        PsiFile a = myFixture.addFileToProject("sel/a.json", "{}");
        PsiFile b = myFixture.addFileToProject("sel/b.json", "{}");
        myFixture.addFileToProject("sel/c.txt", "text");
        VirtualFile dir = myFixture.findFileInTempDir("sel");
        assertNotNull(dir);

        DataContext arrayContext = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{dir})
                .build();

        VirtualFile[] all = new DataContextUtils(arrayContext).getSelectedJsonFiles(false);
        Set<String> names = Arrays.stream(all).map(VirtualFile::getName).collect(Collectors.toSet());
        assertEquals(Set.of("a.json", "b.json"), names);

        VirtualFile[] firstOnly = new DataContextUtils(arrayContext).getSelectedJsonFiles(true);
        assertEquals(1, firstOnly.length);

        DataContext singleFileContext = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.VIRTUAL_FILE, a.getVirtualFile())
                .build();
        VirtualFile[] single = new DataContextUtils(singleFileContext).getSelectedJsonFiles(false);
        assertEquals(1, single.length);
        assertEquals(a.getVirtualFile(), single[0]);
        assertNotNull(b);

        DataContext emptyContext = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .build();
        assertEquals(0, new DataContextUtils(emptyContext).getSelectedJsonFiles(false).length);
    }
}
