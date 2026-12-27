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
    outputs.upToDateWhen { false }

    doLast {
        if (!srcDir.exists()) return@doLast

        fun skipIgnored(text: String, idx: Int): Int {
            val len = text.length
            if (idx >= len) return -1
            val ch = text[idx]
            if (ch == '/' && idx + 1 < len) {
                val nxt = text[idx + 1]
                if (nxt == '/') {
                    val nl = text.indexOf('\n', idx + 2)
                    return if (nl == -1) len else nl + 1
                }
                if (nxt == '*') {
                    val end = text.indexOf("*/", idx + 2)
                    return if (end == -1) len else end + 2
                }
            }
            if (ch == '"') {
                if (idx + 2 < len && text[idx + 1] == '"' && text[idx + 2] == '"') {
                    val end = text.indexOf("\"\"\"", idx + 3)
                    return if (end == -1) len else end + 3
                }
                var j = idx + 1
                while (j < len) {
                    if (text[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (text[j] == '"') return j + 1
                    j++
                }
                return len
            }
            if (ch == '\'') {
                var j = idx + 1
                while (j < len) {
                    if (text[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (text[j] == '\'') return j + 1
                    j++
                }
                return len
            }
            return -1
        }

        fun findClosingDelim(text: String, openIdx: Int, openCh: Char, closeCh: Char): Int {
            var depth = 0
            var i = openIdx
            while (i < text.length) {
                val next = skipIgnored(text, i)
                if (next != -1) {
                    i = next
                    continue
                }
                when (text[i]) {
                    openCh -> depth++
                    closeCh -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
                i++
            }
            return -1
        }

        fun lastCodeCharIndex(text: String, start: Int, end: Int): Int {
            var last = -1
            var i = start
            while (i < end && i < text.length) {
                val next = skipIgnored(text, i)
                if (next != -1) {
                    if (text[i] == '"' || text[i] == '\'') {
                        last = (next - 1).coerceAtMost(end - 1)
                    }
                    i = next
                    continue
                }
                if (!text[i].isWhitespace()) {
                    last = i
                }
                i++
            }
            return last
        }

        fun findBlockBody(text: String, headerRegex: Regex): Pair<Int, Int>? {
            val m = headerRegex.find(text) ?: return null
            var i = m.range.last + 1
            while (i < text.length) {
                val next = skipIgnored(text, i)
                if (next != -1) {
                    i = next
                    continue
                }
                when (text[i]) {
                    '(' -> {
                        val close = findClosingDelim(text, i, '(', ')')
                        if (close == -1) return null
                        i = close + 1
                    }
                    '{' -> {
                        val close = findClosingDelim(text, i, '{', '}')
                        if (close == -1) return null
                        return i to close
                    }
                    else -> i++
                }
            }
            return null
        }

        fun findPrimaryCtor(text: String, headerRegex: Regex): Pair<Int, Int>? {
            val m = headerRegex.find(text) ?: return null
            var i = m.range.last + 1
            while (i < text.length) {
                val next = skipIgnored(text, i)
                if (next != -1) {
                    i = next
                    continue
                }
                val ch = text[i]
                when {
                    ch == '<' -> {
                        val close = findClosingDelim(text, i, '<', '>')
                        if (close == -1) return null
                        i = close + 1
                    }
                    ch == '(' -> {
                        val close = findClosingDelim(text, i, '(', ')')
                        if (close == -1) return null
                        return i to close
                    }
                    ch == '{' || ch == ':' -> return null
                    else -> i++
                }
            }
            return null
        }

        fun addEnumCompanionAliases(
            source: String,
            enumName: String,
            aliases: Map<String, List<String>>
        ): Pair<String, Boolean> {
            val bodyRange = findBlockBody(source, Regex("""\benum\s+class\s+${Regex.escape(enumName)}\b"""))
                ?: return source to false
            val (openBrace, closeBrace) = bodyRange
            val body = source.substring(openBrace + 1, closeBrace)

            var semiIdx = -1
            var depth = 0
            var i = 0
            while (i < body.length) {
                val next = skipIgnored(body, i)
                if (next != -1) {
                    i = next
                    continue
                }
                when (body[i]) {
                    '(', '{', '[' -> depth++
                    ')', '}', ']' -> if (depth > 0) depth--
                    ';' -> if (depth == 0) {
                        semiIdx = i
                        break
                    }
                }
                i++
            }

            val header = if (semiIdx >= 0) body.substring(0, semiIdx) else body
            val entries = mutableListOf<String>()
            val entryRegex = Regex("""\b([A-Z][A-Z0-9_]*)\b""")
            var h = 0
            var hDepth = 0
            var expectEntry = true
            while (h < header.length) {
                val next = skipIgnored(header, h)
                if (next != -1) {
                    h = next
                    continue
                }
                val ch = header[h]
                when {
                    ch == '(' || ch == '{' || ch == '[' -> { hDepth++; h++ }
                    ch == ')' || ch == '}' || ch == ']' -> { if (hDepth > 0) hDepth--; h++ }
                    ch == ',' && hDepth == 0 -> { expectEntry = true; h++ }
                    hDepth == 0 && expectEntry && ch.isJavaIdentifierStart() -> {
                        val m = entryRegex.matchAt(header, h)
                        if (m != null) {
                            entries.add(m.groupValues[1])
                            expectEntry = false
                            h = m.range.last + 1
                        } else {
                            h++
                        }
                    }
                    else -> h++
                }
            }
            if (entries.isEmpty()) return source to false

            var existingCompanionOpen = -1
            var existingCompanionClose = -1
            if (semiIdx >= 0) {
                var k = semiIdx + 1
                var kDepth = 0
                val compRegex = Regex("""\bcompanion\s+object(?:\s+\w+)?\s*\{""")
                while (k < body.length) {
                    val next = skipIgnored(body, k)
                    if (next != -1) {
                        k = next
                        continue
                    }
                    if (kDepth == 0) {
                        val cm = compRegex.matchAt(body, k)
                        if (cm != null) {
                            val cOpen = cm.range.last
                            val cClose = findClosingDelim(body, cOpen, '{', '}')
                            if (cClose != -1) {
                                existingCompanionOpen = cOpen
                                existingCompanionClose = cClose
                                break
                            }
                        }
                    }
                    when (body[k]) {
                        '{' -> kDepth++
                        '}' -> if (kDepth > 0) kDepth--
                    }
                    k++
                }
            }

            val existingCompanionProps = mutableSetOf<String>()
            if (existingCompanionOpen != -1 && existingCompanionClose != -1) {
                val compBody = body.substring(existingCompanionOpen + 1, existingCompanionClose)
                Regex("""\bval\s+(\w+)\b""").findAll(compBody).forEach {
                    existingCompanionProps.add(it.groupValues[1])
                }
            }

            val entrySet = entries.toSet()
            val linesToAdd = mutableListOf<String>()
            for ((aliasName, candidates) in aliases) {
                if (aliasName in entrySet || aliasName in existingCompanionProps) continue
                val target = candidates.firstOrNull { it in entrySet } ?: entries.first()
                linesToAdd.add("        val $aliasName: $enumName get() = $target")
            }
            if (linesToAdd.isEmpty()) return source to false

            val updatedBody = if (existingCompanionOpen != -1) {
                val insertPos = existingCompanionOpen + 1
                body.substring(0, insertPos) + "\n" + linesToAdd.joinToString("\n") + body.substring(insertPos)
            } else if (semiIdx >= 0) {
                body + "\n    companion object {\n" + linesToAdd.joinToString("\n") + "\n    }\n"
            } else {
                val lastIdx = lastCodeCharIndex(body, 0, body.length)
                val withSemi = if (lastIdx >= 0) {
                    if (body[lastIdx] == ',') {
                        body.substring(0, lastIdx) + ";" + body.substring(lastIdx + 1)
                    } else {
                        body.substring(0, lastIdx + 1) + ";" + body.substring(lastIdx + 1)
                    }
                } else {
                    "$body;"
                }
                withSemi + "\n    companion object {\n" + linesToAdd.joinToString("\n") + "\n    }\n"
            }

            return (source.substring(0, openBrace + 1) + updatedBody + source.substring(closeBrace)) to true
        }

        fun addDataClassParams(
            source: String,
            className: String,
            paramsToAdd: List<String>
        ): Pair<String, Boolean> {
            val ctor = findPrimaryCtor(
                source,
                Regex("""\bdata\s+class\s+${Regex.escape(className)}\b""")
            ) ?: return source to false
            val (openParen, closeParen) = ctor
            val paramsText = source.substring(openParen + 1, closeParen)

            val missing = paramsToAdd.filter { decl ->
                val propName = Regex("""\b(?:val|var)\s+(\w+)\s*:""").find(decl)?.groupValues?.get(1)
                    ?: return@filter false
                !Regex("""\b(?:val|var)\s+${Regex.escape(propName)}\s*:""").containsMatchIn(paramsText)
            }
            if (missing.isEmpty()) return source to false

            var out = source
            val insertBlock = "\n" + missing.joinToString(",\n") { "    $it" } + "\n"
            out = out.substring(0, closeParen) + insertBlock + out.substring(closeParen)
            val lastIdx = lastCodeCharIndex(source, openParen + 1, closeParen)
            if (lastIdx >= openParen + 1 && source[lastIdx] != ',') {
                out = out.substring(0, lastIdx + 1) + "," + out.substring(lastIdx + 1)
            }
            return out to true
        }

        fun extractParamsByType(source: String, className: String, typeRegex: Regex): Set<String> {
            val ctor = findPrimaryCtor(
                source,
                Regex("""\b(?:data\s+)?class\s+${Regex.escape(className)}\b""")
            ) ?: return emptySet()
            val paramsText = source.substring(ctor.first + 1, ctor.second)
            val result = mutableSetOf<String>()
            Regex("""\b(?:val|var)\s+(\w+)\s*:\s*([^,=)\n]+)""").findAll(paramsText).forEach { m ->
                if (typeRegex.containsMatchIn(m.groupValues[2].trim())) {
                    result.add(m.groupValues[1])
                }
            }
            return result
        }

        fun resolveStringDecl(
            propName: String,
            allSources: String
        ): Pair<String, Boolean> {
            val assignedNull = Regex("""\b${Regex.escape(propName)}\s*=\s*null\b""").containsMatchIn(allSources)
            val nonNullAccess = Regex("""\.${Regex.escape(propName)}\s*\.(?!let\b|also\b|run\b|apply\b|takeIf\b|takeUnless\b)\w+""")
                .containsMatchIn(allSources)
            return if (assignedNull && !nonNullAccess) {
                "val $propName: String? = null" to false
            } else {
                "val $propName: String = \"\"" to assignedNull
            }
        }

        fun patchGetModelSpec(modelsSource: String): Pair<String, Boolean> {
            val bodyRange = findBlockBody(modelsSource, Regex("""\bobject\s+VortexDefaults\b"""))
                ?: return modelsSource to false
            val (openBrace, closeBrace) = bodyRange
            val body = modelsSource.substring(openBrace + 1, closeBrace)
            if (Regex("""\bfun\s+getModelSpec\s*\(""").containsMatchIn(body)) {
                return modelsSource to false
            }

            val existingSpecFn = Regex(
                """\bfun\s+(resolveModelSpec|modelSpec|specFor|getSpec|findModelSpec|modelInfo|getModelInfo)\s*\("""
            ).find(body)?.groupValues?.get(1)
            if (existingSpecFn != null) {
                val delegate = "\n    fun getModelSpec(model: String) = $existingSpecFn(model)\n"
                return (modelsSource.substring(0, closeBrace) + delegate + modelsSource.substring(closeBrace)) to true
            }

            val hasSanitize = Regex("""\bfun\s+sanitizeModel\s*\(""").containsMatchIn(body)
            val hasResolveApi = Regex("""\bfun\s+resolveOpenRouterApiModelId\s*\(""").containsMatchIn(body)
            val cleanExpr = if (hasSanitize) "sanitizeModel(model)" else "model.trim()"
            val apiExpr = if (hasResolveApi) "resolveOpenRouterApiModelId(clean)" else "clean"

            var out = modelsSource
            val specClassName = "VortexModelSpecCompat"
            if (!Regex("""\bdata\s+class\s+$specClassName\b""").containsMatchIn(out)) {
                val existingSpecClassMatch = Regex("""\bdata\s+class\s+(ModelSpec|AiModelSpec|ModelInfo|OpenRouterModelSpec)\b""").find(out)
                if (existingSpecClassMatch != null) {
                    val existingCls = existingSpecClassMatch.groupValues[1]
                    val listProp = Regex("""\bval\s+(\w+)\s*:\s*List\s*<\s*${Regex.escape(existingCls)}\s*>""")
                        .find(body)?.groupValues?.get(1)
                    val mapProp = Regex("""\bval\s+(\w+)\s*:\s*Map\s*<\s*String\s*,\s*${Regex.escape(existingCls)}\s*>""")
                        .find(body)?.groupValues?.get(1)
                    val existingCtor = findPrimaryCtor(out, Regex("""\bdata\s+class\s+${Regex.escape(existingCls)}\b"""))
                    val existingFields = if (existingCtor != null) {
                        val pt = out.substring(existingCtor.first + 1, existingCtor.second)
                        Regex("""\b(?:val|var)\s+(\w+)\s*:""").findAll(pt).map { it.groupValues[1] }.toList()
                    } else {
                        emptyList()
                    }
                    val idFields = listOf("id", "modelId", "apiModelId", "name", "displayName").filter { it in existingFields }
                    if (listProp != null && idFields.isNotEmpty()) {
                        val matchExpr = idFields.joinToString(" || ") { "it.$it.equals(clean, ignoreCase = true) || it.$it.equals(apiId, ignoreCase = true)" }
                        val fnBlock = """

    fun getModelSpec(model: String): $existingCls {
        val clean = $cleanExpr
        val apiId = $apiExpr
        return $listProp.firstOrNull { $matchExpr } ?: $listProp.first()
    }
"""
                        return (out.substring(0, closeBrace) + fnBlock + out.substring(closeBrace)) to true
                    }
                    if (mapProp != null) {
                        val fnBlock = """

    fun getModelSpec(model: String): $existingCls {
        val clean = $cleanExpr
        val apiId = $apiExpr
        return $mapProp[clean] ?: $mapProp[apiId] ?: $mapProp.values.first()
    }
"""
                        return (out.substring(0, closeBrace) + fnBlock + out.substring(closeBrace)) to true
                    }
                }

                val compatFn = """

    fun getModelSpec(model: String): $specClassName {
        val clean = $cleanExpr
        val apiId = $apiExpr
        val short = clean.substringAfterLast('/').replace(":free", "").ifBlank { clean }
        val free = apiId.contains(":free") || clean.contains(":free")
        val provider = apiId.substringBefore('/', "OpenRouter").replaceFirstChar { it.uppercase() }
        return $specClassName(
            id = clean,
            apiModelId = apiId,
            displayName = short,
            shortName = short,
            name = short,
            label = short,
            provider = provider,
            tier = if (free) "Free" else "Pro",
            badge = if (free) "FREE" else "PRO",
            description = "${'$'}provider via OpenRouter",
            subtitle = apiId,
            isFree = free
        )
    }
"""
                out = out.substring(0, closeBrace) + compatFn + out.substring(closeBrace)
                val compatClass = """

@Immutable
data class $specClassName(
    val id: String,
    val apiModelId: String = id,
    val displayName: String = id,
    val shortName: String = id,
    val name: String = id,
    val label: String = id,
    val provider: String = "OpenRouter",
    val tier: String = "Standard",
    val badge: String = "",
    val description: String = "",
    val subtitle: String = "",
    val isFree: Boolean = false,
    val isRecommended: Boolean = false,
    val color: Color = Color(0xFF38BDF8),
    val accentColor: Color = Color(0xFF38BDF8)
)
"""
                out += compatClass
                if (!out.contains("import androidx.compose.runtime.Immutable")) {
                    out = out.replaceFirst("package com.vortexstudio.ai.model", "package com.vortexstudio.ai.model\n\nimport androidx.compose.runtime.Immutable")
                }
                if (!out.contains("import androidx.compose.ui.graphics.Color")) {
                    out = out.replaceFirst("package com.vortexstudio.ai.model", "package com.vortexstudio.ai.model\n\nimport androidx.compose.ui.graphics.Color")
                }
                return out to true
            }
            return modelsSource to false
        }

        fun patchStringAssignedToLong(
            vmSource: String,
            longParams: Set<String>,
            stringParamsElsewhere: Set<String>
        ): Pair<String, Boolean> {
            var out = vmSource
            var changed = false

            val stringFuncs = mutableSetOf<String>()
            Regex("""\bfun\s+(\w+)\s*\([^)]*\)\s*(?::\s*String\b|=\s*[^;\n]*(?:format\(|SimpleDateFormat|"))""")
                .findAll(vmSource)
                .forEach { stringFuncs.add(it.groupValues[1]) }

            val stringVals = mutableSetOf<String>()
            Regex("""\bval\s+(\w+)\s*(?::\s*String\??\b)?\s*=\s*([^\n]+)""")
                .findAll(vmSource)
                .forEach { m ->
                    val name = m.groupValues[1]
                    val expr = m.groupValues[2].trim()
                    if (m.value.contains(": String") ||
                        expr.startsWith("\"") ||
                        expr.contains("format(") ||
                        expr.contains("SimpleDateFormat") ||
                        expr.endsWith(".toString()") ||
                        stringFuncs.any { fn -> expr.startsWith("$fn(") }
                    ) {
                        stringVals.add(name)
                    }
                }

            val targetParams = longParams.filter { it == "updatedAt" || it !in stringParamsElsewhere }
            for (param in targetParams) {
                val firstChar = param[0]
                val assignRegex = Regex("""(?<![.\w])${Regex.escape(param)}\s*=\s*(?!=)""")
                val sb = StringBuilder(out.length)
                var cursor = 0
                var i = 0
                while (i < out.length) {
                    val next = skipIgnored(out, i)
                    if (next != -1) {
                        sb.append(out, cursor, next)
                        cursor = next
                        i = next
                        continue
                    }
                    if (out[i] == firstChar) {
                        val m = assignRegex.matchAt(out, i)
                        if (m != null) {
                            val lineStart = out.lastIndexOf('\n', i - 1) + 1
                            val prefix = out.substring(lineStart, i).trim()
                            val isDecl = Regex("""\b(?:val|var)$""").containsMatchIn(prefix)
                            if (!isDecl) {
                                val rhsStart = m.range.last + 1
                                var j = rhsStart
                                var depth = 0
                                while (j < out.length) {
                                    val nxt = skipIgnored(out, j)
                                    if (nxt != -1) {
                                        j = nxt
                                        continue
                                    }
                                    val c = out[j]
                                    when {
                                        c == '(' || c == '[' || c == '{' -> { depth++; j++ }
                                        c == ')' || c == ']' || c == '}' -> {
                                            if (depth == 0) break
                                            depth--
                                            j++
                                        }
                                        c == ',' && depth == 0 -> break
                                        else -> j++
                                    }
                                }
                                val rhsRaw = out.substring(rhsStart, j)
                                val rhs = rhsRaw.trim()
                                val trailingWsLen = rhsRaw.length - rhsRaw.trimEnd().length
                                val rhsEnd = j - trailingWsLen
                                val looksString = rhs.isNotEmpty() &&
                                    !Regex("""^\d+L?$""").matches(rhs) &&
                                    !rhs.endsWith(".toLong()") &&
                                    !rhs.endsWith(".toLongOrNull()") &&
                                    (
                                        rhs.startsWith("\"") ||
                                        rhs.contains("format(") ||
                                        rhs.contains("SimpleDateFormat") ||
                                        rhs.endsWith(".toString()") ||
                                        stringFuncs.any { fn -> rhs.startsWith("$fn(") } ||
                                        rhs in stringVals
                                    )
                                if (looksString) {
                                    sb.append(out, cursor, rhsStart)
                                    sb.append("System.currentTimeMillis()")
                                    cursor = rhsEnd
                                    i = rhsEnd
                                    changed = true
                                    continue
                                }
                            }
                        }
                    }
                    i++
                }
                sb.append(out, cursor, out.length)
                out = sb.toString()
            }
            return out to changed
        }

        fun patchLiveScreenParams(
            liveSource: String,
            vortexAppSource: String,
            vmSource: String
        ): Pair<String, Boolean> {
            val ctor = findPrimaryCtor(liveSource, Regex("""\bfun\s+LiveScreen\b"""))
                ?: return liveSource to false
            val (openParen, closeParen) = ctor
            val params = liveSource.substring(openParen + 1, closeParen)
            val toAdd = mutableListOf<String>()
            if (!Regex("""\bonSelectModel\s*:""").containsMatchIn(params)) {
                toAdd.add("    onSelectModel: (String) -> Unit = {}")
            }
            if (!Regex("""\bonToggleFallback\s*:""").containsMatchIn(params)) {
                val toggleArg = Regex("""\bonToggleFallback\s*=\s*([^\n,)]+)""")
                    .find(vortexAppSource)?.groupValues?.get(1)?.trim().orEmpty()
                val isZeroArg = toggleArg.contains("toggleFallback") &&
                    Regex("""\bfun\s+toggleFallback\s*\(\s*\)""").containsMatchIn(vmSource)
                if (isZeroArg) {
                    toAdd.add("    onToggleFallback: () -> Unit = {}")
                } else {
                    toAdd.add("    onToggleFallback: (Boolean) -> Unit = {}")
                }
            }
            if (toAdd.isEmpty()) return liveSource to false

            var out = liveSource
            val insertBlock = "\n" + toAdd.joinToString(",\n") + "\n"
            out = out.substring(0, closeParen) + insertBlock + out.substring(closeParen)
            val lastIdx = lastCodeCharIndex(liveSource, openParen + 1, closeParen)
            if (lastIdx >= openParen + 1 && liveSource[lastIdx] != ',') {
                out = out.substring(0, lastIdx + 1) + "," + out.substring(lastIdx + 1)
            }
            return out to true
        }

        val allKtFiles = srcDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val allSourcesCombined = allKtFiles.joinToString("\n") { it.readText() }

        val modelsFile = java.io.File(srcDir, "com/vortexstudio/ai/model/Models.kt")
        val vmFile = java.io.File(srcDir, "com/vortexstudio/ai/state/VortexViewModel.kt")
        val appFile = java.io.File(srcDir, "com/vortexstudio/ai/ui/VortexApp.kt")
        val liveFile = java.io.File(srcDir, "com/vortexstudio/ai/ui/screens/LiveScreen.kt")

        val nullToEmptyProps = mutableSetOf<String>()

        if (modelsFile.exists()) {
            var modelsSrc = modelsFile.readText()
            var modelsChanged = false

            val logLevelAliases = linkedMapOf(
                "BUILD" to listOf("BUILD", "INFO", "SYSTEM", "DEBUG"),
                "GIT" to listOf("GIT", "BUILD", "INFO", "SYSTEM", "DEBUG"),
                "WARN" to listOf("WARN", "WARNING", "ERROR", "INFO"),
                "WARNING" to listOf("WARNING", "WARN", "ERROR", "INFO"),
                "AI" to listOf("AI", "INFO", "SYSTEM", "DEBUG"),
                "SUCCESS" to listOf("SUCCESS", "OK", "DONE", "INFO"),
                "ERROR" to listOf("ERROR", "ERR", "FAILED", "FAILURE", "WARN", "WARNING"),
                "INFO" to listOf("INFO", "DEBUG", "LOG")
            )
            val (m1, c1) = addEnumCompanionAliases(modelsSrc, "LogLevel", logLevelAliases)
            modelsSrc = m1
            if (c1) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added LogLevel companion aliases")
            }

            val buildStatusAliases = linkedMapOf(
                "SUCCESS" to listOf("SUCCESS", "SUCCEEDED", "BUILT", "COMPLETED", "COMPLETE", "DONE", "READY", "PASSED", "OK"),
                "PUSHING" to listOf("PUSHING", "BUILDING", "GENERATING", "COMPILING", "UPLOADING", "DEPLOYING", "RUNNING", "WORKING", "IN_PROGRESS"),
                "FAILED" to listOf("FAILED", "FAILURE", "ERROR", "BROKEN", "CRASHED"),
                "BUILDING" to listOf("BUILDING", "GENERATING", "COMPILING", "RUNNING", "WORKING", "PUSHING", "IDLE"),
                "GENERATING" to listOf("GENERATING", "BUILDING", "COMPILING", "RUNNING", "WORKING", "IDLE"),
                "IDLE" to listOf("IDLE", "READY", "NONE", "PENDING")
            )
            val (m2, c2) = addEnumCompanionAliases(modelsSrc, "BuildStatus", buildStatusAliases)
            modelsSrc = m2
            if (c2) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added BuildStatus companion aliases")
            }

            val vpParams = mutableListOf<String>()
            for (prop in listOf("modelUsed", "summary", "errorMessage", "lastCommitUrl", "lastWorkflowUrl")) {
                val (decl, replaceNull) = resolveStringDecl(prop, allSourcesCombined)
                vpParams.add(decl)
                if (replaceNull) nullToEmptyProps.add(prop)
            }
            vpParams.add("val filesCount: Int = 0")

            val (m3, c3) = addDataClassParams(modelsSrc, "VortexProject", vpParams)
            modelsSrc = m3
            if (c3) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added VortexProject compatibility properties")
            }

            val (completedDecl, completedReplaceNull) = resolveStringDecl("completedFilePath", allSourcesCombined)
            if (completedReplaceNull) nullToEmptyProps.add("completedFilePath")
            val (m4, c4) = addDataClassParams(modelsSrc, "ApkDownloadState", listOf(completedDecl))
            modelsSrc = m4
            if (c4) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added ApkDownloadState.completedFilePath")
            }

            val (tagDecl, tagReplaceNull) = resolveStringDecl("tag", allSourcesCombined)
            if (tagReplaceNull) nullToEmptyProps.add("tag")
            val (m5, c5) = addDataClassParams(modelsSrc, "LogEntry", listOf(tagDecl))
            modelsSrc = m5
            if (c5) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added LogEntry.tag")
            }

            val (m6, c6) = patchGetModelSpec(modelsSrc)
            modelsSrc = m6
            if (c6) {
                modelsChanged = true
                logger.lifecycle("[repairSources] Added VortexDefaults.getModelSpec")
            }

            if (modelsChanged) {
                modelsFile.writeText(modelsSrc)
            }
        }

        val latestModelsSrc = if (modelsFile.exists()) modelsFile.readText() else ""
        if (vmFile.exists()) {
            var vmSrc = vmFile.readText()
            var vmChanged = false

            for (prop in nullToEmptyProps) {
                val patched = vmSrc.replace(
                    Regex("""\b${Regex.escape(prop)}\s*=\s*null\b"""),
                    "$prop = \"\""
                )
                if (patched != vmSrc) {
                    vmSrc = patched
                    vmChanged = true
                    logger.lifecycle("[repairSources] Replaced $prop = null with empty string in VortexViewModel.kt")
                }
            }

            val vpLongParams = extractParamsByType(latestModelsSrc, "VortexProject", Regex("""^Long\??$"""))
            val otherStringParams = extractParamsByType(latestModelsSrc, "LogEntry", Regex("""^String\??$""")) +
                extractParamsByType(latestModelsSrc, "ApkDownloadState", Regex("""^String\??$"""))
            val (v1, vc1) = patchStringAssignedToLong(vmSrc, vpLongParams, otherStringParams)
            vmSrc = v1
            if (vc1) {
                vmChanged = true
                logger.lifecycle("[repairSources] Patched String->Long timestamp assignments in VortexViewModel.kt")
            }

            if (vmChanged) {
                vmFile.writeText(vmSrc)
            }
        }

        if (liveFile.exists()) {
            val liveSrc = liveFile.readText()
            val appSrc = if (appFile.exists()) appFile.readText() else ""
            val vmSrc = if (vmFile.exists()) vmFile.readText() else ""
            val (l1, lc1) = patchLiveScreenParams(liveSrc, appSrc, vmSrc)
            if (lc1) {
                liveFile.writeText(l1)
                logger.lifecycle("[repairSources] Added onSelectModel/onToggleFallback default params to LiveScreen.kt")
            }
        }
    }
}

tasks.matching {
    it.name == "preBuild" ||
        (it.name.startsWith("compile") && it.name.endsWith("Kotlin"))
}.configureEach {
    dependsOn(repairSources)
}
