# FrameMark Native

Native Android camera and watermark application built with Kotlin and Jetpack Compose.

## Current candidate

- Version: **1.0.0-rc.1**
- Android application ID: `com.framemark.app`
- Minimum Android version: Android 8.0 (API 26)
- Target SDK: 35
- Tested device: Samsung Galaxy A51 4G (SM-A515F)
- Camera, photo/video capture, watermark, gallery, and media deletion have been manually tested on the device.

## Build debug APK

The `Android Debug APK` workflow runs on pushes to `main` and can also be started manually. Its artifact is for testing, not public distribution.

## Build a signed release APK

The release workflow is separate from the debug workflow. It requires a private Android signing keystore and four GitHub Actions repository secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded JKS/keystore file
- `ANDROID_KEYSTORE_PASSWORD`: keystore password
- `ANDROID_KEY_ALIAS`: key alias
- `ANDROID_KEY_PASSWORD`: key password

Create a private keystore locally and keep its original file and passwords in a safe backup. Never commit the keystore or passwords to this repository.

Example command (run locally with a JDK):

```bash
keytool -genkeypair -v -keystore framemark-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias framemark
```

Encode the keystore as one Base64 string. On macOS/Linux:

```bash
base64 -w 0 framemark-release.jks
```

On macOS, if `-w 0` is unsupported:

```bash
base64 < framemark-release.jks | tr -d '\\n'
```

Add the resulting value and the three passwords/alias as repository secrets under **Settings → Secrets and variables → Actions**. Then run **Android Release APK → Run workflow**. The workflow checks that all secrets exist, builds `assembleRelease`, and uploads a signed APK artifact. Do not share the keystore or secret values in chat or commit them.

## Versioning

The current candidate uses version code `2` and version name `1.0.0-rc.1`. Increase the version code for every subsequent installable update.
