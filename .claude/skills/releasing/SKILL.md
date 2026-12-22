---
name: releasing
description: How Primico is built, tested in CI and released — build.sh, the GitHub workflows and their dispatch inputs, version derivation from Conventional Commits, and the debug and release signing keys. Use when cutting a release, touching anything under .github/, or changing versioning or signing.
---

# CI / releases


**Releasing is three steps:** run **Release PR** (`release-pr.yml`, inputs `bump` and `targets`),
merge the `chore(release): X.Y.Z` pull request with **Squash and merge** (the only merge method;
a PR's title becomes the commit on `main` and decides the version, so a breaking change needs `!`
there), approve the `release` environment. Details, retries
and `all` releases: [`docs/how-to/cut-a-release.md`](../../../docs/how-to/cut-a-release.md).

**Only cheap things run on their own.** `ci.yml` runs on every pull request and every push to
`main`; its `CI passed` job is the one check the branch rules require, so a new job that must pass
goes into that job's `needs`, and `ci.yml` never gets a `paths` filter. `release.yml` runs on
every push to `main` too, but only its free `plan` job, unless the head commit is a release
commit. `android.yml`, `desktop.yml` and `release-pr.yml` stay `workflow_dispatch` only. They used
to run on every push to **any** branch back when the repository was private; don't give them an
automatic trigger without being asked for it outright. **Still verify locally before pushing**:
the suite is roughly five seconds of test time, and if it takes minutes something hangs — see the
note below. `dependabot.yml` opens one grouped PR per ecosystem (Gradle, Actions) weekly.

What each one does:

- `ci.yml` — the release script tests and the test command, Linux only, uploading the test reports
  on failure. No APK: that is 31 tasks that run no test. It has `workflow_dispatch` because a pull
  request opened with `GITHUB_TOKEN` starts nothing, so `release-pr.yml` dispatches it.
- `pr-title.yml` — fails a pull request whose title is not a Conventional Commit. Not required: a
  pull request opened with `GITHUB_TOKEN` does not start it.
- `pages.yml` — deploys `site/` (the landing page) and the docs to GitHub Pages.
- `android.yml` — tests, then `build.sh apk`, uploading both APKs as artifacts. Dispatch only.

Two backstops sit under all four, because the failure that prompted them cost hours rather
than minutes: **every `Test` task has a five-minute `timeout`** (the `subprojects` block in the
root `build.gradle.kts`) and **every job has a `timeout-minutes`**. GitHub's default job limit
is six hours, so a test that hangs instead of failing runs out the afternoon and reports
nothing. Five minutes is two orders of magnitude above what the suite needs, so it can only
ever catch a hang.

Caching is `gradle/actions/setup-gradle@v5` and nothing else. It caches `~/.gradle` — the
dependency cache, the wrapper and the **build cache**, which `gradle.properties` now switches
on — so the hand-rolled `actions/cache` step that used to sit beside it restored the same
directory a second time, with a `transforms-` glob that matched nothing, and has been removed
along with the `find ~/.gradle/caches -delete` step that pruned what the action manages.
- `desktop.yml` — tests, then `build.sh desktop`, over a matrix built from an `os` **input**
  that defaults to `ubuntu-latest` alone rather than fanning out to three runners; pass `all`
  for all three. jpackage runs on the target OS, so there is no cross-compiling a `.dmg` from
  Linux, and each leg installs the packaging tool its OS lacks (`fakeroot`/`rpm` on Linux, the
  WiX Toolset on Windows; macOS's `hdiutil` needs nothing extra). A `.dmg` or an `.msi` is the
  only artefact a Linux laptop genuinely cannot produce — that is the whole remaining case for
  the runner.
- `release-pr.yml` — runs `prepare-release.sh`, which writes `cadence.version` and
  `cadence.release.targets` into `gradle.properties` and a section into `CHANGELOG.md`, then
  force-pushes `release/next` and opens or updates the pull request.
- `release.yml` — the only workflow that publishes anything, and **only from `main`**. `plan`
  (`release-plan.sh`) releases when tag `vX.Y.Z` does not exist and the head commit is
  `chore(release): …` or the run was dispatched. `build-android` and `build-desktop` run in
  parallel with a read-only token; the signing secrets reach the Android job only. `publish`, in
  the `release` environment, checks that every expected package exists (`release-body.sh`),
  uploads into a draft and publishes it (`publish-release.sh`). `dry-run` builds and tests
  everything and publishes nothing. The desktop job names `deb` outright rather than `desktop` —
  `build.sh` demotes a format to a warning only when an alias implied it, and a release that
  quietly ships without the `.deb` is exactly the failure the job exists to catch.

`test-release.sh` covers these scripts against throwaway repositories and a fake `gh`; run it
after touching any of them. `next-version.sh` also runs on macOS and Windows runners, so it stays
within bash 3.2.

Since `build.sh` is what all three call, a release can equally be cut entirely on a laptop: `bash
.github/scripts/build.sh apk deb` stages `dist/`, then `gh release create … dist/*`.

The version is **derived, never edited by hand**. `next-version.sh` reads the Conventional Commits
since the last `vX.Y.Z` tag: a `!` or a `BREAKING CHANGE:` footer bumps major, `feat` minor, `fix`
and `perf` patch; anything else releases nothing unless a bump is chosen. The result is committed
as `cadence.version` in `gradle.properties` by the Release PR. Release builds get
`CADENCE_VERSION_NAME`/`CADENCE_VERSION_CODE` from `release.yml`; a local build falls back to the
committed version, named `X.Y.Z-dev`. `versionCode` is `major * 10000 + minor * 100 + patch`.

```bash
bash .github/scripts/next-version.sh    # prints the outputs when GITHUB_OUTPUT is unset
```

Publishing creates the tag on the released commit, so the next run measures from there.
`releases/latest/download/primico-debug.apk` serves the newest published build, because each
release is published as latest. Debug and release use different application IDs (`.debug` suffix)
and install side by side.

**The debug key is committed (`app-android/debug.keystore`) and must stay that way.** Android installs a
build over an existing app only when both carry the same signing certificate, and AGP invents a
fresh `~/.android/debug.keystore` wherever none exists — on a CI runner, that is every single
run. Releases up to v1.1.2 therefore each had their own key and could not update one another;
the phone just said "App not installed". Pinning the key is the fix, so don't move it back
behind `.gitignore` or let the debug `signingConfig` fall back to AGP's default.
`.github/scripts/check-signing.sh` runs in CI and fails the build if the debug APK's certificate
stops matching the committed keystore.

**The release APK is signed with a real key since 3.0, and the README's permanent link points
at it.** The four `CADENCE_KEYSTORE_BASE64` / `CADENCE_KEYSTORE_PASSWORD` / `CADENCE_KEY_ALIAS` /
`CADENCE_KEY_PASSWORD` secrets carry it into `android.yml` and `release.yml`; the keystore itself
lives outside every checkout (`~/.cadence-release/` by default) and `tools/release-signing-wizard.sh`
is how it was minted and how the secrets are (re)set — re-running it reuses the file and never
overwrites a key. Losing that file means every install has to be uninstalled once, the way the
pre-3.0 debug-signed installs had to be. Without the secrets the release build still falls back
to the debug key so `assembleRelease` works on any laptop, but `check-signing.sh` now *fails*
when `CADENCE_KEYSTORE` is set and the release APK nevertheless carries the debug certificate —
a release cut that way could not update anyone. The debug APK stays debug-signed and public by
construction: anyone can build one that installs over it, which is why `SECURITY.md` tells
users to install the release APK.
