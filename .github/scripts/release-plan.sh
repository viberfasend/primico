#!/usr/bin/env bash
#
# Decides whether this run of release.yml releases anything, and what.
#
# It releases when the tag for the committed version does not exist yet AND the push brought that
# version's release commit (`chore(release): X.Y.Z`) or the run was dispatched by hand. Any commit
# of the push counts: after "Rebase and merge" a changelog edit may sit on top of the release
# commit. A dry run publishes nothing, so it builds whatever is checked out.
#
# Environment:
#   EVENT_NAME   push or workflow_dispatch
#   BEFORE       the commit main pointed at before the push; all zeros, empty or unknown means
#                only the head commit is looked at
#   AFTER        the pushed head commit (default HEAD)
#   TARGETS      android+deb, android, deb, all — empty or `recorded` uses gradle.properties
#   DRY_RUN      true to build without publishing
#
# Outputs (to $GITHUB_OUTPUT when set, otherwise stdout):
#   release, version, tag, version_code, targets
set -euo pipefail

die() {
    echo "::error::$1" >&2
    exit 1
}
property() { sed -n "s/^$1=//p" gradle.properties | tr -d '\r' | head -n1; }
out() { echo "$1" >>"${GITHUB_OUTPUT:-/dev/stdout}"; }

version="$(property 'cadence\.version')"
[[ "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9]?[0-9])\.(0|[1-9]?[0-9])$ ]] ||
    die "cadence.version in gradle.properties must be X.Y.Z, got '${version}'."
IFS=. read -r major minor patch <<<"$version"
tag="v${version}"

targets="${TARGETS:-}"
if [[ -z "$targets" || "$targets" == recorded ]]; then
    targets="$(property 'cadence\.release\.targets')"
fi
case "$targets" in
    android+deb | android | deb | all) ;;
    *) die "release targets must be android+deb, android, deb or all, got '${targets}'." ;;
esac

# --exit-code is 2 for "no such ref"; anything else non-zero means we could not ask, and
# guessing there could release a version twice.
status=0
git ls-remote --exit-code --tags origin "refs/tags/${tag}" >/dev/null || status=$?
[[ "$status" == 0 || "$status" == 2 ]] || die "could not ask origin whether ${tag} exists."

release=false
reason=''
after="${AFTER:-HEAD}"
before="${BEFORE:-}"
if [[ -n "${before//0/}" ]] && git cat-file -e "${before}^{commit}" 2>/dev/null; then
    subjects="$(git log --format=%s "${before}..${after}")"
else
    subjects="$(git log -1 --format=%s "$after")"
fi
# This version only, so that a push cannot re-run a release that failed earlier.
release_commit="^chore\(release\): ${version//./\\.}( \(#[0-9]+\))?\$"
if [[ "${DRY_RUN:-}" == true ]]; then
    release=true
elif [[ "$status" == 0 ]]; then
    reason="${tag} is already released."
elif [[ "${EVENT_NAME:-}" == workflow_dispatch ]] || grep -qE "$release_commit" <<<"$subjects"; then
    release=true
else
    reason="This push has no release commit for ${version}."
fi

if [[ "$release" == true ]]; then
    grep -qF "## [${version}]" CHANGELOG.md || die "CHANGELOG.md has no section for ${version}."
elif [[ "${EVENT_NAME:-}" == workflow_dispatch ]]; then
    # Somebody asked for a release, so say why there is none instead of passing quietly.
    die "Nothing to release: ${reason}"
else
    echo "Nothing to release: ${reason}" >&2
fi

out "release=${release}"
out "version=${version}"
out "tag=${tag}"
out "version_code=$((major * 10000 + minor * 100 + patch))"
out "targets=${targets}"
