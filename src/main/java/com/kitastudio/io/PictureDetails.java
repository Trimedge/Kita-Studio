package com.kitastudio.io;

/** Text stored inside an exported picture: the scene's details from the Notes tab and the shot's settings. Blank parts are left out. */
public record PictureDetails(String title, String author, String copyright, String description, String shot) {
}
