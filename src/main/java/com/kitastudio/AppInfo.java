package com.kitastudio;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Version and project links; the version is written into kitastudio.properties by the Gradle build. */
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
