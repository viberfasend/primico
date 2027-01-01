#!/usr/bin/env bash
# Generates sbom.json (CycloneDX 1.5) at the repo root by resolving every
# module's runtime and compile classpaths through Gradle.
#
# Usage: bash tools/generate-sbom.sh
set -euo pipefail

cd "$(dirname "$0")/.."

./gradlew --init-script tools/sbom-init.gradle generateSbom mergeSbom --quiet

echo "sbom.json updated."
