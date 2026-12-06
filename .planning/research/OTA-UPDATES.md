# Teldrive Debug updates through GitHub Releases

## Findings

- Android checks the package ID, signing certificate, and version code on upgrade. The existing GitHub APKs all use `io.github.mndl27.teldrive.debug` and version code 1, with different runner-generated certificates. The old private keys are unavailable. Existing users need a fresh install to migrate to the persistent prerelease key. [Android app signing](https://developer.android.com/studio/publish/app-signing) · [Android app versioning](https://developer.android.com/studio/publish/versioning) · [Signing investigation](../debug/phase-02-apk-signing-conflict.md)
- Obtainium reads the GitHub release tag as the available version and the installed APK version name by default. A tag that matches the APK version name removes the commit SHA mismatch. Users enable **Include prereleases** for this channel. [Obtainium GitHub release selection](https://github.com/ImranR98/Obtainium/blob/main/lib/app_sources/github.dart) · [Obtainium installed version selection](https://github.com/ImranR98/Obtainium/blob/main/lib/providers/apps_provider.dart)
- GitHub’s CI run number increases on new runs and stays fixed on reruns. Adding one yields a code greater than the runner-signed APKs’ code of 1. The release workflow rejects older version codes, including runs selected manually, and keeps the signing key in GitHub Actions secrets. [GitHub Actions variables](https://docs.github.com/en/actions/reference/workflows-and-actions/variables#default-environment-variables) · [GitHub Actions secrets](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)

## Distribution

Keep the prerelease package ID and the dedicated signing key for the lifetime of this channel. CI publishes a consistently signed APK and uses its version name as the tag. Obtainium can discover and install subsequent builds over the network. The Android app has no built-in updater. [Release workflow](../../.github/workflows/release.yml)
