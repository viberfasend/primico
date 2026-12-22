#!/usr/bin/env bash
#
# Tests for the release scripts, against throwaway git repositories and a fake `gh`.
# Needs only bash and git; touches nothing outside a temporary directory.
#
# Usage: bash .github/scripts/test-release.sh
set -euo pipefail

scripts="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null
export GIT_AUTHOR_NAME=test GIT_AUTHOR_EMAIL=test@example.invalid
export GIT_COMMITTER_NAME=test GIT_COMMITTER_EMAIL=test@example.invalid
unset GITHUB_OUTPUT BUMP TARGETS DRY_RUN EVENT_NAME RELEASE_DATE BEFORE AFTER

failures=0
count=0
check() { # name, expected substring, actual
    count=$((count + 1))
    if [[ "$3" != *"$2"* ]]; then
        failures=$((failures + 1))
        printf 'FAIL %s\n  expected: %s\n  got: %s\n' "$1" "$2" "$3"
    fi
}
refute() { # name, unwanted substring, actual
    count=$((count + 1))
    if [[ "$3" == *"$2"* ]]; then
        failures=$((failures + 1))
        printf 'FAIL %s\n  unwanted: %s\n  got: %s\n' "$1" "$2" "$3"
    fi
}
run() { # sets $output and $status
    status=0
    output="$("$@" 2>&1)" || status=$?
}

repo() { # fresh repository with an origin, released at $1 (default 4.12.0)
    local at="${1:-4.12.0}"
    cd "$work"
    rm -rf repo origin.git
    git init -q --bare origin.git
    git init -q -b main repo
    cd repo
    git remote add origin "$work/origin.git"
    printf 'org.gradle.caching=true\ncadence.version=%s\ncadence.release.targets=android+deb\n' "$at" >gradle.properties
    printf '# Changelog\n\n## [%s] - 2026-01-01\n\n### Added\n\n- old entry\n' "$at" >CHANGELOG.md
    git add .
    git commit -q -m "chore(release): $at"
    git tag "v$at"
    git push -q origin main "v$at"
}
commit() { git commit -q --allow-empty -m "$1" ${2:+-m "$2"}; }
next() { run env "$@" bash "$scripts/next-version.sh"; }

# ── next-version.sh ────────────────────────────────────────────────────────────────────
repo
next
check 'no commits skips' 'skip=true' "$output"

commit 'fix(ui): align the row'
next
check 'fix is patch' 'version=4.12.1' "$output"
check 'patch version code' 'version_code=41201' "$output"
check 'fix section' $'### Fixed\n\n- align the row (' "$output"

commit 'feat: tag colours (#12)'
commit 'chore(deps): bump things'
next
check 'feat is minor' 'version=4.13.0' "$output"
check 'added section keeps the PR number' $'### Added\n\n- tag colours (#12) (' "$output"
refute 'chores are not listed' 'bump things' "$output"

commit 'refactor!: drop the old backup format'
next
check 'bang is major past 1.0' 'version=5.0.0' "$output"
check 'breaking comes first' $'notes<<NOTES_EOF\n### Breaking changes\n\n- drop the old backup format (' "$output"

repo
commit 'fix: rework sync' $'Body line one.\n\nBREAKING CHANGE: sign in again\nafter updating.\n\nCo-Authored-By: x <x@example.invalid>'
next
check 'footer is major' 'version=5.0.0' "$output"
check 'footer text is listed' '  sign in again after updating.' "$output"
refute 'trailer is not part of the footer' 'Co-Authored' "$output"

repo
commit 'fix: x' $'BREAKING-CHANGE: hyphenated'
next
check 'hyphenated footer is major' 'version=5.0.0' "$output"

repo
commit 'docs: explain' $'first\n\n* feat: not a subject\nthis mentions BREAKING CHANGE: mid-line'
commit 'ci: tidy'
next
check 'nothing releasable skips' 'skip=true' "$output"
next BUMP=patch
check 'a bump forces a release' 'version=4.12.1' "$output"
check 'forced release says so' 'No user-facing changes.' "$output"
next BUMP=major
check 'forced major' 'version=5.0.0' "$output"
next BUMP=huge
check 'unknown bump fails' '1' "$status"

repo 0.3.4
commit 'feat!: early change'
next
check 'breaking is minor on 0.x' 'version=0.4.0' "$output"
next BUMP=major
check '1.0.0 only by asking' 'version=1.0.0' "$output"

repo
git tag v9.0.0-rc1
commit 'perf: faster list'
next
check 'pre-release tags are ignored' 'version=4.12.1' "$output"
check 'perf is listed as changed' $'### Changed\n\n- faster list (' "$output"

repo 4.99.0
commit 'feat: one too many'
next
check 'version code overflow fails' '1' "$status"

# ── prepare-release.sh ─────────────────────────────────────────────────────────────────
repo
commit 'feat: keep the \n backslash & ampersand'
run env RELEASE_DATE=2026-12-22 TARGETS=all bash "$scripts/prepare-release.sh"
check 'prepare succeeds' '0' "$status"
check 'prepare reports the version' 'version=4.13.0' "$output"
properties="$(cat gradle.properties)"
check 'version written' 'cadence.version=4.13.0' "$properties"
check 'targets written' 'cadence.release.targets=all' "$properties"
check 'other properties kept' 'org.gradle.caching=true' "$properties"
changelog="$(cat CHANGELOG.md)"
check 'new section is on top' $'# Changelog\n\n## [4.13.0] - 2026-12-22\n\n### Added\n\n- keep the \\n backslash & ampersand (' "$changelog"
check 'old section follows' $')\n\n## [4.12.0] - 2026-01-01' "$changelog"

repo
commit 'docs: nothing'
run bash "$scripts/prepare-release.sh"
check 'nothing releasable fails' '1' "$status"
check 'and says why' 'Nothing to release' "$output"
refute 'and changes nothing' 'M' "$(git status --porcelain)"

# ── release-plan.sh ────────────────────────────────────────────────────────────────────
plan() { run env "$@" bash "$scripts/release-plan.sh"; }

repo
commit 'fix: something'
plan EVENT_NAME=push
check 'ordinary push releases nothing' 'release=false' "$output"
plan EVENT_NAME=workflow_dispatch
check 'dispatch on a released version fails' '1' "$status"
plan EVENT_NAME=workflow_dispatch DRY_RUN=true
check 'dry run builds a released version' 'release=true' "$output"

run env bash "$scripts/prepare-release.sh"
git commit -qam 'chore(release): 4.12.1 (#34)'
plan EVENT_NAME=push
check 'release commit with a PR number releases' 'release=true' "$output"
check 'plan version' 'version=4.12.1' "$output"
check 'plan version code' 'version_code=41201' "$output"
check 'recorded targets' 'targets=android+deb' "$output"
plan EVENT_NAME=workflow_dispatch TARGETS=recorded
check 'recorded keyword' 'targets=android+deb' "$output"
plan EVENT_NAME=workflow_dispatch TARGETS=all
check 'dispatch overrides targets' 'targets=all' "$output"

commit 'docs: after the release commit'
plan EVENT_NAME=push
check 'a later push does not release' 'release=false' "$output"
plan EVENT_NAME=workflow_dispatch
check 'dispatch retries an untagged version' 'release=true' "$output"

# A changelog edit on top of the release commit, both arriving in one rebase-merged push.
repo
commit 'fix: something'
before="$(git rev-parse HEAD)"
run env bash "$scripts/prepare-release.sh"
git commit -qam 'chore(release): 4.12.1'
commit 'docs(changelog): reword 4.12.1'
plan EVENT_NAME=push BEFORE="$before" AFTER="$(git rev-parse HEAD)"
check 'extra commit on top still releases' 'release=true' "$output"

# That release failed, so there is still no tag; a later push must not start it again.
before="$(git rev-parse HEAD)"
commit 'fix: unrelated'
plan EVENT_NAME=push BEFORE="$before" AFTER="$(git rev-parse HEAD)"
check 'unrelated push after a failed release' 'release=false' "$output"

zeros=0000000000000000000000000000000000000000
for unknown in "$zeros" 1111111111111111111111111111111111111111 ''; do
    plan EVENT_NAME=push BEFORE="$unknown"
    check "fallback ignores older commits (before=${unknown:0:4})" 'release=false' "$output"
    git checkout -q HEAD~2
    plan EVENT_NAME=push BEFORE="$unknown"
    check "fallback releases from the head commit (before=${unknown:0:4})" 'release=true' "$output"
    git checkout -q main
done

repo
commit 'fix: something'
before="$(git rev-parse HEAD)"
commit 'chore(release): 4.11.9'
commit 'docs: quote' 'chore(release): 4.12.0'
plan EVENT_NAME=push BEFORE="$before"
check 'another version or a body line does not count' 'release=false' "$output"

git remote set-url origin "$work/missing.git"
plan EVENT_NAME=push
check 'unreachable origin fails' '1' "$status"

# ── release-body.sh ────────────────────────────────────────────────────────────────────
body() { run env VERSION=4.12.0 GITHUB_REPOSITORY=o/r TARGETS="$1" bash "$scripts/release-body.sh" "$work/assets"; }

repo
printf '\n## [4.11.0] - 2025-12-01\n\n- older entry\n' >>CHANGELOG.md
mkdir -p "$work/assets"
touch "$work/assets/primico-release.apk" "$work/assets/primico-debug.apk"
body android
check 'body has the section' $'### Added\n\n- old entry' "$output"
refute 'body has only that section' 'older entry' "$output"
check 'permanent link' 'https://github.com/o/r/releases/latest/download/primico-release.apk' "$output"
body android+deb
check 'missing deb fails' 'missing *.deb' "$output"
touch "$work/assets/primico_4.12.0-1_amd64.deb"
body android+deb
check 'deb is linked' 'releases/download/v4.12.0/primico_4.12.0-1_amd64.deb' "$output"
body all
check 'all needs every package' 'missing *.rpm' "$output"

# ── publish-release.sh ─────────────────────────────────────────────────────────────────
mkdir -p "$work/bin"
cat >"$work/bin/gh" <<'FAKE'
#!/usr/bin/env bash
if [[ "$1 $2" == 'api --paginate' ]]; then
    printf '%s\n' "$FAKE_RELEASES"
else
    echo "gh $*" >>"$FAKE_LOG"
fi
FAKE
chmod +x "$work/bin/gh"
publish() {
    : >"$work/gh.log"
    run env PATH="$work/bin:$PATH" FAKE_LOG="$work/gh.log" FAKE_RELEASES="$1" \
        VERSION=4.12.0 GITHUB_REPOSITORY=o/r GITHUB_SHA=abc123 \
        bash "$scripts/publish-release.sh" "$work/assets" CHANGELOG.md
    log="$(cat "$work/gh.log")"
}

publish $'7 true v4.12.0\n8 false v4.11.0\n9 true v3.0.0'
check 'leftover draft is replaced' 'gh api -X DELETE repos/o/r/releases/7' "$log"
refute 'other drafts stay' 'releases/9' "$log"
check 'draft first' '--draft --target abc123' "$log"
check 'then published' 'gh release edit v4.12.0 --draft=false --latest' "$log"
publish '5 false v4.12.0'
check 'published release fails' '1' "$status"
refute 'published release is untouched' 'gh ' "$log"

printf '%d checks, %d failed\n' "$count" "$failures"
[[ "$failures" == 0 ]]
