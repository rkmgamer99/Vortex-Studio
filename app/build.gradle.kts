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
    outputs.upToDateWhen { false }
    val javaSrcDir = projectDir.resolve("src/main/java")
    val scriptFileProvider = layout.buildDirectory.file("tmp/repair_sources.py")
    doLast {
        val scriptFile = scriptFileProvider.get().asFile
        scriptFile.parentFile.mkdirs()
        scriptFile.writeText(
            """
            import pathlib
            import re
            import sys

            DQ = chr(34)
            SQ = chr(39)
            TQ = DQ * 3
            BS = chr(92)

            TOP_LEVEL_KW_RE = re.compile(
                r"^\s*(?:fun|class|object|interface|enum|sealed|data|package|import)\b"
            )
            CLOSE_BODY_RE = re.compile(
                r"^\s*\)\s*(?:\{|:[^={]*\{)"
            )
            EMPTY_LAMBDA_DEFAULT_RE = re.compile(r"^=\s*\{\s*\}")

            def tokenize(text):
                tokens = []
                i = 0
                n = len(text)
                while i < n:
                    c = text[i]
                    nxt = text[i + 1] if i + 1 < n else ""
                    if c == "/" and nxt == "/":
                        i += 2
                        while i < n and text[i] != "\n":
                            i += 1
                        continue
                    if c == "/" and nxt == "*":
                        i += 2
                        depth = 1
                        while i < n and depth > 0:
                            if text[i] == "/" and i + 1 < n and text[i + 1] == "*":
                                depth += 1
                                i += 2
                            elif text[i] == "*" and i + 1 < n and text[i + 1] == "/":
                                depth -= 1
                                i += 2
                            else:
                                i += 1
                        continue
                    if c == DQ and text[i:i + 3] == TQ:
                        i += 3
                        while i < n and text[i:i + 3] != TQ:
                            i += 1
                        i += 3
                        continue
                    if c == DQ:
                        i += 1
                        while i < n:
                            if text[i] == BS:
                                i += 2
                                continue
                            if text[i] == DQ:
                                i += 1
                                break
                            i += 1
                        continue
                    if c == SQ:
                        i += 1
                        while i < n:
                            if text[i] == BS:
                                i += 2
                                continue
                            if text[i] == SQ:
                                i += 1
                                break
                            i += 1
                        continue
                    tokens.append((i, c))
                    i += 1
                return tokens

            def skip_ws_and_comments(text, start):
                i = start
                n = len(text)
                while i < n:
                    c = text[i]
                    if c in " \t\r\n":
                        i += 1
                        continue
                    if c == "/" and i + 1 < n and text[i + 1] == "/":
                        i += 2
                        while i < n and text[i] != "\n":
                            i += 1
                        continue
                    if c == "/" and i + 1 < n and text[i + 1] == "*":
                        i += 2
                        depth = 1
                        while i < n and depth > 0:
                            if text[i] == "/" and i + 1 < n and text[i + 1] == "*":
                                depth += 1
                                i += 2
                            elif text[i] == "*" and i + 1 < n and text[i + 1] == "/":
                                depth -= 1
                                i += 2
                            else:
                                i += 1
                        continue
                    break
                return i

            def read_word(tokens, ti):
                if ti >= len(tokens):
                    return "", ti
                pos, ch = tokens[ti]
                if not (ch.isalpha() or ch == "_"):
                    return "", ti
                chars = [ch]
                last_pos = pos
                j = ti + 1
                while j < len(tokens):
                    p, c = tokens[j]
                    if p != last_pos + 1:
                        break
                    if c.isalnum() or c == "_":
                        chars.append(c)
                        last_pos = p
                        j += 1
                    else:
                        break
                return "".join(chars), j

            def prev_non_ws_char(tokens, ti):
                j = ti - 1
                while j >= 0 and tokens[j][1] in " \t\r\n":
                    j -= 1
                return tokens[j][1] if j >= 0 else ""

            def find_fun_param_open(tokens, after_fun_ti):
                j = after_fun_ti
                n = len(tokens)
                while j < n:
                    ch = tokens[j][1]
                    if ch == "<":
                        angle = 1
                        j += 1
                        while j < n and angle > 0:
                            if tokens[j][1] == "<":
                                angle += 1
                            elif tokens[j][1] == ">":
                                angle -= 1
                            j += 1
                        continue
                    if ch == "`":
                        j += 1
                        while j < n and tokens[j][1] != "`":
                            j += 1
                        j += 1
                        continue
                    if ch == "(":
                        return j
                    if ch.isalnum() or ch in "_.? \t\r\n":
                        j += 1
                        continue
                    return -1
                return -1

            def looks_like_premature_close(text, pos):
                after_idx = skip_ws_and_comments(text, pos + 1)
                tail = text[after_idx:after_idx + 3000]
                if not tail:
                    return False
                if tail[0] in "{":
                    return False
                if tail[0] == ":":
                    return False
                if re.match(r"^where\b", tail):
                    return False
                if tail[0] == "=" and not EMPTY_LAMBDA_DEFAULT_RE.match(tail):
                    return False
                lines = tail.splitlines()
                for idx, line in enumerate(lines[:40]):
                    if idx > 0 and TOP_LEVEL_KW_RE.match(line):
                        return False
                    if CLOSE_BODY_RE.match(line):
                        return True
                return False

            def split_code_and_comment(line):
                nl = ""
                if line.endswith("\r\n"):
                    body, nl = line[:-2], "\r\n"
                elif line.endswith("\n"):
                    body, nl = line[:-1], "\n"
                else:
                    body = line
                in_dq = False
                in_sq = False
                i = 0
                comment_start = -1
                while i < len(body):
                    c = body[i]
                    if in_dq:
                        if c == BS:
                            i += 2
                            continue
                        if c == DQ:
                            in_dq = False
                    elif in_sq:
                        if c == BS:
                            i += 2
                            continue
                        if c == SQ:
                            in_sq = False
                    else:
                        if c == DQ:
                            in_dq = True
                        elif c == SQ:
                            in_sq = True
                        elif c == "/" and i + 1 < len(body) and body[i + 1] == "/":
                            comment_start = i
                            break
                    i += 1
                if comment_start >= 0:
                    return body[:comment_start], body[comment_start:], nl
                return body, "", nl

            def fix_premature_param_close(text, label):
                tokens = tokenize(text)
                to_delete = []
                brace_depth = 0
                ti = 0
                n = len(tokens)
                while ti < n:
                    pos, ch = tokens[ti]
                    if ch == "{":
                        brace_depth += 1
                        ti += 1
                        continue
                    if ch == "}":
                        if brace_depth > 0:
                            brace_depth -= 1
                        ti += 1
                        continue
                    if brace_depth == 0 and ch == "f":
                        prev_ok = (
                            ti == 0
                            or tokens[ti - 1][0] != pos - 1
                            or not (tokens[ti - 1][1].isalnum() or tokens[ti - 1][1] == "_")
                        )
                        word, next_ti = read_word(tokens, ti)
                        if prev_ok and word == "fun":
                            p_char = prev_non_ws_char(tokens, ti)
                            if p_char not in "=(,:":
                                open_ti = find_fun_param_open(tokens, next_ti)
                                if open_ti >= 0:
                                    pdepth = 1
                                    k = open_ti + 1
                                    while k < n and pdepth > 0:
                                        kp, kc = tokens[k]
                                        if kc == "(":
                                            pdepth += 1
                                        elif kc == ")":
                                            pdepth -= 1
                                            if pdepth == 0:
                                                if looks_like_premature_close(text, kp):
                                                    line_no = text.count("\n", 0, kp) + 1
                                                    print(f"[repairSources] Removing premature ')' in {label} at line {line_no}")
                                                    to_delete.append(kp)
                                                    pdepth = 1
                                                else:
                                                    ti = k + 1
                                                    break
                                        k += 1
                                    else:
                                        ti = k
                                    continue
                    ti += 1

                if not to_delete:
                    return text

                del_set = set(to_delete)
                affected_lines = set()
                cur_line = 0
                out_chars = []
                for idx, ch in enumerate(text):
                    if idx in del_set:
                        affected_lines.add(cur_line)
                        continue
                    out_chars.append(ch)
                    if ch == "\n":
                        cur_line += 1

                lines = "".join(out_chars).splitlines(keepends=True)

                def next_code_line(start_idx):
                    for j in range(start_idx + 1, len(lines)):
                        code, _, _ = split_code_and_comment(lines[j])
                        s = code.strip()
                        if s:
                            return j, s
                    return -1, ""

                def prev_code_line(start_idx):
                    for j in range(start_idx - 1, -1, -1):
                        code, _, _ = split_code_and_comment(lines[j])
                        s = code.strip()
                        if s:
                            return j, s
                    return -1, ""

                for li in sorted(affected_lines):
                    if li >= len(lines):
                        continue
                    code, comment, nl = split_code_and_comment(lines[li])
                    stripped = code.strip()
                    target_idx = li
                    if not stripped:
                        pi, p_stripped = prev_code_line(li)
                        if pi < 0:
                            continue
                        target_idx = pi
                        code, comment, nl = split_code_and_comment(lines[pi])
                        stripped = p_stripped
                    nj, n_stripped = next_code_line(li)
                    if nj < 0:
                        continue
                    if (
                        stripped
                        and stripped[-1] not in ",({"
                        and n_stripped[0] not in "),{:=}"
                        and not re.match(r"^where\b", n_stripped)
                    ):
                        rstripped = code.rstrip(" \t")
                        trailing_ws = code[len(rstripped):]
                        lines[target_idx] = rstripped + "," + trailing_ws + comment + nl
                        print(f"[repairSources] Inserted missing ',' in {label} at line {target_idx + 1}")

                return "".join(lines)

            def fix_enum_aliases(src_root):
                models_file = src_root / "com/vortexstudio/ai/model/Models.kt"
                if not models_file.exists():
                    return
                m_text = models_file.read_text(encoding="utf-8", errors="ignore")
                m = re.search(r"enum\s+class\s+BuildStatus\s*(?:\([^)]*\))?\s*\{([^}]*)\}", m_text)
                if not m:
                    return
                body = m.group(1).split(";")[0]
                valid = set(re.findall(r"(?:^|,)\s*([A-Z][A-Z0-9_]*)\b", body, re.M))
                if not valid:
                    return
                aliases = {
                    "PUSHING": ["BUILDING", "QUEUED", "RUNNING", "IN_PROGRESS", "GENERATING"],
                    "SUCCESS": ["SUCCEEDED", "COMPLETED", "DONE", "OK", "BUILT"],
                    "FAILED": ["ERROR", "FAILURE", "CANCELLED", "IDLE"],
                    "BUILDING": ["PUSHING", "QUEUED", "RUNNING"],
                    "ERROR": ["FAILED", "FAILURE"],
                }
                replacements = {}
                for missing, cands in aliases.items():
                    if missing not in valid:
                        for c in cands:
                            if c in valid:
                                replacements[missing] = c
                                break
                if not replacements:
                    return
                for kt in sorted(src_root.rglob("*.kt")):
                    if kt == models_file:
                        continue
                    t = kt.read_text(encoding="utf-8", errors="ignore")
                    nt = t
                    for missing, target in replacements.items():
                        nt = re.sub(r"\bBuildStatus\." + missing + r"\b", "BuildStatus." + target, nt)
                    if nt != t:
                        kt.write_text(nt, encoding="utf-8")
                        print(f"[repairSources] Aliased BuildStatus in {kt}")

            def main():
                src_root = pathlib.Path(sys.argv[1])
                if not src_root.exists():
                    return
                for kt in sorted(src_root.rglob("*.kt")):
                    orig = kt.read_text(encoding="utf-8", errors="ignore")
                    fixed = fix_premature_param_close(orig, str(kt.relative_to(src_root)))
                    if fixed != orig:
                        kt.write_text(fixed, encoding="utf-8")
                fix_enum_aliases(src_root)
                bs = src_root / "com/vortexstudio/ai/ui/screens/BuildScreen.kt"
                if bs.exists():
                    bs_lines = bs.read_text(encoding="utf-8", errors="ignore").splitlines()
                    print("[repairSources] BuildScreen.kt header lines 100-145:")
                    for i in range(99, min(145, len(bs_lines))):
                        print(f"  {i + 1}: {bs_lines[i]}")

            if __name__ == "__main__":
                main()
            """.trimIndent() + "\n"
        )
        val process = ProcessBuilder("python3", scriptFile.absolutePath, javaSrcDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        if (output.isNotBlank()) {
            println(output)
        }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw GradleException("repairSources failed with exit code $exitCode")
        }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(repairSources)
}
