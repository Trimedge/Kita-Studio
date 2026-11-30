plugins {
    java
    application
}

group = "com.kitastudio"
// Shown in the studio's About window. Release builds pass the tag's number (./gradlew -PappVersion=0.2.0);
// otherwise it is the prototype release (see docs/product-spec.md).
version = providers.gradleProperty("appVersion").getOrElse("0.1.0")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Stay on 3.9.0-stable; 3.10 is still in beta.
val jmeVersion = "3.9.0-stable"

dependencies {
    implementation("org.jmonkeyengine:jme3-core:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-desktop:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-lwjgl3:$jmeVersion")
    // Shadow filters for the floor and lights.
    implementation("org.jmonkeyengine:jme3-effects:$jmeVersion")
    // glTF / GLB and OBJ loaders.
    implementation("org.jmonkeyengine:jme3-plugins:$jmeVersion")
    // jME's JSON reader (already shipped with jme3-plugins); used to open saved scenes.
    implementation("org.jmonkeyengine:jme3-plugins-json:$jmeVersion")
    // Studio interface drawn inside the 3D window.
    implementation("com.simsilica:lemur:1.16.0")
    // A modern look for the Swing windows (launch window, file dialogs): flat, rounded, our accent colour.
    implementation("com.formdev:flatlaf:3.8")
    // Linux system tray over D-Bus (StatusNotifierItem): AWT's tray gets no clicks on KDE Plasma.
    implementation("com.github.hypfvieh:dbus-java-core:5.2.2")
    implementation("com.github.hypfvieh:dbus-java-transport-native-unixsocket:5.2.2")
    // dbus-java logs through SLF4J; this sends it to java.util.logging, like the rest of the program.
    runtimeOnly("org.slf4j:slf4j-jdk14:2.0.17")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.kitastudio.Main"
    // Names the start scripts and the download (KitaStudio-0.1.0.zip).
    applicationName = "KitaStudio"
}

tasks.test {
    useJUnitPlatform()
}

// Writes the version above into kitastudio.properties, so the program can show it.
tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("kitastudio.properties") {
        expand("version" to project.version)
    }
}
