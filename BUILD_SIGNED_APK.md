# Video Master AI by DJ Gyan Singh — Android APK Build Guide

This archive is a complete **Android Studio (Kotlin + Jetpack Compose + Media3)** project configured for installable Android 12+ APK builds with your exact DJ Gyan Singh branding and Dark Purple theme.

## Complete Project Structure Included
- `app/` (AndroidManifest.xml, Kotlin + Compose + Media3 source code, DJ Gyan Singh logo & icons, Dark Purple themes)
- `gradle/wrapper/` (`gradle-wrapper.jar` & `gradle-wrapper.properties` for Gradle 8.9)
- `gradlew` & `gradlew.bat` (ready-to-run Gradle Wrapper scripts)
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`
- `.github/workflows/build-apk.yml` (GitHub Actions Android 12+ Debug APK workflow)

## Option A: Build Installable APK Online Without a PC (GitHub Actions)
1. Extract this ZIP and upload all root files/folders (`app/`, `gradle/`, `gradlew`, `gradlew.bat`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.github/`) to a GitHub repository.
2. Open the **Actions** tab in GitHub and run **Build Video Master AI APK** (`.github/workflows/build-apk.yml`).
3. Download the generated **VideoMasterAI-DJGyanSingh-APK** artifact directly to your Android phone, extract, and tap the `.apk` to install!

## Option B: Open & Build Signed APK in Android Studio
1. Extract `VideoMasterAI_DJGyanSingh_AndroidStudio.zip`.
2. Open Android Studio -> **Open** -> select the extracted root folder.
3. Let Gradle sync finish cleanly (uses AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2025.02.00, Media3 1.5.1, JDK 17).
4. Run `./gradlew assembleDebug` (or click **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**) for an Android 12+ installable Debug APK.
5. For Play Store release: copy `keystore.properties.example` to `keystore.properties`, create your `.jks` keystore, and run `./gradlew assembleRelease`.

## Exact Original DJ Gyan Singh Logo Included
Your untouched original logo PNG is included in:
- `app/src/main/res/drawable-nodpi/dj_gyan_singh_logo.png` (Splash screen, Header, Home, Settings)
- `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` (+ xxhdpi/xhdpi/hdpi/mdpi for Android Home Screen)
