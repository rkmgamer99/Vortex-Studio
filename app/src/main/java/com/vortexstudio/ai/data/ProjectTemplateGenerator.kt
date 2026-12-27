package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.WorkspaceBuildConfig

object ProjectTemplateGenerator {

    fun sanitizePackageSuffix(name: String): String {
        val clean = name.lowercase().replace(Regex("[^a-z0-9]"), "")
        return if (clean.isBlank()) "project" else clean
    }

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
}
