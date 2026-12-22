#!/usr/bin/env bash
#
# Publishes the GitHub Release for VERSION and creates its tag on GITHUB_SHA. The assets go into
# a draft first, so a half-uploaded release is never public. A leftover draft from a failed run
# is replaced; a published release is never touched.
#
# Usage: publish-release.sh ASSET_DIR NOTES_FILE
# Environment: VERSION, GITHUB_REPOSITORY, GITHUB_SHA, GH_TOKEN
set -euo pipefail

assets="${1:?usage: publish-release.sh ASSET_DIR NOTES_FILE}"
notes="${2:?usage: publish-release.sh ASSET_DIR NOTES_FILE}"
: "${VERSION:?}" "${GITHUB_REPOSITORY:?}" "${GITHUB_SHA:?}"
tag="v${VERSION}"

# A failed listing has to stop the script, hence a plain assignment rather than a pipeline.
releases="$(gh api --paginate "repos/${GITHUB_REPOSITORY}/releases?per_page=100" \
    --jq '.[] | "\(.id) \(.draft) \(.tag_name)"')"

drafts=''
while read -r id draft name; do
    [[ "$name" == "$tag" ]] || continue
    if [[ "$draft" != true ]]; then
        echo "::error::${tag} is already published." >&2
        exit 1
    fi
    drafts+="${id} "
done <<<"$releases"

for id in $drafts; do
    echo "Replacing the leftover draft ${id} of ${tag}."
    gh api -X DELETE "repos/${GITHUB_REPOSITORY}/releases/${id}"
done

gh release create "$tag" "$assets"/* --draft --target "$GITHUB_SHA" \
    --title "Primico ${VERSION}" --notes-file "$notes"
# --latest moves releases/latest/download/primico-release.apk onto this build.
gh release edit "$tag" --draft=false --latest
