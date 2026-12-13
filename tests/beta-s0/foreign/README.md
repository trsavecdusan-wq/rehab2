`../foreign-signer.apk` is an 8 KiB regression fixture with this manifest and no
application code or permissions. Its package name matches the app but its test
certificate does not. It must **never be installed**. The inspector copies it
into its own temporary directory and verifies that `ApkTrust` rejects it with
`APK_CERTIFICATE`, then removes the temporary copy.

Rebuild with SDK 34 `aapt package -M <this directory>/AndroidManifest.xml -I
<android.jar> -F <temporary unsigned.apk>`, followed by `apksigner sign` using an
unrelated disposable test keystore (the inspector's test key is suitable).
Disable v4 signing for this fixture. Do not use the release signing key.
