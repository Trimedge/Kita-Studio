package com.kitastudio.scene;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The scene's details (title, photographer, copyright, description) and the comments people left on it. */
public final class SceneNotes {

    /**
     * {@code authorId} says which account wrote it, such as "local:" and a random ID per installation; empty for
     * comments saved before there were IDs. {@code author} and {@code email} are only shown, never trusted.
     * {@code email} is empty when the writer set none. {@code written} is local time such as "2026-11-19T14:05",
     * kept as text so an odd value in a file still loads.
     */
    public record Comment(String authorId, String author, String email, String written, String text) {
    }

    private String title = "";
    private String photographer = "";
    private String copyright = "";
    private String description = "";
    // Oldest first.
    private final List<Comment> comments = new ArrayList<>();

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = orEmpty(title);
    }

    public String getPhotographer() {
        return photographer;
    }

    public void setPhotographer(String photographer) {
        this.photographer = orEmpty(photographer);
    }

    public String getCopyright() {
        return copyright;
    }

    public void setCopyright(String copyright) {
        this.copyright = orEmpty(copyright);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = orEmpty(description);
    }

    public List<Comment> getComments() {
        return Collections.unmodifiableList(comments);
    }

    /** Null, and nothing added, when the text is blank. */
    public Comment addComment(String authorId, String author, String email, String text, LocalDateTime when) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Comment comment = new Comment(orEmpty(authorId), orEmpty(author).strip(), orEmpty(email).strip(),
                when.truncatedTo(ChronoUnit.MINUTES).toString(), text.strip());
        comments.add(comment);
        return comment;
    }

    public void removeComment(Comment comment) {
        comments.remove(comment);
    }

    /** Replaces every comment, for opening a scene and undo. */
    public void setComments(List<Comment> replacement) {
        comments.clear();
        comments.addAll(replacement);
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }
}
