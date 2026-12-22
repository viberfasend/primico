#!/usr/bin/env bash
#
# Derives the next semantic version from the Conventional Commits made since the last vX.Y.Z tag,
# and renders the CHANGELOG.md text that goes with it. prepare-release.sh writes both into the
# Release PR; android.yml and desktop.yml use the version to label a preview build.
#
# Bump rules, highest wins:
#   major — a `!` before the colon (`feat!:`, `fix(ui)!:`) or a `BREAKING CHANGE:` footer
#           (on 0.x this is a minor bump: 1.0.0 is only ever reached by asking for `major`)
#   minor — any `feat:`
#   patch — any `fix:` or `perf:`
#
# Anything else is not user-facing and releases nothing by itself. BUMP=patch|minor|major
# overrides the rules (BUMP=auto, or unset, applies them).
#
# Outputs (to $GITHUB_OUTPUT when set, otherwise stdout, so this is runnable locally):
#   skip, version, tag, version_code, bump, previous_tag, notes
#
# Runs on the macOS runner too, so it has to stay within bash 3.2.
set -euo pipefail

requested="${BUMP:-auto}"
case "$requested" in
    auto | patch | minor | major) ;;
    *)
        echo "BUMP must be auto, patch, minor or major, got '${requested}'." >&2
        exit 1
        ;;
esac

previous_tag="$(git tag --list 'v[0-9]*' --sort=-v:refname |
    grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -n1 || true)"
range="${previous_tag:+${previous_tag}..}HEAD"

skip() {
    echo "$1" >&2
    {
        echo "skip=true"
        echo "previous_tag=${previous_tag}"
    } >>"${GITHUB_OUTPUT:-/dev/stdout}"
    exit 0
}

commits="$(git log --format=%H "$range")"
if [[ -z "$commits" ]]; then
    skip "No commits since ${previous_tag} — nothing to release."
fi

# ── Read the commits ───────────────────────────────────────────────────────────────────
header='^([a-zA-Z]+)(\([^)]*\))?(!)?:[[:space:]]*(.*)$'
footer='^BREAKING[ -]CHANGE:'
breaking='' added='' changed='' fixed=''
while read -r commit; do
    subject="$(git log -1 --format=%s "$commit")"
    body="$(git log -1 --format=%b "$commit")"
    sha="$(git log -1 --format=%h "$commit")"

    type='' bang='' text="$subject"
    if [[ "$subject" =~ $header ]]; then
        type="$(tr '[:upper:]' '[:lower:]' <<<"${BASH_REMATCH[1]}")"
        bang="${BASH_REMATCH[3]}"
        text="${BASH_REMATCH[4]}"
    fi
    line="- ${text} (${sha})"

    if [[ -n "$bang" ]] || grep -qE "$footer" <<<"$body"; then
        breaking+="${line}"$'\n'
        # What the footer says is what somebody upgrading needs, so it goes under the entry.
        detail="$(awk -v start="$footer" '
            $0 ~ start { on = 1; sub(start "[[:space:]]*", "") }
            on && (/^[[:space:]]*$/ || /^[A-Za-z-]+: / || /^\* /) { exit }
            on { printf "%s%s", sep, $0; sep = " " }
        ' <<<"$body")"
        if [[ -n "$detail" ]]; then breaking+="  ${detail}"$'\n'; fi
        continue
    fi
    case "$type" in
        feat) added+="${line}"$'\n' ;;
        perf) changed+="${line}"$'\n' ;;
        fix) fixed+="${line}"$'\n' ;;
    esac
done <<<"$commits"

# ── The version ────────────────────────────────────────────────────────────────────────
IFS=. read -r major minor patch <<<"${previous_tag:-v0.0.0}"
major="${major#v}"

bump="$requested"
if [[ "$bump" == auto ]]; then
    if [[ -n "$breaking" ]]; then
        bump=major
        if [[ "$major" == 0 ]]; then bump=minor; fi
    elif [[ -n "$added" ]]; then
        bump=minor
    elif [[ -n "$changed$fixed" ]]; then
        bump="patch"
    else
        skip "No feat, fix, perf or breaking change since ${previous_tag:-the first commit} — nothing to release."
    fi
fi

case "$bump" in
    major) major=$((major + 1)) minor=0 patch=0 ;;
    minor) minor=$((minor + 1)) patch=0 ;;
    patch) patch=$((patch + 1)) ;;
esac
version="${major}.${minor}.${patch}"

# The version code is only monotonic while minor and patch stay below 100.
if ((minor > 99 || patch > 99)); then
    echo "${version} does not fit the version code: minor and patch must stay below 100." >&2
    exit 1
fi
version_code="$((major * 10000 + minor * 100 + patch))"

# ── The changelog text ─────────────────────────────────────────────────────────────────
section() {
    if [[ -n "$2" ]]; then printf '### %s\n\n%s\n' "$1" "$2"; fi
}

notes="$(
    section "Breaking changes" "$breaking"
    section "Added" "$added"
    section "Changed" "$changed"
    section "Fixed" "$fixed"
)"
notes="${notes:-No user-facing changes.}"

{
    echo "skip=false"
    echo "version=${version}"
    echo "tag=v${version}"
    echo "version_code=${version_code}"
    echo "bump=${bump}"
    echo "previous_tag=${previous_tag}"
    echo "notes<<NOTES_EOF"
    echo "$notes"
    echo "NOTES_EOF"
} >>"${GITHUB_OUTPUT:-/dev/stdout}"
