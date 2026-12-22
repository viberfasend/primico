#!/usr/bin/env bash
#
# Writes the next release into the working tree: the version and the targets into
# gradle.properties, and a new section into CHANGELOG.md. release-pr.yml commits the result.
# It commits and pushes nothing itself, so it is safe to try locally (`git restore` undoes it).
#
# Environment:
#   BUMP           auto (default), patch, minor or major — see next-version.sh
#   TARGETS        android+deb (default), android, deb or all: what the release builds
#   RELEASE_DATE   YYYY-MM-DD, default today (UTC)
#
# Outputs version= (to $GITHUB_OUTPUT when set, otherwise stdout).
set -euo pipefail

die() {
    echo "::error::$1" >&2
    exit 1
}

scripts="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
targets="${TARGETS:-android+deb}"
case "$targets" in
    android+deb | android | deb | all) ;;
    *) die "TARGETS must be android+deb, android, deb or all, got '${targets}'." ;;
esac

[[ -f CHANGELOG.md ]] || die "CHANGELOG.md is missing."
for key in 'cadence\.version' 'cadence\.release\.targets'; do
    grep -q "^${key}=" gradle.properties || die "gradle.properties has no line for ${key//\\/}."
done

derived="$(env -u GITHUB_OUTPUT bash "$scripts/next-version.sh")"
if grep -qx 'skip=true' <<<"$derived"; then
    die "Nothing to release: no feat, fix, perf or breaking change since the last tag. With unreleased commits you can still release by choosing a bump."
fi
version="$(sed -n 's/^version=//p' <<<"$derived" | head -n1)"
notes="$(sed -n '/^notes<<NOTES_EOF$/,/^NOTES_EOF$/p' <<<"$derived" | sed '1d;$d')"

if grep -qF "## [${version}]" CHANGELOG.md; then
    die "CHANGELOG.md already has a section for ${version}."
fi

sed -e "s/^cadence\.version=.*/cadence.version=${version}/" \
    -e "s/^cadence\.release\.targets=.*/cadence.release.targets=${targets}/" \
    gradle.properties >gradle.properties.tmp
mv gradle.properties.tmp gradle.properties

# Newest first: the new section goes above the first existing one. It travels through the
# environment because `awk -v` would rewrite any backslash in a commit subject.
SECTION="## [${version}] - ${RELEASE_DATE:-$(date -u +%F)}

${notes}" awk '
    !done && /^## \[/ { print ENVIRON["SECTION"] "\n"; done = 1 }
    { print }
    END { if (!done) print "\n" ENVIRON["SECTION"] }
' CHANGELOG.md >CHANGELOG.md.tmp
mv CHANGELOG.md.tmp CHANGELOG.md

echo "version=${version}" >>"${GITHUB_OUTPUT:-/dev/stdout}"
