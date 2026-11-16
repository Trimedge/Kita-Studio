plugins {
    java
    application
}

group = "com.kitastudio"
version = "1.0-SNAPSHOT"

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
    // The engine's settings dialog lives in its own module since jME 3.7.
    implementation("org.jmonkeyengine:jme3-awt-dialogs:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-lwjgl3:$jmeVersion")
    // Shadow filters for the floor and lights.
    implementation("org.jmonkeyengine:jme3-effects:$jmeVersion")
    // glTF / GLB and OBJ loaders.
    implementation("org.jmonkeyengine:jme3-plugins:$jmeVersion")
    // Studio interface drawn inside the 3D window.
    implementation("com.simsilica:lemur:1.16.0")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.kitastudio.Main"
}

tasks.test {
    useJUnitPlatform()
}
