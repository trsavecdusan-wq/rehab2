#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/fg-test-libs
json=build/fg-test-libs/json.jar
path=org/json/json/20240303/json-20240303.jar
if [ ! -f "$json" ]; then
  curl -fsSL --max-time 40 "https://repo.maven.apache.org/maven2/$path" -o "$json" ||
    curl -fsSL --max-time 40 "https://maven-central.storage-download.googleapis.com/maven2/$path" -o "$json"
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $json" | sha256sum --check
