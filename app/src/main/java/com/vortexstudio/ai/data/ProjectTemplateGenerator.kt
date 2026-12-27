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
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = config.minecraftVersion,
            javaRuntime = config.selectedJavaRuntime,
            universalMode = config.universalMode
        )
        val toolchainSummary = "Java ${toolchain.javaVersion} (bytecode release ${toolchain.bytecodeTarget}) with Gradle ${toolchain.gradleVersion}"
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

            BuildMode.PLUGIN -> if (config.universalMode) {
                """
                    REQUIRED UNIVERSAL MULTI-VERSION MINECRAFT PLUGIN ARCHITECTURE & CI:
                    - Target ${config.pluginPlatform.label} in UNIVERSAL MODE (broad multi-version compatibility across Minecraft 1.16.5 – 1.21.11 / 26.x).
                    - Use conservative, cross-version-safe Bukkit/Spigot/Paper APIs, runtime version detection/reflection adapters for version-specific hooks (materials, sounds, particles, chat components), and declare api-version: '1.16' in plugin.yml for wide compatibility.
                    - Do NOT rely on NMS internals or removed experimental APIs that break across MC versions.
                    - Compile with $toolchainSummary so the JAR runs seamlessly on Java 17, 21, and 25 servers.
                    - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}", distribution: "temurin") and gradle/actions/setup-gradle@v4 (gradle-version: "${toolchain.gradleVersion}") that builds the JAR, uploads it via actions/upload-artifact@v4, and attaches it to a GitHub Release.
                """.trimIndent()
            } else {
                """
                    REQUIRED TARGETED MINECRAFT PLUGIN ARCHITECTURE & CI:
                    - Target ${config.pluginPlatform.label} for Minecraft ${config.minecraftVersion}.
                    - Configure plugin.yml with valid main class, name, version, and matching api-version.
                    - Compile with $toolchainSummary.
                    - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}", distribution: "temurin") and gradle/actions/setup-gradle@v4 (gradle-version: "${toolchain.gradleVersion}") that builds the JAR, uploads it via actions/upload-artifact@v4, and attaches it to a GitHub Release.
                """.trimIndent()
            }

            BuildMode.MOD -> if (config.universalMode) {
                """
                    REQUIRED UNIVERSAL MINECRAFT MOD ARCHITECTURE & CI:
                    - Target ${mode.targetTag} in UNIVERSAL MODE for Minecraft ${config.minecraftVersion} with clean, version-safe hooks.
                    - Compile with $toolchainSummary.
                    - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}", distribution: "temurin") and gradle/actions/setup-gradle@v4 (gradle-version: "${toolchain.gradleVersion}") that builds the mod JAR, uploads it via actions/upload-artifact@v4, and attaches it to a GitHub Release.
                """.trimIndent()
            } else {
                """
                    REQUIRED TARGETED MINECRAFT MOD ARCHITECTURE & CI:
                    - Target ${mode.targetTag} for Minecraft ${config.minecraftVersion}.
                    - Compile with $toolchainSummary.
                    - Generate .github/workflows/build.yml with actions/setup-java@v4 (java-version: "${toolchain.javaVersion}", distribution: "temurin") and gradle/actions/setup-gradle@v4 (gradle-version: "${toolchain.gradleVersion}") that builds the mod JAR, uploads it via actions/upload-artifact@v4, and attaches it to a GitHub Release.
                """.trimIndent()
            }

            BuildMode.SCRIPT -> """
                REQUIRED SCRIPT & AUTOMATION PACKAGING & CI:
                - Target ${mode.targetTag} with clean CLI entrypoints, dependency manifest (requirements.txt / package.json if needed), and clear README usage instructions.
                - Generate .github/workflows/build.yml that validates/lints the script, packages release archives, uploads artifacts via actions/upload-artifact@v4, and creates a GitHub Release.
            """.trimIndent()
        }
    }
}
