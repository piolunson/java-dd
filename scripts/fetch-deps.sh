#!/usr/bin/env bash
# Downloads the jars the engine is compiled and dexed against.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEPS="${DEPS:-$ROOT/deps}"
CENTRAL="https://repo1.maven.org/maven2"
JITPACK="https://jitpack.io"
mkdir -p "$DEPS"
cd "$DEPS"

get() {
  local url="$1" file="$2"
  if [ -s "$file" ]; then
    return
  fi
  echo "  fetching $file"
  curl -fsSL -o "$file" "$url"
}

# ASM 9.1 - the deobfuscator pins this version
get "$CENTRAL/org/ow2/asm/asm/9.1/asm-9.1.jar" asm-9.1.jar
get "$CENTRAL/org/ow2/asm/asm-tree/9.1/asm-tree-9.1.jar" asm-tree-9.1.jar
get "$CENTRAL/org/ow2/asm/asm-commons/9.1/asm-commons-9.1.jar" asm-commons-9.1.jar
get "$CENTRAL/org/ow2/asm/asm-util/9.1/asm-util-9.1.jar" asm-util-9.1.jar
get "$CENTRAL/org/ow2/asm/asm-analysis/9.1/asm-analysis-9.1.jar" asm-analysis-9.1.jar

# engine dependencies (same versions as the upstream pom)
get "$CENTRAL/com/google/guava/guava/19.0/guava-19.0.jar" guava-19.0.jar
get "$CENTRAL/commons-io/commons-io/2.5/commons-io-2.5.jar" commons-io-2.5.jar
get "$CENTRAL/commons-cli/commons-cli/1.3.1/commons-cli-1.3.1.jar" commons-cli-1.3.1.jar
get "$CENTRAL/com/google/code/gson/gson/2.6.2/gson-2.6.2.jar" gson-2.6.2.jar
get "$CENTRAL/com/fasterxml/jackson/core/jackson-core/2.9.1/jackson-core-2.9.1.jar" jackson-core-2.9.1.jar
get "$CENTRAL/com/fasterxml/jackson/core/jackson-databind/2.9.1/jackson-databind-2.9.1.jar" jackson-databind-2.9.1.jar
get "$CENTRAL/com/fasterxml/jackson/core/jackson-annotations/2.9.0/jackson-annotations-2.9.0.jar" jackson-annotations-2.9.0.jar
get "$CENTRAL/com/fasterxml/jackson/dataformat/jackson-dataformat-yaml/2.9.1/jackson-dataformat-yaml-2.9.1.jar" jackson-dataformat-yaml-2.9.1.jar
get "$CENTRAL/org/yaml/snakeyaml/1.18/snakeyaml-1.18.jar" snakeyaml-1.18.jar
get "$CENTRAL/org/slf4j/slf4j-api/1.8.0-alpha2/slf4j-api-1.8.0-alpha2.jar" slf4j-api-1.8.0-alpha2.jar
get "$CENTRAL/org/slf4j/slf4j-simple/1.8.0-alpha2/slf4j-simple-1.8.0-alpha2.jar" slf4j-simple-1.8.0-alpha2.jar
get "$CENTRAL/javax/xml/bind/jaxb-api/2.3.0/jaxb-api-2.3.0.jar" jaxb-api-2.3.0.jar
get "$CENTRAL/org/jooq/jool/0.9.9/jool-0.9.9.jar" jool-0.9.9.jar

# used by javavm (its own runtime libraries)
get "$CENTRAL/org/apache/commons/commons-lang3/3.5/commons-lang3-3.5.jar" commons-lang3-3.5.jar
get "$CENTRAL/com/jcraft/jzlib/1.1.3/jzlib-1.1.3.jar" jzlib-1.1.3.jar

# class-file reader used to repair classes ASM refuses
get "$JITPACK/com/github/Col-E/CAFED00D/1.3.0/CAFED00D-1.3.0.jar" CAFED00D-1.3.0.jar

# the small JVM emulator the string-decryption transformers execute code in
get "$JITPACK/com/github/java-deobfuscator/javavm/master-SNAPSHOT/javavm-master-SNAPSHOT.jar" javavm.jar
