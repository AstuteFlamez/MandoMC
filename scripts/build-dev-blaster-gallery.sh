#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/java-env.sh"
cd "$MANDOMC_ROOT"
runtime="${1:-server/runtime}"
out=".local/dev-blaster-gallery"
mkdir -p "$out/classes"
export MAVEN_USER_HOME="$MANDOMC_ROOT/.local/maven"
./mvnw -o --batch-mode --no-transfer-progress "-Dmaven.repo.local=$MANDOMC_ROOT/.local/maven-repository" -pl plugin \
  org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath "-Dmdep.outputFile=$MANDOMC_ROOT/$out/classpath"
"$JAVA_HOME/bin/javac" --release 25 -proc:none -cp "$runtime/plugins/*:$(cat "$out/classpath")" \
  -d "$out/classes" scripts/dev-gallery/DevBlasterGallery.java
"$JAVA_HOME/bin/jar" --create --file "$out/DevBlasterGallery.jar" -C "$out/classes" . -C scripts/dev-gallery plugin.yml
