# Video Master AI by DJ Gyan Singh — Android APK Build Guide

This archive is a complete **Android Studio (Kotlin + Jetpack Compose + Media3)** project configured for installable Android APK builds with your exact DJ Gyan Singh branding and logo.

## Option A: Build Installable APK Online Without a PC (GitHub Actions)
1. Create a free GitHub repository and upload the contents of `VideoMasterAI_Android/`.
2. Open the **Actions** tab in GitHub and run **Build Video Master AI APK** (`.github/workflows/build-apk.yml`).
3. Download the generated **VideoMasterAI-debug-apk** artifact directly to your Android phone and tap it to install!

## Option B: Open & Build Signed APK in Android Studio
1. Extract `VideoMasterAI_DJGyanSingh_AndroidStudio.zip`.
2. Open Android Studio -> **Open** -> select `VideoMasterAI_Android`.
3. Let Gradle sync finish cleanly (uses AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2025.02, Media3 1.5.1).
4. Create a one-time release keystore:
```bash
keytool -genkey -v -keystore release-keystore.jks -alias djgyan_release -keyalg RSA -keysize 2048 -validity 10000
```
5. Copy `keystore.properties.example` to `keystore.properties` and enter your keystore passwords.
6. Click **Build** -> **Generate Signed App Bundle / APK...** -> **APK** (or run `gradle assembleRelease`).
   - Output APK: `app/build/outputs/apk/release/app-release.apk`.

## Exact Original DJ Gyan Singh Logo Included
Your untouched original logo PNG is included in:
- `app/src/main/res/drawable-nodpi/dj_gyan_singh_logo.png` (Splash screen, Header, Home, Settings)
- `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` (+ xxhdpi/xhdpi/hdpi/mdpi for Android Home Screen)
