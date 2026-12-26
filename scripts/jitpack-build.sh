#!/usr/bin/env bash
set -euo pipefail

: "${GROUP:?JitPack Maven group is missing}"
: "${ARTIFACT:?JitPack repository name is missing}"
: "${VERSION:?JitPack version is missing}"

jdk_dir=$(mktemp -d)
trap 'rm -rf -- "$jdk_dir"' EXIT
curl -fsSL --retry 3 https://api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse \
    -o "$jdk_dir/jdk.tar.gz"
tar -xzf "$jdk_dir/jdk.tar.gz" -C "$jdk_dir" --strip-components=1
export JAVA_HOME="$jdk_dir"
export PATH="$JAVA_HOME/bin:$PATH"

bash scripts/install-android-sdk.sh
bash ./gradlew --no-daemon publishToMavenLocal "-Pgroup=$GROUP.$ARTIFACT" "-Pversion=$VERSION"
