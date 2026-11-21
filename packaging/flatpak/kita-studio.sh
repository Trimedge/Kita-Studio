#!/bin/sh
# Starts Kita Studio with the Java bundled in the Flatpak (/app/jre), through Gradle's own start script.
export JAVA_HOME=/app/jre
exec /app/kita-studio/bin/KitaStudio "$@"
