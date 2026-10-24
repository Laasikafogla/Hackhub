#!/bin/bash
set -e

# Detect JAVA_HOME if not already set
if [ -z "$JAVA_HOME" ]; then
    if [ -d "/opt/homebrew/opt/openjdk" ]; then
        export JAVA_HOME="/opt/homebrew/opt/openjdk"
    elif [ -d "/usr/local/opt/openjdk" ]; then
        export JAVA_HOME="/usr/local/opt/openjdk"
    elif [ -x /usr/libexec/java_home ]; then
        export JAVA_HOME="$(/usr/libexec/java_home 2>/dev/null || true)"
    fi
fi

if [ -n "$JAVA_HOME" ]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi

# Ensure Maven is on PATH
if ! command -v mvn >/dev/null 2>&1; then
    if [ -x "/opt/homebrew/bin/mvn" ]; then
        export PATH="/opt/homebrew/bin:$PATH"
    elif [ -x "/usr/local/bin/mvn" ]; then
        export PATH="/usr/local/bin:$PATH"
    fi
fi

# Ensure data directory exists
mkdir -p data

echo "=================================================="
echo " Starting HackHub..."
echo " Java:   $(java -version 2>&1 | head -n 1)"
echo " Maven:  $(mvn -version 2>&1 | head -n 1)"
echo " Profile: ${1:-demo}"
echo " Local URL: http://localhost:8080"
echo "=================================================="

PROFILE="${1:-demo}"
mvn spring-boot:run -Dspring-boot.run.profiles="$PROFILE"
