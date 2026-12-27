plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val dynamicVersionCode: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
val keystorePath: String? = System.getenv("KEYSTORE_FILE")
val hasFixedKeystore: Boolean = !keystorePath.isNullOrBlank() && file(keystorePath).exists()

android {
    namespace = "com.vortexstudio.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vortexstudio.ai"
        minSdk = 24
        targetSdk = 35
        versionCode = dynamicVersionCode
        versionName = "1.0.$dynamicVersionCode"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("fixed") {
            if (hasFixedKeystore) {
                storeFile = file(keystorePath!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasFixedKeystore) {
                signingConfig = signingConfigs.getByName("fixed")
            }
        }
        debug {
            isMinifyEnabled = false
            if (hasFixedKeystore) {
                signingConfig = signingConfigs.getByName("fixed")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}

val repairSources by tasks.registering {
    val srcDir = project.file("src/main/java")
    val baseDir = project.projectDir
    doLast {
        if (!srcDir.exists()) return@doLast

        val funRegex = Regex("""(?m)^\s*(?:(?:public|internal)\s+)?fun\s+\w+\s*\(""")
        val promptParamRegex = Regex("""\bprompt\s*:\s*String\??(?=\s*[,)])""")

        fun patchTopLevelPrompt(source: String): String {
            val sb = StringBuilder(source.length + 128)
            var cursor = 0
            val matches = funRegex.findAll(source).toList()
            for (match in matches) {
                if (match.range.first < cursor) continue
                val openIdx = match.range.last
                sb.append(source, cursor, openIdx + 1)
                var i = openIdx + 1
                var depth = 1
                while (i < source.length && depth > 0) {
                    val ch = source[i]
                    if (depth == 1 && ch == 'p') {
                        val m = promptParamRegex.find(source, i)?.takeIf { it.range.first == i }
                        if (m != null) {
                            sb.append(m.value).append(" = _uiState.value.promptInput")
                            i = m.range.last + 1
                            continue
                        }
                    }
                    if (ch == '(') depth++
                    else if (ch == ')') depth--
                    sb.append(ch)
                    i++
                }
                cursor = i
            }
            sb.append(source, cursor, source.length)
            return sb.toString()
        }

        srcDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { ktFile ->
                val original = ktFile.readText(Charsets.UTF_8)
                var updated = original.replace("Icons.rounded.", "Icons.Rounded.")
                if (ktFile.name == "VortexViewModel.kt") {
                    updated = patchTopLevelPrompt(updated)
                }
                if (updated != original) {
                    ktFile.writeText(updated, Charsets.UTF_8)
                    logger.lifecycle("Repaired Kotlin source: ${ktFile.relativeTo(baseDir)}")
                }
            }
    }
}

tasks.matching {
    it.name == "preBuild" || (it.name.startsWith("compile") && it.name.endsWith("Kotlin"))
}.configureEach {
    dependsOn(repairSources)
}
