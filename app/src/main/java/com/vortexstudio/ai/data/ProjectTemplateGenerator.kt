package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.WorkspaceBuildConfig

object ProjectTemplateGenerator {

    fun buildSigningPromptDirective(
        mode: BuildMode,
        repoName: String,
        config: WorkspaceBuildConfig = WorkspaceBuildConfig()
    ): String {
        val sanitizedPackage = sanitizePackageSuffix(repoName)
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        return when (mode) {
            BuildMode.ANDROID_APP, BuildMode.MY_EDITION -> """
                REQUIRED CI & PERSISTENT SIGNING KEYSTORE:
                - Configure applicationId as "com.vortexstudio.$sanitizedPackage" and keep it immutable across updates.
                - Configure Gradle signingConfigs("fixed") reading KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD from env.
                - Generate .github/workflows/build.yml using JDK 17 + Gradle 8.9 that:
                  1) Decodes secrets.KEYSTORE_BASE64 if present, otherwise restores/generates a persistent keystore cached with actions/cache@v4 so updates install over existing APKs without uninstalling.
                  2) Uploads the APK via actions/upload-artifact@v4 with if-no-files-found: error.
                  3) Attaches the APK + SHA-256 checksum directly to a GitHub Release via gh release create/upload --clobber.
            """.trimIndent()

            BuildMode.GODOT_GAME -> """
                REQUIRED GODOT 4 ANDROID EXPORT & PERSISTENT SIGNING KEYSTORE:
                - Configure export_presets.cfg with preset "Android", fixed package name "com.vortexstudio.$sanitizedPackage", and version code.
                - Generate .github/workflows/build.yml that:
                  1) Installs Godot 4.3 headless + Android Export Templates + Android SDK 34.
                  2) Decodes secrets.KEYSTORE_BASE64 (or restores/generates a persistent cached keystore via actions/cache@v4) and injects keystore credentials for release signing.
                  3) Exports the signed Android APK in headless Godot 4 mode (godot --headless --export-release "Android").
                  4) Uploads the APK via actions/upload-artifact@v4 with if-no-files-found: error.
                  5) Attaches the APK + SHA-256 checksum directly to a GitHub Release via gh release create/upload --clobber.
            """.trimIndent()

            BuildMode.PLUGIN -> """
                REQUIRED MINECRAFT PLUGIN CI & JAVA TOOLCHAIN:
                - Target ${config.pluginPlatform.label} for Minecraft ${config.minecraftVersion}.
                - Use Java ${toolchain.javaVersion} and Gradle ${toolchain.gradleVersion} (${toolchain.compatibilityNote}).
                - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}"), builds the plugin JAR, uploads via actions/upload-artifact@v4, and attaches the JAR + SHA-256 to a GitHub Release.
            """.trimIndent()

            BuildMode.MOD -> """
                REQUIRED MINECRAFT MOD CI & JAVA TOOLCHAIN:
                - Target ${config.modLoader.label} for Minecraft ${config.minecraftVersion}.
                - Use Java ${toolchain.javaVersion} and Gradle ${toolchain.gradleVersion} (${toolchain.compatibilityNote}).
                - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}"), builds the mod JAR, uploads via actions/upload-artifact@v4, and attaches the JAR + SHA-256 to a GitHub Release.
            """.trimIndent()

            BuildMode.SCRIPT -> """
                REQUIRED SCRIPT AUTOMATION CI:
                - Target ${config.scriptRuntime.label} runtime.
                - Generate .github/workflows/build.yml that runs syntax/lint checks, executes tests, archives the script bundle, uploads via actions/upload-artifact@v4, and attaches it to a GitHub Release.
            """.trimIndent()
        }
    }

    fun generatePersistentSigningWorkflowYaml(
        mode: BuildMode,
        repoName: String,
        config: WorkspaceBuildConfig = WorkspaceBuildConfig()
    ): String {
        return generateWorkflowYaml(mode, repoName, config)
    }

    fun generateWorkflowYaml(
        mode: BuildMode,
        repoName: String,
        config: WorkspaceBuildConfig = WorkspaceBuildConfig()
    ): String {
        val artifactName = sanitizeArtifactBase(repoName)
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        val apkFile = "$artifactName.apk"

        val rawTemplate = when (mode) {
            BuildMode.PLUGIN -> """
name: Build $artifactName (${config.pluginPlatform.label} ${config.minecraftVersion})

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-plugin:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK ${toolchain.javaVersion} (MC ${config.minecraftVersion})
        uses: actions/setup-java@v4
        with:
          java-version: "${toolchain.javaVersion}"
          distribution: "temurin"

      - name: Set up Gradle ${toolchain.gradleVersion}
        if: hashFiles('build.gradle', 'build.gradle.kts') != ''
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "${toolchain.gradleVersion}"

      - name: Build Plugin JAR
        run: |
          mkdir -p dist
          if [ -f build.gradle ] || [ -f build.gradle.kts ]; then
            if [ ! -f gradlew ]; then
              gradle wrapper --gradle-version ${toolchain.gradleVersion}
            fi
            chmod +x gradlew
            ./gradlew build --no-daemon --stacktrace
            JAR_PATH=__S__(find build/libs -maxdepth 2 -name "*.jar" ! -name "*-sources.jar" ! -name "*-javadoc.jar" | head -n 1)
          elif [ -f pom.xml ]; then
            mvn -B package -DskipTests
            JAR_PATH=__S__(find target -maxdepth 2 -name "*.jar" ! -name "original-*.jar" | head -n 1)
          else
            echo "No Gradle or Maven build descriptor found."
            exit 1
          fi
          if [ -z "__S__JAR_PATH" ] || [ ! -f "__S__JAR_PATH" ]; then
            echo "Plugin JAR not produced."
            exit 1
          fi
          cp "__S__JAR_PATH" "dist/$artifactName-${config.minecraftVersion}.jar"
          sha256sum "dist/$artifactName-${config.minecraftVersion}.jar" > "dist/$artifactName-${config.minecraftVersion}.jar.sha256"

      - name: Upload Plugin Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName-plugin
          path: dist/*
          if-no-files-found: error

      - name: Publish GitHub Release
        env:
          GH_TOKEN: __S__{{ secrets.GITHUB_TOKEN }}
        run: |
          TAG="v1.0.__S__{{ github.run_number }}"
          gh release create "__S__TAG" "dist/$artifactName-${config.minecraftVersion}.jar" "dist/$artifactName-${config.minecraftVersion}.jar.sha256" --title "$artifactName __S__TAG" --notes "${config.pluginPlatform.label} Plugin for MC ${config.minecraftVersion} (Java ${toolchain.javaVersion})" --clobber || gh release upload "__S__TAG" "dist/$artifactName-${config.minecraftVersion}.jar" "dist/$artifactName-${config.minecraftVersion}.jar.sha256" --clobber
            """.trimIndent()

            BuildMode.MOD -> """
name: Build $artifactName (${config.modLoader.label} ${config.minecraftVersion})

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-mod:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK ${toolchain.javaVersion} (MC ${config.minecraftVersion})
        uses: actions/setup-java@v4
        with:
          java-version: "${toolchain.javaVersion}"
          distribution: "temurin"

      - name: Set up Gradle ${toolchain.gradleVersion}
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "${toolchain.gradleVersion}"

      - name: Build ${config.modLoader.label} Mod JAR
        run: |
          mkdir -p dist
          if [ ! -f gradlew ]; then
            gradle wrapper --gradle-version ${toolchain.gradleVersion}
          fi
          chmod +x gradlew
          ./gradlew build --no-daemon --stacktrace
          JAR_PATH=__S__(find build/libs -maxdepth 2 -name "*.jar" ! -name "*-sources.jar" ! -name "*-dev.jar" | head -n 1)
          if [ -z "__S__JAR_PATH" ] || [ ! -f "__S__JAR_PATH" ]; then
            echo "Mod JAR not produced."
            exit 1
          fi
          cp "__S__JAR_PATH" "dist/$artifactName-${config.modLoader.name.lowercase()}-${config.minecraftVersion}.jar"
          sha256sum "dist/$artifactName-${config.modLoader.name.lowercase()}-${config.minecraftVersion}.jar" > "dist/$artifactName-mod.jar.sha256"

      - name: Upload Mod Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName-mod
          path: dist/*
          if-no-files-found: error

      - name: Publish GitHub Release
        env:
          GH_TOKEN: __S__{{ secrets.GITHUB_TOKEN }}
        run: |
          TAG="v1.0.__S__{{ github.run_number }}"
          gh release create "__S__TAG" dist/* --title "$artifactName __S__TAG" --notes "${config.modLoader.label} Mod for MC ${config.minecraftVersion} (Java ${toolchain.javaVersion})" --clobber || gh release upload "__S__TAG" dist/* --clobber
            """.trimIndent()

            BuildMode.GODOT_GAME -> """
name: Export $artifactName (Godot 4 Android APK)

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  export-godot-android:
    runs-on: ubuntu-latest
    env:
      GODOT_VERSION: "4.3"
      ANDROID_COMPILE_SDK: "34"
      ANDROID_BUILD_TOOLS: "34.0.0"
      ANDROID_NDK_VERSION: "25.2.9519653"
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: "17"
          distribution: "temurin"

      - name: Setup Android SDK & NDK
        uses: android-actions/setup-android@v3

      - name: Install Android Build Tools & NDK
        run: |
          yes | sdkmanager --licenses || true
          sdkmanager "platform-tools" "platforms;android-__S__{ANDROID_COMPILE_SDK}" "build-tools;__S__{ANDROID_BUILD_TOOLS}" "ndk;__S__{ANDROID_NDK_VERSION}"

      - name: Cache Godot 4 Headless & Export Templates
        id: godot_cache
        uses: actions/cache@v4
        with:
          path: |
            .ci-godot
            ~/.local/share/godot/export_templates
          key: godot-4.3-stable-android-v1

      - name: Install Godot 4.3 Headless & Android Export Templates
        if: steps.godot_cache.outputs.cache-hit != 'true'
        run: |
          mkdir -p .ci-godot ~/.local/share/godot/export_templates/4.3.stable
          curl -fsSL -o /tmp/godot.zip "https://github.com/godotengine/godot/releases/download/4.3-stable/Godot_v4.3-stable_linux.x86_64.zip"
          unzip -q /tmp/godot.zip -d .ci-godot
          mv .ci-godot/Godot_v4.3-stable_linux.x86_64 .ci-godot/godot
          chmod +x .ci-godot/godot
          curl -fsSL -o /tmp/templates.tpz "https://github.com/godotengine/godot/releases/download/4.3-stable/Godot_v4.3-stable_export_templates.tpz"
          unzip -q /tmp/templates.tpz -d /tmp/godot_tpl
          mv /tmp/godot_tpl/templates/* ~/.local/share/godot/export_templates/4.3.stable/
          rm -rf /tmp/godot.zip /tmp/templates.tpz /tmp/godot_tpl

      - name: Restore Persistent Fallback Keystore
        if: __S__{{ secrets.KEYSTORE_BASE64 == '' }}
        uses: actions/cache@v4
        with:
          path: .ci-signing/release.keystore
          key: $artifactName-godot-keystore-v1

      - name: Configure Persistent Signing Keystore
        env:
          KEYSTORE_BASE64: __S__{{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: __S__{{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: __S__{{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: __S__{{ secrets.KEY_PASSWORD }}
        run: |
          mkdir -p .ci-signing ~/.config/godot
          KS="__S__GITHUB_WORKSPACE/.ci-signing/release.keystore"
          if [ -n "__S__KEYSTORE_BASE64" ]; then
            echo "__S__KEYSTORE_BASE64" | base64 --decode > "__S__KS"
            USER_VAL="__S__{KEY_ALIAS:-vortexgame}"
            PASS_VAL="__S__{KEY_PASSWORD:-vortexgame2025}"
          else
            if [ ! -f "__S__KS" ]; then
              keytool -genkeypair -v -keystore "__S__KS" -storetype PKCS12 -alias vortexgame \
                -storepass vortexgame2025 -keypass vortexgame2025 -keyalg RSA -keysize 2048 -validity 10000 \
                -dname "CN=$artifactName, O=VortexStudio, C=US"
            fi
            USER_VAL="vortexgame"
            PASS_VAL="vortexgame2025"
          fi
          echo "GODOT_ANDROID_KEYSTORE_RELEASE_PATH=__S__KS" >> "__S__GITHUB_ENV"
          echo "GODOT_ANDROID_KEYSTORE_RELEASE_USER=__S__USER_VAL" >> "__S__GITHUB_ENV"
          echo "GODOT_ANDROID_KEYSTORE_RELEASE_PASSWORD=__S__PASS_VAL" >> "__S__GITHUB_ENV"
          cat <<EOF > ~/.config/godot/editor_settings-4.tres
          [gd_resource type="EditorSettings" format=3]
          [resource]
          export/android/android_sdk_path = "__S__ANDROID_HOME"
          export/android/debug_keystore = "__S__KS"
          export/android/debug_keystore_user = "__S__USER_VAL"
          export/android/debug_keystore_pass = "__S__PASS_VAL"
          EOF

      - name: Import & Export Godot 4 Android APK
        run: |
          mkdir -p build/android
          ./.ci-godot/godot --headless --path . --import || true
          ./.ci-godot/godot --headless --path . --export-release "Android" "build/android/$apkFile"
          test -s "build/android/$apkFile"
          sha256sum "build/android/$apkFile" > "build/android/$apkFile.sha256"

      - name: Upload Godot Android APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName-apk
          path: build/android/$apkFile
          if-no-files-found: error

      - name: Publish GitHub Release
        env:
          GH_TOKEN: __S__{{ secrets.GITHUB_TOKEN }}
        run: |
          TAG="v1.0.__S__{{ github.run_number }}"
          gh release create "__S__TAG" "build/android/$apkFile" "build/android/$apkFile.sha256" --title "$artifactName __S__TAG" --notes "Godot 4.3 Android Export (${config.godotPreset.label}, ${config.godotGraphicsTier.shortLabel} tier)" --clobber || gh release upload "__S__TAG" "build/android/$apkFile" "build/android/$apkFile.sha256" --clobber
            """.trimIndent()

            BuildMode.SCRIPT -> """
name: Verify & Package $artifactName (${config.scriptRuntime.label})

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  verify-script:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up Python
        uses: actions/setup-python@v5
        with:
          python-version: "3.12"

      - name: Set up Node.js
        uses: actions/setup-node@v4
        with:
          node-version: "20"

      - name: Validate Scripts & Run Tests
        run: |
          mkdir -p dist
          if [ -f requirements.txt ]; then
            pip install -r requirements.txt
          fi
          find . -maxdepth 3 -name "*.py" -print0 | xargs -0 -r python3 -m py_compile
          if [ -f package.json ]; then
            npm ci || npm install
            npm test --if-present
          fi
          find . -maxdepth 3 -name "*.js" -print0 | xargs -0 -r node --check
          find . -maxdepth 3 -name "*.sh" -print0 | xargs -0 -r bash -n
          if command -v pytest >/dev/null 2>&1 && find . -maxdepth 3 -name "test_*.py" | grep -q .; then
            pytest -q
          fi
          tar -czf "dist/$artifactName-bundle.tar.gz" --exclude=.git --exclude=dist .
          sha256sum "dist/$artifactName-bundle.tar.gz" > "dist/$artifactName-bundle.tar.gz.sha256"

      - name: Upload Script Bundle
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName-script
          path: dist/*
          if-no-files-found: error

      - name: Publish GitHub Release
        env:
          GH_TOKEN: __S__{{ secrets.GITHUB_TOKEN }}
        run: |
          TAG="v1.0.__S__{{ github.run_number }}"
          gh release create "__S__TAG" dist/* --title "$artifactName __S__TAG" --notes "${config.scriptRuntime.label} Automation Bundle" --clobber || gh release upload "__S__TAG" dist/* --clobber
            """.trimIndent()

            BuildMode.ANDROID_APP, BuildMode.MY_EDITION -> """
name: Build $artifactName Android APK

on:
  push:
    branches: [ "main", "master" ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: "17"
          distribution: "temurin"

      - name: Set up Gradle 8.9
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.9"

      - name: Restore Persistent Fallback Keystore
        if: __S__{{ secrets.KEYSTORE_BASE64 == '' }}
        uses: actions/cache@v4
        with:
          path: .ci-signing/release.keystore
          key: $artifactName-android-keystore-v1

      - name: Configure Persistent Signing Keystore
        env:
          KEYSTORE_BASE64: __S__{{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: __S__{{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: __S__{{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: __S__{{ secrets.KEY_PASSWORD }}
        run: |
          mkdir -p .ci-signing
          KS="__S__GITHUB_WORKSPACE/.ci-signing/release.keystore"
          if [ -n "__S__KEYSTORE_BASE64" ]; then
            echo "__S__KEYSTORE_BASE64" | base64 --decode > "__S__KS"
            echo "KEYSTORE_PASSWORD=__S__{KEYSTORE_PASSWORD:-vortexstudio2025}" >> "__S__GITHUB_ENV"
            echo "KEY_ALIAS=__S__{KEY_ALIAS:-vortexstudio}" >> "__S__GITHUB_ENV"
            echo "KEY_PASSWORD=__S__{KEY_PASSWORD:-vortexstudio2025}" >> "__S__GITHUB_ENV"
          else
            if [ ! -f "__S__KS" ]; then
              keytool -genkeypair -v -keystore "__S__KS" -storetype PKCS12 -alias vortexstudio \
                -storepass vortexstudio2025 -keypass vortexstudio2025 -keyalg RSA -keysize 2048 -validity 10000 \
                -dname "CN=$artifactName, O=VortexStudio, C=US"
            fi
            echo "KEYSTORE_PASSWORD=vortexstudio2025" >> "__S__GITHUB_ENV"
            echo "KEY_ALIAS=vortexstudio" >> "__S__GITHUB_ENV"
            echo "KEY_PASSWORD=vortexstudio2025" >> "__S__GITHUB_ENV"
          fi
          echo "KEYSTORE_FILE=__S__KS" >> "__S__GITHUB_ENV"

      - name: Build Signed Release APK
        run: |
          if [ ! -f gradlew ]; then
            gradle wrapper --gradle-version 8.9
          fi
          chmod +x gradlew
          ./gradlew assembleRelease --no-daemon --stacktrace
          APK_PATH=__S__(find app/build/outputs/apk/release -name "*.apk" | head -n 1)
          if [ -z "__S__APK_PATH" ] || [ ! -f "__S__APK_PATH" ]; then
            echo "Release APK not found."
            exit 1
          fi
          mkdir -p dist
          cp "__S__APK_PATH" "dist/$apkFile"
          sha256sum "dist/$apkFile" > "dist/$apkFile.sha256"

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: $artifactName-apk
          path: dist/$apkFile
          if-no-files-found: error

      - name: Publish GitHub Release
        env:
          GH_TOKEN: __S__{{ secrets.GITHUB_TOKEN }}
        run: |
          TAG="v1.0.__S__{{ github.run_number }}"
          gh release create "__S__TAG" "dist/$apkFile" "dist/$apkFile.sha256" --title "$artifactName __S__TAG" --notes "${mode.label} Release APK" --clobber || gh release upload "__S__TAG" "dist/$apkFile" "dist/$apkFile.sha256" --clobber
            """.trimIndent()
        }

        return rawTemplate.replace("__S__", "$")
    }

    fun generateGodotExportPresetsCfg(
        repoName: String,
        config: WorkspaceBuildConfig = WorkspaceBuildConfig()
    ): String {
        val appName = sanitizeArtifactBase(repoName)
        val pkgSuffix = sanitizePackageSuffix(repoName)
        val rendererNote = if (config.godotGraphicsTier == GodotGraphicsTier.LOW) "gl_compatibility" else "mobile"
        return """
[preset.0]

name="Android"
platform="Android"
runnable=true
dedicated_server=false
custom_features=""
export_filter="all_resources"
include_filter=""
exclude_filter=""
export_path="build/android/$appName.apk"
encryption_include_filters=""
encryption_exclude_filters=""
encrypt_pck=false
encrypt_directory=false

[preset.0.options]

custom_template/debug=""
custom_template/release=""
gradle_build/use_gradle_build=false
gradle_build/export_format=0
gradle_build/min_sdk="24"
gradle_build/target_sdk="34"
architectures/armeabi-v7a=true
architectures/arm64-v8a=true
architectures/x86=false
architectures/x86_64=false
version/code=1
version/name="1.0.0"
package/unique_name="com.vortexstudio.$pkgSuffix"
package/name="$appName"
package/signed=true
screen/immersive_mode=true
screen/support_small=true
screen/support_normal=true
screen/support_large=true
screen/support_xlarge=true
graphics/opengl_debug=false
keystore/debug=""
keystore/debug_user=""
keystore/debug_password=""
keystore/release=""
keystore/release_user=""
keystore/release_password=""
permissions/internet=true
permissions/access_network_state=true
# Target renderer hint: $rendererNote
        """.trimIndent()
    }

    fun sanitizePackageSuffix(repoName: String): String {
        return repoName.substringAfterLast("/")
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "vortexapp" }
            .take(24)
    }

    fun sanitizeArtifactBase(repoName: String): String {
        return repoName.substringAfterLast("/")
            .replace(Regex("[^A-Za-z0-9_-]"), "")
            .ifBlank { "VortexApp" }
    }
}
