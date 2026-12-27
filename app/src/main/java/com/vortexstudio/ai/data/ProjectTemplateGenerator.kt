package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode

object ProjectTemplateGenerator {

    fun buildSigningPromptDirective(mode: BuildMode, repoName: String): String {
        val sanitizedPackage = sanitizePackageSuffix(repoName)
        return when (mode) {
            BuildMode.ANDROID_APP, BuildMode.MY_EDITION -> """
                REQUIRED CI & PERSISTENT SIGNING KEYSTORE:
                - Configure applicationId as "com.vortexstudio.$sanitizedPackage" and keep it immutable across updates.
                - Configure Gradle signingConfigs("fixed") reading KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD from env.
                - Generate .github/workflows/build.yml that:
                  1) Decodes secrets.KEYSTORE_BASE64 if present, otherwise restores/generates a persistent keystore cached with actions/cache@v4 so updates install over existing APKs without uninstalling.
                  2) Uploads the APK via actions/upload-artifact@v4 with if-no-files-found: error.
                  3) Attaches the APK + SHA-256 checksum directly to a GitHub Release via gh release create/upload --clobber.
            """.trimIndent()

            BuildMode.GODOT_GAME -> """
                REQUIRED GODOT 4 ANDROID EXPORT & PERSISTENT SIGNING KEYSTORE:
                - Configure Android export preset with fixed package name "com.vortexstudio.$sanitizedPackage" and incrementing version code.
                - Generate .github/workflows/build.yml that:
                  1) Decodes secrets.KEYSTORE_BASE64 (or restores/generates a persistent cached keystore via actions/cache@v4) and injects it into GODOT_ANDROID_KEYSTORE_RELEASE_PATH / USER / PASSWORD.
                  2) Exports the signed Android APK cleanly in headless Godot 4 mode.
                  3) Uploads the APK via actions/upload-artifact@v4 with if-no-files-found: error.
                  4) Attaches the APK + SHA-256 checksum directly to a GitHub Release via gh release create/upload --clobber.
            """.trimIndent()

            else -> """
                REQUIRED CI WORKFLOW:
                - Generate .github/workflows/build.yml with automated verification, build artifact upload (actions/upload-artifact@v4 with if-no-files-found: error), and GitHub Release attachment.
            """.trimIndent()
        }
    }

    fun generatePersistentSigningWorkflowYaml(mode: BuildMode, repoName: String): String {
        val artifactName = repoName.substringAfterLast("/").replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "VortexApp" }
        val apkFile = "$artifactName.apk"
        return if (mode == BuildMode.GODOT_GAME) {
            """
name: Build $artifactName (Godot 4 Android)

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  export-android:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Restore Persistent Fallback Keystore
        if: ${{ secrets.KEYSTORE_BASE64 == '' }}
        uses: actions/cache@v4
        with:
          path: .ci-signing/release.keystore
          key: $artifactName-godot-keystore-v1

      - name: Configure Persistent Signing Keystore
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          mkdir -p .ci-signing
          KS="$GITHUB_WORKSPACE/.ci-signing/release.keystore"
          if [ -n "$KEYSTORE_BASE64" ]; then
            echo "$KEYSTORE_BASE64" | base64 --decode > "$KS"
            echo "GODOT_ANDROID_KEYSTORE_RELEASE_USER=$KEY_ALIAS" >> "$GITHUB_ENV"
            echo "GODOT_ANDROID_KEYSTORE_RELEASE_PASSWORD=$KEY_PASSWORD" >> "$GITHUB_ENV"
          else
            if [ ! -f "$KS" ]; then
              keytool -genkeypair -v -keystore "$KS" -storetype PKCS12 -alias vortexgame \
                -storepass vortexgame2025 -keypass vortexgame2025 -keyalg RSA -keysize 2048 -validity 10000 \
                -dname "CN=$artifactName, O=VortexStudio, C=US"
            fi
            echo "GODOT_ANDROID_KEYSTORE_RELEASE_USER=vortexgame" >> "$GITHUB_ENV"
            echo "GODOT_ANDROID_KEYSTORE_RELEASE_PASSWORD=vortexgame2025" >> "$GITHUB_ENV"
          fi
          echo "GODOT_ANDROID_KEYSTORE_RELEASE_PATH=$KS" >> "$GITHUB_ENV"

      - name: Export Signed Godot 4 APK
        run: |
          mkdir -p build/android
          godot --headless --export-release "Android" "build/android/$apkFile"
          test -s "build/android/$apkFile"
          cp "build/android/$apkFile" "$apkFile"
          sha256sum "$apkFile" > "$apkFile.sha256"

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName
          path: $apkFile
          if-no-files-found: error
          retention-days: 30

      - name: Attach APK to GitHub Release
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          TAG="v1.0.${{ github.run_number }}"
          if gh release view "$TAG" >/dev/null 2>&1; then
            gh release upload "$TAG" "$apkFile" "$apkFile.sha256" --clobber
          else
            gh release create "$TAG" "$apkFile" "$apkFile.sha256" --title "$artifactName $TAG" --latest
          fi
            """.trimIndent()
        } else {
            """
name: Build $artifactName APK

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: "17"
          distribution: "temurin"

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.9"

      - name: Restore Persistent Fallback Keystore
        if: ${{ secrets.KEYSTORE_BASE64 == '' }}
        uses: actions/cache@v4
        with:
          path: .ci-signing/release.keystore
          key: $artifactName-android-keystore-v1

      - name: Configure Persistent Signing Keystore
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          mkdir -p .ci-signing
          KS="$GITHUB_WORKSPACE/.ci-signing/release.keystore"
          if [ -n "$KEYSTORE_BASE64" ]; then
            echo "$KEYSTORE_BASE64" | base64 --decode > "$KS"
            echo "KEYSTORE_FILE=$KS" >> "$GITHUB_ENV"
            echo "KEYSTORE_PASSWORD=$KEYSTORE_PASSWORD" >> "$GITHUB_ENV"
            echo "KEY_ALIAS=$KEY_ALIAS" >> "$GITHUB_ENV"
            echo "KEY_PASSWORD=$KEY_PASSWORD" >> "$GITHUB_ENV"
          else
            if [ ! -f "$KS" ]; then
              keytool -genkeypair -v -keystore "$KS" -storetype PKCS12 -alias vortexapp \
                -storepass vortexapp2025 -keypass vortexapp2025 -keyalg RSA -keysize 2048 -validity 10000 \
                -dname "CN=$artifactName, O=VortexStudio, C=US"
            fi
            echo "KEYSTORE_FILE=$KS" >> "$GITHUB_ENV"
            echo "KEYSTORE_PASSWORD=vortexapp2025" >> "$GITHUB_ENV"
            echo "KEY_ALIAS=vortexapp" >> "$GITHUB_ENV"
            echo "KEY_PASSWORD=vortexapp2025" >> "$GITHUB_ENV"
          fi

      - name: Build Signed APK
        run: |
          chmod +x gradlew || true
          ./gradlew assembleRelease --no-daemon --stacktrace
          APK_SOURCE="app/build/outputs/apk/release/app-release.apk"
          test -s "$APK_SOURCE"
          cp "$APK_SOURCE" "$apkFile"
          sha256sum "$apkFile" > "$apkFile.sha256"

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName
          path: $apkFile
          if-no-files-found: error
          retention-days: 30

      - name: Attach APK to GitHub Release
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          TAG="v1.0.${{ github.run_number }}"
          if gh release view "$TAG" >/dev/null 2>&1; then
            gh release upload "$TAG" "$apkFile" "$apkFile.sha256" --clobber
          else
            gh release create "$TAG" "$apkFile" "$apkFile.sha256" --title "$artifactName $TAG" --latest
          fi
            """.trimIndent()
        }
    }

    private fun sanitizePackageSuffix(repoName: String): String {
        val cleaned = repoName.substringAfterLast("/")
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")
        return if (cleaned.isBlank() || cleaned.first().isDigit()) {
            "app$cleaned"
        } else {
            cleaned
        }
    }
}
