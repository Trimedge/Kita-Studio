package com.kitastudio.ui;

import com.kitastudio.io.AppLog;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Label;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.List;

/** The studio's error message and, for developers, its Logs window. Engine thread only. */
final class ProblemDialogs {

    private static final float ERROR_WIDTH = 460f;
    private static final float LOGS_WIDTH = 760f;
    private static final float TEXT_WIDTH = ERROR_WIDTH - 2 * Widgets.DIALOG_PADDING;
    // Lines of the stack trace shown in debug mode; Copy details has all of it.
    private static final int TRACE_LINES = 8;
    // Lines in the Logs window; the log file has the rest.
    private static final int LOG_LINES = 28;

    private final Workspace workspace;

    ProblemDialogs(Workspace workspace) {
        this.workspace = workspace;
    }

    /** {@code error} may be null for a failure that has no exception (an export that could not be written). */
    void showError(String headline, String message, Throwable error) {
        String details = ErrorWindow.details(message, error);
        Widgets.showDialog(headline, ERROR_WIDTH, dialog -> {
            text(dialog, message, StudioStyle.HINT);
            if (AppLog.isDebug() && error != null) {
                String[] lines = AppLog.describe(error).split("\n");
                for (int i = 0; i < Math.min(TRACE_LINES, lines.length); i++) {
                    Label line = dialog.addChild(new Label(lines[i].replace('\t', ' '), StudioStyle.HINT));
                    Widgets.shorten(line, TEXT_WIDTH);
                }
            }
            Label status = text(dialog, "The details are also in the log.", StudioStyle.HINT);
            Button copy = Widgets.button(Icon.COPY, "Copy details", StudioStyle.CHOICE);
            copy.addClickCommands(source -> copy(details, status));
            Button logs = Widgets.button(Icon.FOLDER_OPEN, "Log folder", StudioStyle.CHOICE);
            logs.addClickCommands(source -> openFolder(status));
            Button ok = Widgets.button(Icon.CHECK, "OK", StudioStyle.PRIMARY);
            ok.addClickCommands(source -> GuiGlobals.getInstance().getPopupState().closePopup(dialog));
            Widgets.buttonRow(dialog, ERROR_WIDTH, copy, logs, ok);
        });
    }

    /** The last lines of this run's log, newest at the bottom. */
    void showLogs() {
        Widgets.showDialog("Logs", LOGS_WIDTH, dialog -> {
            List<String> all = AppLog.recentLines();
            text(dialog, "This run's latest log lines" + (AppLog.isDebug() ? ", in debug mode" : "")
                    + ". The file is " + AppLog.currentFile(), StudioStyle.HINT);
            Container lines = dialog.addChild(new Container());
            // Entries can span lines (stack traces); show the last few lines of text, not the last few entries.
            String[] text = String.join("\n", all).split("\n");
            for (int i = Math.max(0, text.length - LOG_LINES); i < text.length; i++) {
                Label line = lines.addChild(new Label(text[i].replace('\t', ' '), StudioStyle.HINT));
                Widgets.shorten(line, LOGS_WIDTH - 2 * Widgets.DIALOG_PADDING);
            }
            Label status = text(dialog, " ", StudioStyle.HINT);
            Button copy = Widgets.button(Icon.COPY, "Copy log", StudioStyle.CHOICE);
            copy.addClickCommands(source -> copy(String.join("\n", all), status));
            Button folder = Widgets.button(Icon.FOLDER_OPEN, "Open log folder", StudioStyle.CHOICE);
            folder.addClickCommands(source -> openFolder(status));
            Button refresh = Widgets.button(Icon.RESET, "Refresh", StudioStyle.PRIMARY);
            refresh.addClickCommands(source -> {
                GuiGlobals.getInstance().getPopupState().closePopup(dialog);
                showLogs();
            });
            Widgets.buttonRow(dialog, LOGS_WIDTH, copy, folder, refresh);
        });
    }

    private static Label text(Container dialog, String text, com.simsilica.lemur.style.ElementId look) {
        Label label = dialog.addChild(new Label(text, look));
        label.setMaxWidth(TEXT_WIDTH);
        return label;
    }

    // The clipboard can block, so it runs on its own thread; the result comes back with enqueue (rule 4).
    private void copy(String text, Label status) {
        Thread copier = new Thread(() -> {
            String message;
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                message = "Copied.";
            } catch (Exception e) {
                message = "Could not copy: " + e.getMessage();
            }
            String shown = message;
            workspace.getApplication().enqueue(() -> status.setText(shown));
        }, "CopyDetails");
        copier.setDaemon(true);
        copier.start();
    }

    private void openFolder(Label status) {
        ErrorWindow.openLogFolder(message -> workspace.getApplication().enqueue(() -> status.setText(message)));
    }
}
