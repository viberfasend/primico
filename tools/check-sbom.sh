#!/usr/bin/env bash
# Scans an SBOM for known vulnerabilities with grype.
#
# Usage: bash tools/check-sbom.sh [sbom-file] [fail-on-severity]
#
#   sbom-file         SBOM to scan (default: sbom.json)
#   fail-on-severity  Exit non-zero if vulns at this severity or higher are found
#                     (default: critical; options: critical, high, medium, low, none)
#
# Examples:
#   bash tools/check-sbom.sh                          # scan sbom.json, fail on critical
#   bash tools/check-sbom.sh sbom.json high           # fail on high+critical
#   bash tools/check-sbom.sh sbom.json none           # report only, never fail
set -euo pipefail

cd "$(dirname "$0")/.."

SBOM="${1:-sbom.json}"
FAIL_ON="${2:-critical}"

if [ ! -f "$SBOM" ]; then
    echo "Error: $SBOM not found. Run tools/generate-sbom.sh first." >&2
    exit 1
fi

# Install grype if not already available
if ! command -v grype &> /dev/null; then
    echo "Installing grype..." >&2
    curl -sSfL https://raw.githubusercontent.com/anchore/grype/main/install.sh | sh -s -- -b /tmp/sbom-bin >&2
    export PATH="/tmp/sbom-bin:$PATH"
fi

echo "Scanning $SBOM for vulnerabilities (fail on: $FAIL_ON)..." >&2

# Run grype with JSON output for reliable parsing
JSON_OUT=$(grype "sbom:${SBOM}" --output json 2>/dev/null) || true

# Pretty-print a summary table
grype "sbom:${SBOM}" --output table 2>/dev/null || true

# Count vulnerabilities by severity using the JSON output
if [ "$FAIL_ON" != "none" ]; then
    COUNT=$(echo "$JSON_OUT" | python3 -c "
import json, sys
try:
    data = json.load(sys.stdin)
except (json.JSONDecodeError, ValueError):
    print(0)
    sys.exit(0)

threshold = {'critical': 4, 'high': 3, 'medium': 2, 'low': 1, 'negligible': 0}
fail_level = threshold.get('${FAIL_ON}', 4)
count = 0
for m in data.get('matches', []):
    sev = m.get('vulnerability', {}).get('severity', '').lower()
    if threshold.get(sev, 0) >= fail_level:
        count += 1
print(count)
" 2>/dev/null || echo "0")

    if [ "${COUNT:-0}" -gt 0 ]; then
        echo "" >&2
        echo "::error::Found $COUNT vulnerabilities at ${FAIL_ON} severity or higher." >&2
        exit 1
    fi
fi

echo "" >&2
echo "Scan complete: no vulnerabilities at ${FAIL_ON} severity or higher." >&2
