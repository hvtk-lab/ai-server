#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

version="${VERSION:-0.0.0-ci}"
./gradlew clean test distZip --no-daemon -PusePublishedContract=true -Pversion="$version"

base="hero-ai-server-$version"
unzip -q "build/distributions/$base.zip" -d build/verified
test -s "build/verified/$base/bin/hero-ai-server.bat"
test -s "build/verified/$base/lib/$base.jar"
contract=$(sed -n 's/^contractVersion=//p' gradle.properties)
for module in common bridge dashboard; do
  test -s "build/verified/$base/lib/$module-jvm-$contract.jar"
done
