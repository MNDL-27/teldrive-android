#!/bin/sh
#
# Gradle start up script for UNIX
#

APP_NAME="Gradle"
APP_BASE_NAME=$(basename $0)
DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

# Determine the app home dir
DIRNAME=$(dirname "$0")

# OS-specific
case `uname` in
    Darwin*)
        cygwin=false
        ;;
    MINGW*)
        cygwin=true
        ;;
    CYGWIN*)
        cygwin=true
        ;;
    *)
        cygwin=false
        ;;
esac

# Determine the location of the Gradle distribution
GRADLE_Wrapper_DIR=$(cd "$(dirname "$0")/gradle/wrapper" >/dev/null 2>&1 && pwd)

# Find the java executable
if [ -n "$JAVA_HOME" ] ; then
    JAVACMD="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1 ; then
    JAVACMD="java"
else
    echo "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH." >&2
    exit 1
fi

exec "$JAVACMD" \
    $DEFAULT_JVM_OPTS \
    -Dorg.gradle.appname="$APP_BASE_NAME" \
    -classpath "$GRADLE_Wrapper_DIR/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
