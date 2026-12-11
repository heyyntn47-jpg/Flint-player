# Releasing Flint

CI builds one APK per architecture: `armeabi-v7a` and `arm64-v8a`. There is no universal or x86
build. Which one do users need?

| Phone | APK |
|---|---|
| Almost every phone from 2017 on | `arm64-v8a` |
| Old 32-bit phones | `armeabi-v7a` |

Version codes are `versionCode * 10` plus 1 (`armeabi-v7a`) or 2 (`arm64-v8a`), so version 1.2
(`versionCode = 2`) ships as 21 and 22. Fastlane changelogs are named after those numbers:
`changelogs/21.txt` and `changelogs/22.txt`.

## One-time: create a signing key

```bash
keytool -genkeypair -v -keystore flint-release.jks -alias flint \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 flint-release.jks > flint-release.jks.b64     # macOS: base64 -i flint-release.jks
```

Add these in GitHub: Settings, Secrets and variables, Actions, New repository secret.

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the content of `flint-release.jks.b64` |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | `flint` |
| `KEY_PASSWORD` | the key password |

Back up `flint-release.jks` somewhere safe. If you lose it, you can't update installed apps.
Never commit it.

## Each release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` (currently 2 and 1.2).
   Add `changelogs/<versionCode*10+1>.txt` and `changelogs/<versionCode*10+2>.txt` under
   `fastlane/metadata/android/en-US/` and a section in `CHANGELOG.md`.
2. Commit, then tag and push:
   ```bash
   git tag v1.2
   git push origin v1.2
   ```
3. The workflow runs the tests, signs, and publishes a GitHub Release named `Flint 1.2` with both
   APKs (only the APKs, no zips). The tag must match `versionName`
   (`v1.2` for `1.2`) or the workflow stops.

## What the workflow does without the secrets

If any of the four secrets is missing, the workflow still builds and tests. A push to `main` (or a
manual run) then refreshes a **pre-release** called `debug-latest` with a zip of each APK, named
`...-DEBUG-SIGNED-do-not-distribute`. These are signed with the debug key: don't hand them out,
and they can't update a release build. A tag push without secrets publishes nothing. Pull requests
never see secrets and never publish.

## Rolling `latest` release

Every push to `main` (and every manual run) with the secrets set deletes and recreates a
release called `latest` with the newest signed APKs, so its tag always points at the newest commit.
