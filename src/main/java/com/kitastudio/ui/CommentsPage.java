package com.kitastudio.ui;

import com.kitastudio.scene.SceneNotes;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** The Comments tab: signed, dated comments on the scene, kept in {@link SceneNotes}. */
final class CommentsPage {

    private static final DateTimeFormatter SHOWN_DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private final Workspace workspace;
    private final Container page = new Container();
    private final TextField comment;
    private final Container commentList;
    // What the list shows, so it is only rebuilt when the comments really changed.
    private List<SceneNotes.Comment> shownComments;

    CommentsPage(Workspace workspace) {
        this.workspace = workspace;
        Container write = Widgets.card(page, "New comment");
        // The account is set in the launcher, before the studio opens, so it cannot change while this page exists.
        String email = workspace.accountEmail();
        Widgets.hint(write, "Commenting as " + workspace.accountName() + (email.isEmpty() ? "" : " (" + email + ")")
                + ". Change this in the launcher's Settings.");
        comment = NotesPage.field(write, "Comment", 3);
        Button add = write.addChild(Widgets.button(Icon.SEND, "Add comment", StudioStyle.CHOICE));
        add.addClickCommands(source -> addComment());
        Widgets.hint(write, "Comments are saved in the scene file. They aren't added to exported pictures.");
        Container list = Widgets.card(page, "Comments");
        commentList = list.addChild(new Container());
        refresh();
    }

    Container page() {
        return page;
    }

    /** Shows the scene's comments again, after opening a scene or undo. */
    void refresh() {
        if (!workspace.notes.getComments().equals(shownComments)) {
            showComments();
        }
    }

    private void addComment() {
        if (workspace.notes.addComment(workspace.accountName(), workspace.accountEmail(), comment.getText(),
                LocalDateTime.now()) == null) {
            workspace.status("Type a comment first");
            return;
        }
        comment.setText("");
        showComments();
        workspace.noteActivity();
    }

    // Newest first.
    private void showComments() {
        List<SceneNotes.Comment> comments = workspace.notes.getComments();
        shownComments = List.copyOf(comments);
        commentList.clearChildren();
        if (comments.isEmpty()) {
            Widgets.hint(commentList, "No comments yet");
            return;
        }
        for (int i = comments.size() - 1; i >= 0; i--) {
            SceneNotes.Comment each = comments.get(i);
            Container header = commentList.addChild(Widgets.row());
            header.setInsets(new Insets3f(i == comments.size() - 1 ? 0 : 10, 0, 0, 0));
            String who = each.author().isEmpty() ? "Someone" : each.author();
            Label byline = header.addChild(new Label(who + "  \u00B7  " + shownDate(each.written()),
                    StudioStyle.SCRUBBER_NAME));
            Widgets.shorten(byline, Widgets.CARD_TEXT_WIDTH - 30f);
            Button remove = header.addChild(Widgets.iconButton(Icon.TRASH));
            remove.addClickCommands(source -> {
                workspace.notes.removeComment(each);
                showComments();
                workspace.noteActivity();
            });
            if (!each.email().isEmpty()) {
                Label email = commentList.addChild(new Label(each.email(), StudioStyle.HINT));
                Widgets.shorten(email, Widgets.CARD_TEXT_WIDTH);
            }
            Label text = commentList.addChild(new Label(each.text()));
            Widgets.wrap(text, Widgets.CARD_TEXT_WIDTH);
        }
    }

    private static String shownDate(String written) {
        try {
            return LocalDateTime.parse(written).format(SHOWN_DATE);
        } catch (DateTimeParseException e) {
            return written;
        }
    }
}
