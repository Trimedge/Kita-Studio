package com.kitastudio;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Facts about the program itself: its version and where the project lives online.
 * The version comes from build.gradle.kts, which Gradle writes into kitastudio.properties when it builds.
 */
public final class AppInfo {

    public static final String NAME = "Kita Studio";
    public static final String VERSION = readVersion();
    public static final String REPOSITORY_URL = "https://github.com/Trimedge/Kita-Studio";
    /** GitHub's page for opening a new issue (bug report) on the project. */
    public static final String NEW_ISSUE_URL = REPOSITORY_URL + "/issues/new";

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
