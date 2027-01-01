#!/usr/bin/env bash
#
# Checks that every package the release should carry was built, then prints the release notes:
# that version's CHANGELOG.md section followed by the download links.
#
# Usage: release-body.sh ASSET_DIR
# Environment: VERSION, TARGETS, GITHUB_REPOSITORY
set -euo pipefail

die() {
    echo "::error::$1" >&2
    exit 1
}

assets="${1:?usage: release-body.sh ASSET_DIR}"
: "${VERSION:?}" "${TARGETS:?}" "${GITHUB_REPOSITORY:?}"
tag="v${VERSION}"

case "$TARGETS" in
    android) expected='primico-release.apk primico-debug.apk' ;;
    deb) expected='*.deb' ;;
    android+deb) expected='primico-release.apk primico-debug.apk *.deb' ;;
    all) expected='primico-release.apk primico-debug.apk *.deb *.rpm primico-linux-x64.tar.gz *.dmg *.msi' ;;
    *) die "unknown targets: ${TARGETS}" ;;
esac
set -f # the patterns are expanded inside the asset directory, not here
for pattern in $expected; do
    [[ -n "$(find "$assets" -maxdepth 1 -type f -name "$pattern")" ]] ||
        die "the ${TARGETS} release is missing ${pattern}."
done
set +f

notes="$(awk -v heading="## [${VERSION}]" '
    /^## / { on = (index($0, heading) == 1); next }
    on { print }
' CHANGELOG.md | sed '/./,$!d')"
[[ -n "$notes" ]] || die "CHANGELOG.md has no section for ${VERSION}."

base="https://github.com/${GITHUB_REPOSITORY}/releases/download/${tag}"
debug='' release='' deb='' rpm='' tarball='' macos='' windows='' sbom=''

# Built from what actually landed, not from a fixed list. One variable per format rather than one
# per section, so the order inside a section is this list's rather than the glob's.
for file in "$assets"/*; do
    name="$(basename "$file")"
    case "$name" in
        primico-debug.apk)
            debug="- [Debug APK]($base/$name) — signed with the committed debug key, installs beside a release build"$'\n' ;;
        primico-release.apk)
            release="- [Release APK]($base/$name)"$'\n' ;;
        *.deb) deb+="- [Debian package (.deb)]($base/$name)"$'\n' ;;
        *.rpm) rpm+="- [RPM package (.rpm)]($base/$name)"$'\n' ;;
        *.tar.gz) tarball+="- [Tarball]($base/$name)"$'\n' ;;
        *.dmg) macos+="- [Disk image (.dmg)]($base/$name)"$'\n' ;;
        *.msi) windows+="- [Installer (.msi)]($base/$name)"$'\n' ;;
        sbom.json) sbom="- [SBOM (CycloneDX 1.5)]($base/$name) — software bill of materials for supply-chain transparency"$'\n' ;;
        *) echo "note: $name has no download heading, publishing it unlisted" >&2 ;;
    esac
done

android="${release}${debug}"

# `if` rather than `[[ … ]] && printf`: under `set -e` an empty section would end the script.
section() {
    if [[ -n "$2" ]]; then printf '### %s\n\n%s\n' "$1" "$2"; fi
}

printf '%s\n\n## Downloads\n\n' "$notes"
section Android "$android"
section Linux "${deb}${rpm}${tarball}"
section macOS "$macos"
section Windows "$windows"
section "Supply chain" "$sbom"
if [[ -n "$android" ]]; then
    printf -- '---\n\n**Permanent latest download links:**\n\n'
    printf -- '- https://github.com/%s/releases/latest/download/primico-debug.apk\n' "$GITHUB_REPOSITORY"
    printf -- '- https://github.com/%s/releases/latest/download/primico-release.apk\n' "$GITHUB_REPOSITORY"
fi
