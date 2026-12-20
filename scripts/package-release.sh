#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

case "$(uname -s)" in
  Darwin)
    case "$(uname -m)" in
      arm64) platform=macos-arm64 ;;
      x86_64) platform=macos-x64 ;;
      *) exit 1 ;;
    esac
    ;;
  Linux) platform=linux-x64 ;;
  MINGW*|MSYS*) platform=windows-x64 ;;
  *) printf 'Unsupported platform: %s\n' "$(uname -s)" >&2; exit 1 ;;
esac

mvn -B clean verify org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies \
  -DincludeScope=runtime -DoutputDirectory=target/jpackage-input

input=target/jpackage-input
image=target/jpackage
jars=(target/alone-in-the-dark-*.jar)
cp "${jars[0]}" "$input/"
cp -R src/main/resources "$input/"
printf 'arguments=server\n' > target/server-launcher.properties

jpackage --type app-image --name Scrimmage --input "$input" --dest "$image" \
  --main-jar "${jars[0]##*/}" --main-class client.main.ScrimmageLauncher \
  --java-options '-Dscrimmage.resources=$APPDIR/resources' \
  --add-launcher ScrimmageServer=target/server-launcher.properties

case "$platform" in
  macos-*) ditto -c -k --sequesterRsrc --keepParent "$image/Scrimmage.app" "target/Scrimmage-$platform.zip" ;;
  linux-*) tar -czf "target/Scrimmage-$platform.tar.gz" -C "$image" Scrimmage ;;
  windows-*) powershell.exe -NoProfile -NonInteractive -Command \
    "Compress-Archive -LiteralPath '$image/Scrimmage' -DestinationPath 'target/Scrimmage-$platform.zip'" ;;
esac
