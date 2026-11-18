package com.kitastudio;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

/** Version and project links; the version is written into kitastudio.properties by the Gradle build. */
public final class AppInfo {

    public static final String NAME = "Kita Studio";
    public static final String VERSION = readVersion();
    public static final String REPOSITORY_URL = "https://github.com/Trimedge/Kita-Studio";
    /** GitHub's page for opening a new issue (bug report) on the project. */
    public static final String NEW_ISSUE_URL = REPOSITORY_URL + "/issues/new";
    /** One line on what the program is, for the About windows. */
    public static final String DESCRIPTION =
            "A virtual photo studio: light, frame and export a shot with real photography controls.";

    /** The free and open work Kita Studio is built on, shown in the studio's and the launcher's credits. */
    public static final List<Credit> CREDITS = List.of(
            new Credit("jMonkeyEngine", "3D engine \u00B7 BSD 3-Clause"),
            new Credit("Lemur", "Interface toolkit \u00B7 BSD 3-Clause"),
            new Credit("FlatLaf", "Look of the launch and file windows \u00B7 Apache 2.0"),
            new Credit("Lucide", "Icons \u00B7 ISC"),
            new Credit("Inter", "Typeface by Rasmus Andersson \u00B7 SIL OFL 1.1"),
            new Credit("Poly Haven", "Models and backdrops \u00B7 CC0"));

    /** One credited project: its name, and what it is used for with its licence. */
    public record Credit(String name, String use) {
    }

    private AppInfo() {
    }

    private static String readVersion() {
        try (InputStream in = AppInfo.class.getResourceAsStream("/kitastudio.properties")) {
            if (in == null) {
                return "unknown";
            }
            Properties properties = new Properties();
            properties.load(in);
            return properties.getProperty("version", "unknown");
        } catch (IOException e) {
            return "unknown";
        }
    }
}
