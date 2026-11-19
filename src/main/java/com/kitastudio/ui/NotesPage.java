package com.kitastudio.ui;

import com.kitastudio.scene.SceneNotes;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.core.VersionedReference;
import com.simsilica.lemur.text.DocumentModel;

/** The Notes tab: the scene's title, photographer, copyright and description, kept in {@link SceneNotes}. */
final class NotesPage {

    private final Workspace workspace;
    private final Container page = new Container();
    private final TextField title;
    private final TextField photographer;
    private final TextField copyright;
    private final TextField description;
    private final VersionedReference<DocumentModel> titleEdits;
    private final VersionedReference<DocumentModel> photographerEdits;
    private final VersionedReference<DocumentModel> copyrightEdits;
    private final VersionedReference<DocumentModel> descriptionEdits;

    NotesPage(Workspace workspace) {
        this.workspace = workspace;
        Container details = Widgets.card(page, "Details");
        title = field(details, "Title", 1);
        photographer = field(details, "Photographer", 1);
        copyright = field(details, "Copyright", 1);
        description = field(details, "Description", 4);
        titleEdits = title.getDocumentModel().createReference();
        photographerEdits = photographer.getDocumentModel().createReference();
        copyrightEdits = copyright.getDocumentModel().createReference();
        descriptionEdits = description.getDocumentModel().createReference();
        Widgets.hint(details, "Saved in the scene file. To put them in an exported picture, turn on Details in the file.");
        refresh();
    }

    Container page() {
        return page;
    }

    /** A named text box as wide as a card; {@code lines} above 1 allows line breaks. */
    static TextField field(Container card, String name, int lines) {
        Label label = card.addChild(new Label(name, StudioStyle.SCRUBBER_NAME));
        label.setInsets(new Insets3f(8, 0, 2, 0));
        TextField field = card.addChild(new TextField(""));
        if (lines > 1) {
            field.setSingleLine(false);
            field.setPreferredLineCount(lines);
        }
        // Fixed, so long text scrolls inside the field instead of widening the dock.
        field.setPreferredWidth(Widgets.CARD_TEXT_WIDTH);
        return field;
    }

    /** Shows the scene's details again, after opening a scene or undo. */
    void refresh() {
        show(title, titleEdits, workspace.notes.getTitle());
        show(photographer, photographerEdits, workspace.notes.getPhotographer());
        show(copyright, copyrightEdits, workspace.notes.getCopyright());
        show(description, descriptionEdits, workspace.notes.getDescription());
    }

    // Only when different, so the cursor stays put while typing; the change it causes is not read back as an edit.
    private static void show(TextField field, VersionedReference<DocumentModel> edits, String text) {
        if (!field.getText().equals(text)) {
            field.setText(text);
        }
        edits.update();
    }

    /** Call every frame; undo picks the typing up after a pause, like any other edit. */
    void update() {
        if (titleEdits.update()) {
            workspace.notes.setTitle(title.getText());
        }
        if (photographerEdits.update()) {
            workspace.notes.setPhotographer(photographer.getText());
        }
        if (copyrightEdits.update()) {
            workspace.notes.setCopyright(copyright.getText());
        }
        if (descriptionEdits.update()) {
            workspace.notes.setDescription(description.getText());
        }
    }
}
