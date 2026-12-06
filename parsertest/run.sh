#!/bin/sh
# VoiceCommandParser.kt 를 그대로 컴파일해 자연어 발화를 점검합니다. (Gradle 빌드와 별개)
# PreferredMapApp 은 GilannaeStore.kt 에서 그대로 떼어 내 함께 컴파일합니다. (Android 의존 없음)
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAVA_HOME=/workspace/tools/jdk-17.0.21.1+2
CACHE=/workspace/.gradle-home/caches/modules-2/files-2.1
KOTLIN_VERSION=2.1.10
KC=$(find "$CACHE/org.jetbrains.kotlin/kotlin-compiler-embeddable/$KOTLIN_VERSION" -name '*.jar' | head -1)
STDLIB=$(find "$CACHE/org.jetbrains.kotlin/kotlin-stdlib/$KOTLIN_VERSION" -name '*.jar' | head -1)
COROUTINES=$(find "$CACHE/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.7.3" -name '*.jar' | head -1)
TROVE=$(find "$CACHE/org.jetbrains.intellij.deps/trove4j" -name "*.jar" | head -1)
ANNOT=$(find "$CACHE/org.jetbrains/annotations/23.0.0" -name "*.jar" | head -1)
OUT="$ROOT/parsertest/build"
rm -rf "$OUT"; mkdir -p "$OUT"
{ echo "package com.gilannae.app"; sed -n "/^enum class PreferredMapApp/,/^}/p" "$ROOT/app/src/main/java/com/gilannae/app/GilannaeStore.kt"; } > "$OUT/PreferredMapApp.kt"
"$JAVA_HOME/bin/java" -cp "$KC:$STDLIB:$COROUTINES:$TROVE:$ANNOT" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -classpath "$STDLIB" -d "$OUT" \
  "$ROOT/app/src/main/java/com/gilannae/app/VoiceCommandParser.kt" \
  "$OUT/PreferredMapApp.kt" \
  "$ROOT/parsertest/ParserCheck.kt"
"$JAVA_HOME/bin/java" -cp "$OUT:$STDLIB" ParserCheckKt
