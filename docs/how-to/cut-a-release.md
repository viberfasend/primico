---
title: Cut a release
description: Run the Release PR workflow, merge the pull request, approve the release — plus retries, extra targets, building on a laptop, and the signing keys.
sidebar:
  order: 7
---

A Primico release is a GitHub release carrying two APKs and the desktop packages. You start it by
hand, review it as a pull request, and merging that pull request publishes it. This guide is the
human summary of the `releasing` skill
([`.claude/skills/releasing/SKILL.md`](../../.claude/skills/releasing/SKILL.md)). Every task and
workflow input is in the [build and CI reference](../reference/build-and-ci.md).

## Release

1. **Open the Release PR.** Actions → **Release PR** → Run workflow, on `main`:

   ```bash
   gh workflow run release-pr.yml --ref main                 # version from the commits
   gh workflow run release-pr.yml --ref main -f bump=major   # or force the bump
   gh workflow run release-pr.yml --ref main -f targets=all  # also .rpm, tarball, .dmg, .msi
   ```

   It opens `chore(release): X.Y.Z` from the branch `release/next`, with the new version in
   `gradle.properties` and a new section in [`CHANGELOG.md`](../../CHANGELOG.md), and runs CI on
   that branch.

2. **Review it.** You may edit the changelog section in the pull request, as an extra commit with
   a Conventional Commits message such as `docs(changelog): reword X.Y.Z` (GitHub's default,
   "Update CHANGELOG.md", is not one). It becomes the release notes. Running the workflow again
   rebuilds the branch and **overwrites** those edits.

3. **Merge it** with **Rebase and merge**, the only merge method in this repository. Every commit
   of the pull request lands on `main` as written and counts for the next version.
   [`release.yml`](../../.github/workflows/release.yml) starts and builds the packages when the
   push contains the `chore(release): X.Y.Z` commit for the version in `gradle.properties`, so
   leave that commit's subject unchanged. Commits on top of it are fine and are part of the
   release.

4. **Approve** the `release` environment when the run waits for you. It then publishes the GitHub
   Release with all packages and creates the tag `vX.Y.Z`.

## How the version is decided

`.github/scripts/next-version.sh` reads the Conventional Commits since the last `vX.Y.Z` tag:

| Commits since the last tag contain… | Bump |
|---|---|
| a `!` before the colon (`feat!:`, `fix(sync)!:`) or a `BREAKING CHANGE:` footer | major (minor on 0.x) |
| any `feat:` | minor |
| any `fix:` or `perf:` | patch |
| none of these | nothing to release, unless you choose a `bump` |

The changelog lists only those commits, breaking changes first. `versionCode` is
`major × 10000 + minor × 100 + patch`. Preview what the Release PR would say:

```bash
bash .github/scripts/next-version.sh
```

The committed version is `cadence.version` in `gradle.properties`. A local build uses it with a
`-dev` suffix on the version name; `CADENCE_VERSION_NAME` and `CADENCE_VERSION_CODE` still win.

## Targets

| `targets` | Builds | Runners |
|---|---|---|
| `android+deb` (default) | both APKs and the Linux `.deb`, which is a normal release | two Linux |
| `android` | the APKs only | one Linux |
| `deb` | the `.deb` only; the permanent APK links then stop resolving until the next release | one Linux |
| `all` | plus `.rpm`, the tarball, `.dmg` and `.msi` | adds a macOS (10× minutes) and a Windows (2×) runner |

For an `all` release, pick `targets=all` when you run **Release PR**. The choice is committed as
`cadence.release.targets` in `gradle.properties`, so the merge builds exactly that. The next
Release PR goes back to `android+deb` unless you choose again.

`release.yml` can also be dispatched with its own `targets` (`recorded` means the committed
choice). That only works **while the tag does not exist**: a published release is never rebuilt
or extended. So to change the targets after merging, reject the waiting run (or let it fail) and
dispatch `release.yml` with the targets you want.

## Retry, or try without publishing

```bash
# a release failed: run it again for the version on main
gh workflow run release.yml --ref main

# build and test everything, publish nothing
gh workflow run release.yml --ref main -f dry-run=true
```

A release fails if a package its targets promise is missing. Assets are uploaded into a draft
first; a leftover draft is replaced by the next attempt. A retry builds whatever is on `main`
then, under the version in `gradle.properties`.

:::caution[What runs on its own]
`ci.yml`, `pages.yml` and `release.yml` have automatic triggers, and `release.yml` only builds for
a release commit. `android.yml`, `desktop.yml` and `release-pr.yml` are `workflow_dispatch`
only. Keep it that way unless the maintainer explicitly asks otherwise. To try a platform build
without releasing, dispatch `desktop.yml` or `android.yml`.
:::

## Build on a laptop

`build.sh` is the whole build, and the workflows only call it. It stages the files in `dist/`
under the names the download links use and checks the APK signatures. You need **JDK 17+**, the
**Android SDK** (for the APKs), and `fakeroot` / `rpmbuild` for `.deb` / `.rpm`.

```bash
export CADENCE_KEYSTORE_PASSWORD=… CADENCE_KEY_ALIAS=… CADENCE_KEY_PASSWORD=…
export CADENCE_NEON_DATA_API_URL='https://<endpoint>.apirest.<region>.aws.neon.tech/neondb/rest/v1'
export CADENCE_NEON_AUTH_URL='https://<endpoint>.neonauth.<region>.aws.neon.tech/neondb/auth'

bash .github/scripts/build.sh apk deb --clean \
    --keystore ~/.cadence-release/cadence-release.jks
```

Without the keystore the release APK falls back to the debug key, and without the endpoints the
build has no sync. Both are fine for a test build and wrong for a public one. The version is the
committed one unless you pass `--version`.

Publishing by hand (`gh release create`, as `build.sh` prints at the end) is only a fallback for
when Actions is unavailable. Run it on the release commit, so the tag lands there.

## Signing: two keys, two rules

- **The debug key is committed** (`app-android/debug.keystore`) and must stay committed. Android
  only installs a build over another one signed with the same certificate, and without a pinned
  key every CI run would invent a new one. Up to v1.1.2 that happened, and phones said "App not
  installed". `check-signing.sh` fails the build if the debug APK stops matching the committed
  keystore.
- **The release key never enters a checkout.** It lives outside the repository
  (`~/.cadence-release/` by default) and reaches CI through four secrets:
  `CADENCE_KEYSTORE_BASE64`, `CADENCE_KEYSTORE_PASSWORD`, `CADENCE_KEY_ALIAS` and
  `CADENCE_KEY_PASSWORD`. When `CADENCE_KEYSTORE` is set but the release APK still carries the
  debug certificate, `check-signing.sh` fails, because a release built that way could update
  nobody.

To mint the keystore, or to (re)set all six secrets (the four signing ones plus
`CADENCE_NEON_DATA_API_URL` and `CADENCE_NEON_AUTH_URL`), run the wizard. It needs `keytool`, an
authenticated `gh` and `base64`:

```bash
bash tools/release-signing-wizard.sh
```

Re-running is safe: it reuses an existing keystore and never overwrites one. Passphrases are
never written anywhere.

:::danger[Losing the release keystore]
If the keystore file is lost, no future release can install over existing installs. Every user
would have to uninstall once (after exporting a backup) and install again. Back the file up
somewhere that isn't the repository.
:::

## Verify

- `gh release view vX.Y.Z` lists the assets, and the release is marked **Latest**.
- On a phone with the previous release installed, open
  `https://github.com/viberfasend/primico/releases/latest/download/primico-release.apk`. It
  should install **over** the old version and keep the tasks.
- In the new build's Settings, the Sync section shows a sign-in form. If it says the build has no
  sync server configured, the `CADENCE_NEON_*` variables were missing at build time.

## Related

- [Build and CI reference](../reference/build-and-ci.md): every workflow, input and `build.sh`
  flag.
- [Configuration reference](../reference/configuration.md): every `CADENCE_*` variable.
- [Self-hosting sync](../self-hosting.md): the endpoints a fork's release is built against.
