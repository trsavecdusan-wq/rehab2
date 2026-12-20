# Release Signing

[Zasebni podpis 1100 · zaščiteno okolje in pogoji za Xiaomi](PROTECTED_SIGNING_1100.md) · HOLD. The public release procedure below is not the private signing path.

This project uses a signed release APK pipeline for GitHub Releases.

## Required GitHub Secrets

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

## Important Rules

- Never commit the keystore file.
- Never commit passwords or aliases in code.
- The keystore must stay backed up safely outside the repository.
- Losing the keystore breaks future update continuity for already installed release APKs.
- All future signed releases must use the same keystore.

## Versioning

- `versionCode` must increase for every future release.
- `versionName` should stay aligned with the release tag when possible.
- First signed release baseline:
  - `versionCode = 1`
  - `versionName = "1.0.0"`

## GitHub Release Output

- Tag format: `v1.0.0`, `v1.0.1`, and so on.
- Stable release asset name: `rehab-release.apk`

## Existing installations

For [BETA 1 preparation](BETA_1_PREPARATION_1094.md), never use a public tag or release. Stop on any certificate mismatch. Preserve the installed application and all its data. A debug artifact is ineligible for in-place upgrades. Verify the encrypted backup and recovery path before any later approved upgrade.
