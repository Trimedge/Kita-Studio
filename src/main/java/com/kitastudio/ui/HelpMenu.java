package com.kitastudio.ui;

import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.system.JmeVersion;
import com.jme3.texture.Texture2D;
import com.jme3.texture.plugins.AWTLoader;
import com.kitastudio.AppInfo;
import com.kitastudio.io.AppLog;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.event.PopupState;
import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** The top bar's menu (☰) and its windows; menus and windows are Lemur popups (modal windows dim the studio). */
final class HelpMenu {

    private static final float DIALOG_WIDTH = 460f;
    private static final float TEXT_WIDTH = DIALOG_WIDTH - 2 * Widgets.DIALOG_PADDING;
    // Wide enough for the longest key, "Ctrl+Shift+Z, Ctrl+Y"; keep keys shorter than this.
    private static final float KEY_WIDTH = 165f;

    private final Workspace workspace;

    HelpMenu(Workspace workspace) {
        this.workspace = workspace;
    }

    private static PopupState popups() {
        return GuiGlobals.getInstance().getPopupState();
    }

    void open(Button anchor) {
        Container menu = new Container(StudioStyle.MENU);
        addItem(menu, Icon.CHECK, "Getting started", workspace::showGettingStarted);
        addItem(menu, Icon.CAMERA, "Controls and tips", this::showControls);
        addItem(menu, Icon.KEYBOARD, "Keyboard shortcuts  (F1)", this::showShortcuts);
        addItem(menu, Icon.BUG, "Report a bug\u2026", this::showBugReport);
        if (AppLog.isDebug()) {
            addItem(menu, Icon.SLIDERS, "Logs", workspace::showLogs);
        }
        addItem(menu, Icon.HEART, "Credits", this::showCredits);
        addItem(menu, Icon.INFO, "About " + AppInfo.NAME, this::showAbout);

        Vector3f corner = anchor.getWorldTranslation();
        float width = menu.getPreferredSize().x;
        float x = Math.max(8f, corner.x + anchor.getSize().x - width);
        menu.setLocalTranslation(x, corner.y - anchor.getSize().y - 6f, 0f);
        popups().showPopup(menu);
    }

    private void addItem(Container menu, Icon icon, String text, Runnable action) {
        Button item = menu.addChild(new Button(text, StudioStyle.MENU_ITEM));
        item.setIcon(Icons.component(icon, StudioStyle.MUTED));
        item.addClickCommands(source -> {
            popups().closePopup(menu);
            action.run();
        });
    }

    private static Label text(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.HINT));
        label.setMaxWidth(TEXT_WIDTH);
        return label;
    }

    private static void heading(Container parent, String text) {
        Label label = parent.addChild(new Label(text, StudioStyle.CARD_TITLE));
        label.setInsets(new Insets3f(12, 0, 4, 0));
    }

    // A fixed first column, so every description starts at the same x however long the key is.
    private static void control(Container parent, String input, String action) {
        Container row = parent.addChild(new Container(
                new SpringGridLayout(Axis.X, Axis.Y, FillMode.Last, FillMode.Even)));
        Label key = row.addChild(new Label(input));
        key.setPreferredSize(new Vector3f(KEY_WIDTH, key.getPreferredSize().y, 0));
        Label description = row.addChild(new Label(action, StudioStyle.HINT));
        description.setMaxWidth(TEXT_WIDTH - KEY_WIDTH);
    }

    private void showControls() {
        Widgets.showDialog("Controls and tips", DIALOG_WIDTH, dialog -> {
            heading(dialog, "Making a picture");
            text(dialog, "1. Add a model from Objects on the left, or import your own.");
            text(dialog, "2. Add lights; set power in stops and colour in Kelvin.");
            text(dialog, "3. Frame the shot: crop shape in the top bar, lens on the Camera tab.");
            text(dialog, "4. Add effect layers and colour filters on the Effects tab.");
            text(dialog, "5. Click Export to pick PNG or JPG, the size, and where to save it.");

            heading(dialog, "Mouse and keys");
            control(dialog, "Drag an object", "Slide it across the floor");
            control(dialog, "Drag a gizmo arrow", "Move along that axis only");
            control(dialog, "Drag the ring", "Turn the object");
            control(dialog, "Drag the square", "Make it bigger or smaller");
            control(dialog, "Shift + drag an object", "Lift or lower it");
            control(dialog, "Drag a light", "Sideways: around; up/down: height");
            control(dialog, "Right-drag, arrow keys", "Look around (or orbit: Settings)");
            control(dialog, "W A S D", "Move the camera");
            control(dialog, "Q / Z", "Move up / down");
            control(dialog, "J L I K U O", "Move the selected light");
            control(dialog, "Wheel over a list", "Scroll it");
            control(dialog, "Double-click a slider", "Reset it");
            text(dialog, "More keys: the menu at the top right, then Keyboard shortcuts (or F1).");
        });
    }

    void showShortcuts() {
        Widgets.showDialog("Keyboard shortcuts", DIALOG_WIDTH, dialog -> {
            text(dialog, "Ctrl is Cmd on a Mac. Shortcuts pause while you type in a box.");
            heading(dialog, "Scene");
            control(dialog, "Ctrl+Z", "Undo");
            control(dialog, "Ctrl+Shift+Z, Ctrl+Y", "Redo");
            control(dialog, "Ctrl+N / Ctrl+O", "New scene / open a scene");
            control(dialog, "Ctrl+S / Ctrl+Shift+S", "Save / save as");
            control(dialog, "Ctrl+E", "Export the picture");
            control(dialog, "Ctrl+Shift+E", "Export every saved view");
            control(dialog, "Ctrl+Shift+C", "Copy the picture");
            control(dialog, "Ctrl+P", "Quick photo: saved to Pictures/KitaStudio and copied");
            heading(dialog, "Selection");
            control(dialog, "Delete, Backspace", "Remove the selected item");
            control(dialog, "Ctrl+L", "Lock or unlock the selected item");
            control(dialog, "Esc", "Select nothing");
            heading(dialog, "Lens");
            control(dialog, "- / =", "Shorter / longer lens (14 to 200 mm)");
            control(dialog, "[ / ]", "Wider / narrower aperture, a third stop");
            control(dialog, "F", "Focus on the selected object");
            heading(dialog, "View");
            control(dialog, "Tab", "Hide or show both docks");
            control(dialog, "G / H", "Composition guide / light shapes");
            control(dialog, "T", "Lock or free the tripod");
            control(dialog, "P", "Flat (2D) view / perspective");
            control(dialog, ", / .", "Roll the camera left / right 5\u00B0");
            control(dialog, "R", "Level the horizon");
            control(dialog, "0, 1 to 9", "Main camera tab, camera tab 1 to 9");
        });
    }

    private void showCredits() {
        Widgets.showDialog("Credits", DIALOG_WIDTH, dialog -> {
            text(dialog, AppInfo.NAME + " is built on free and open work by others. Thank you.");
            heading(dialog, "Made with");
            for (AppInfo.Credit credit : AppInfo.CREDITS) {
                control(dialog, credit.name(), credit.use());
            }
        });
    }

    private void showAbout() {
        Widgets.showDialog("About", DIALOG_WIDTH, dialog -> {
            // The logo is its own picture, not the label's icon, whose margin would indent it from the text.
            Container header = dialog.addChild(new Container(
                    new SpringGridLayout(Axis.X, Axis.Y, FillMode.Last, FillMode.Even)));
            Label logo = header.addChild(new Label(""));
            Texture2D picture = new Texture2D(new AWTLoader().load(Logo.at(96), true));
            IconComponent mark = new IconComponent(picture, new Vector2f(0.5f, 0.5f), 0f, 0f, 0.01f, false);
            logo.setIcon(mark);
            Label name = header.addChild(new Label(AppInfo.NAME, StudioStyle.TITLE));
            name.setInsets(new Insets3f(0, 12, 0, 0));
            text(dialog, "Version " + AppInfo.VERSION);
            text(dialog, AppInfo.DESCRIPTION);
            text(dialog, JmeVersion.FULL_NAME + " \u00B7 Java " + System.getProperty("java.version"));

            Button credits = Widgets.button(Icon.HEART, "Credits", StudioStyle.CHOICE);
            credits.addClickCommands(source -> showCredits());
            Button project = Widgets.button(Icon.EXTERNAL_LINK, "Project page", StudioStyle.CHOICE);
            Widgets.buttonRow(dialog, DIALOG_WIDTH, credits, project);
            Label status = text(dialog, "");
            project.addClickCommands(source -> openInBrowser(AppInfo.REPOSITORY_URL, null, status));
        });
    }

    private void showBugReport() {
        Widgets.showDialog("Report a bug", DIALOG_WIDTH, dialog -> {
            text(dialog, "Tell us what went wrong. The report opens as a new issue on GitHub in your browser; "
                    + "nothing is sent until you submit it there.");

            heading(dialog, "Title");
            TextField title = dialog.addChild(new TextField(""));
            heading(dialog, "What happened, and what did you expect?");
            TextField details = dialog.addChild(new TextField(""));
            details.setSingleLine(false);
            details.setPreferredLineCount(4);
            heading(dialog, "Steps to make it happen again");
            TextField steps = dialog.addChild(new TextField(""));
            steps.setSingleLine(false);
            steps.setPreferredLineCount(3);

            heading(dialog, "Added automatically");
            text(dialog, systemDetails().replace("\n- ", "  \u00B7  ").replace("- ", ""));

            Button copy = Widgets.button(Icon.COPY, "Copy report", StudioStyle.CHOICE);
            Button send = Widgets.button(Icon.EXTERNAL_LINK, "Open on GitHub", StudioStyle.PRIMARY);
            Widgets.buttonRow(dialog, DIALOG_WIDTH, copy, send);
            Label status = text(dialog, "");

            copy.addClickCommands(source -> copyToClipboard(report(details.getText(), steps.getText()), status));
            send.addClickCommands(source -> {
                if (title.getText().isBlank()) {
                    status.setText("Add a short title first.");
                    return;
                }
                String body = report(details.getText(), steps.getText());
                String url = AppInfo.NEW_ISSUE_URL + "?title=" + encode(title.getText().strip())
                        + "&labels=bug&body=" + encode(body);
                openInBrowser(url, body, status);
            });
            GuiGlobals.getInstance().requestFocus(title);
        });
    }

    private String report(String details, String steps) {
        return "### What happened\n" + orNone(details) + "\n\n"
                + "### Steps to make it happen again\n" + orNone(steps) + "\n\n"
                + "### System\n" + systemDetails() + "\n";
    }

    private static String orNone(String text) {
        return text.isBlank() ? "_Not given_" : text.strip();
    }

    private String systemDetails() {
        return "- " + AppInfo.NAME + " " + AppInfo.VERSION + "\n"
                + "- " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " (" + System.getProperty("os.arch") + ")\n"
                + "- Java " + System.getProperty("java.version") + ", " + JmeVersion.FULL_NAME + "\n"
                + "- Window " + workspace.windowWidth() + " \u00D7 " + workspace.windowHeight()
                + ", quality " + workspace.quality().getDisplayName();
    }

    private static String encode(String text) {
        // URLEncoder writes spaces as "+", which GitHub would show literally in the issue.
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    // Browser and clipboard calls can block, so they run on their own thread; results return via enqueue (rule 4).
    private void openInBrowser(String url, String fallbackText, Label status) {
        status.setText("Opening your browser\u2026");
        Thread opener = new Thread(() -> {
            String message;
            try {
                Desktop.getDesktop().browse(URI.create(url));
                message = "Opened in your browser.";
            } catch (Exception e) {
                // No browser could be started (some Linux setups): copy the text so it is not lost.
                if (fallbackText != null) {
                    Toolkit.getDefaultToolkit().getSystemClipboard()
                            .setContents(new StringSelection(fallbackText), null);
                }
                message = "Could not open a browser. " + (fallbackText != null ? "The report was copied; paste it at "
                        : "Visit ") + AppInfo.REPOSITORY_URL;
            }
            String shown = message;
            workspace.getApplication().enqueue(() -> status.setText(shown));
        }, "OpenBrowser");
        opener.setDaemon(true);
        opener.start();
    }

    private void copyToClipboard(String text, Label status) {
        Thread copier = new Thread(() -> {
            String message;
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                message = "Copied. Paste it into a new issue at " + AppInfo.REPOSITORY_URL;
            } catch (Exception e) {
                message = "Could not copy: " + e.getMessage();
            }
            String shown = message;
            workspace.getApplication().enqueue(() -> status.setText(shown));
        }, "CopyReport");
        copier.setDaemon(true);
        copier.start();
    }
}
