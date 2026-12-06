#!/bin/sh
#
# Gradle startup script for POSIX generated for Storage Explorer Ultimate.
# The wrapper JAR is bootstrapped from the official Gradle v8.9.0 source
# if it is not already present. After the first run, it is cached in place.
#
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P) || exit 1
WRAPPER_DIR="$APP_HOME/gradle/wrapper"
WRAPPER_JAR="$WRAPPER_DIR/gradle-wrapper.jar"
WRAPPER_URL="https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar"

if [ ! -f "$WRAPPER_JAR" ]; then
    mkdir -p "$WRAPPER_DIR" || exit 1
    echo "Gradle wrapper JAR missing; downloading official Gradle 8.9 wrapper..."
    if command -v curl >/dev/null 2>&1; then
        curl -fL --retry 3 "$WRAPPER_URL" -o "$WRAPPER_JAR" || exit 1
    elif command -v wget >/dev/null 2>&1; then
        wget -O "$WRAPPER_JAR" "$WRAPPER_URL" || exit 1
    else
        echo "ERROR: curl or wget is required to download gradle-wrapper.jar." >&2
        exit 1
    fi
fi

exec java ${JAVA_OPTS:-} ${GRADLE_OPTS:-} \
    -Dorg.gradle.appname=gradlew \
    -classpath "$WRAPPER_JAR" \
    org.gradle.wrapper.GradleWrapperMain "$@"
