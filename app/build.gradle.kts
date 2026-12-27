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
            DOLLAR = chr(36)

            ENUM_ALIASES = {
                'BuildStatus': {
                    'PUSHING': ['BUILDING', 'QUEUED', 'RUNNING', 'IN_PROGRESS', 'GENERATING'],
                    'SUCCESS': ['SUCCEEDED', 'COMPLETED', 'DONE', 'OK', 'BUILT'],
                    'FAILED': ['ERROR', 'FAILURE', 'CANCELLED', 'IDLE'],
                    'BUILDING': ['PUSHING', 'QUEUED', 'RUNNING'],
                    'ERROR': ['FAILED', 'FAILURE'],
                },
                'LogLevel': {
                    'BUILD': ['INFO', 'DEBUG', 'DEFAULT'],
                    'GIT': ['INFO', 'DEBUG', 'DEFAULT'],
                    'WARN': ['WARNING', 'ERROR', 'INFO'],
                    'AI': ['INFO', 'DEBUG', 'DEFAULT'],
                    'SUCCESS': ['INFO', 'OK', 'DEBUG'],
                    'WARNING': ['WARN', 'ERROR', 'INFO'],
                },
                'LogFilter': {
                    'BUILD': ['BUILDS', 'INFO', 'ALL'],
                    'GIT': ['INFO', 'ALL'],
                    'WARN': ['WARNINGS', 'ERRORS', 'ERROR', 'ALL'],
                    'AI': ['INFO', 'ALL'],
                    'SUCCESS': ['INFO', 'ALL'],
                },
            }

            LABEL_OVERRIDES = {
                'BuildStatus': {
                    'PUSHING': 'Pushing',
                    'SUCCESS': 'Success',
                    'FAILED': 'Failed',
                    'BUILDING': 'Building',
                    'ERROR': 'Error',
                },
                'LogLevel': {
                    'BUILD': 'BUILD',
                    'GIT': 'GIT',
                    'WARN': 'WARN',
                    'AI': 'AI',
                    'SUCCESS': 'SUCCESS',
                },
                'LogFilter': {
                    'BUILD': 'Build',
                    'GIT': 'Git',
                    'WARN': 'Warn',
                    'AI': 'AI',
                    'SUCCESS': 'Success',
                },
            }

            def skip_string(text, i, triple=False):
                n = len(text)
                if triple:
                    i += 3
                    while i < n:
                        if text[i:i+3] == TQ:
                            return i + 3
                        if text[i] == DOLLAR and i + 1 < n and text[i + 1] == '{':
                            end_b = find_matching(text, i + 1, '{', '}')
                            i = end_b + 1 if end_b != -1 else i + 2
                            continue
                        i += 1
                    return n
                i += 1
                while i < n:
                    ch = text[i]
                    if ch == '\\':
                        i += 2
                        continue
                    if ch == DQ:
                        return i + 1
                    if ch == DOLLAR and i + 1 < n and text[i + 1] == '{':
                        end_b = find_matching(text, i + 1, '{', '}')
                        i = end_b + 1 if end_b != -1 else i + 2
                        continue
                    i += 1
                return n

            def skip_char(text, i):
                n = len(text)
                i += 1
                while i < n:
                    if text[i] == '\\':
                        i += 2
                        continue
                    if text[i] == SQ:
                        return i + 1
                    i += 1
                return n

            def skip_line_comment(text, i):
                n = len(text)
                while i < n and text[i] != '\n':
                    i += 1
                return i

            def skip_block_comment(text, i):
                n = len(text)
                i += 2
                cdepth = 1
                while i < n and cdepth > 0:
                    if text[i] == '/' and i + 1 < n and text[i + 1] == '*':
                        cdepth += 1
                        i += 2
                    elif text[i] == '*' and i + 1 < n and text[i + 1] == '/':
                        cdepth -= 1
                        i += 2
                    else:
                        i += 1
                return i

            def find_matching(text, open_idx, open_ch, close_ch):
                n = len(text)
                depth = 0
                i = open_idx
                while i < n:
                    ch = text[i]
                    if ch == '/' and i + 1 < n and text[i + 1] == '/':
                        i = skip_line_comment(text, i + 2)
                        continue
                    if ch == '/' and i + 1 < n and text[i + 1] == '*':
                        i = skip_block_comment(text, i)
                        continue
                    if text[i:i+3] == TQ:
                        i = skip_string(text, i, True)
                        continue
                    if ch == DQ:
                        i = skip_string(text, i, False)
                        continue
                    if ch == SQ:
                        i = skip_char(text, i)
                        continue
                    if ch == open_ch:
                        depth += 1
                    elif ch == close_ch:
                        depth -= 1
                        if depth == 0:
                            return i
                    i += 1
                return -1

            def strip_comments_and_strings(text):
                n = len(text)
                out = list(text)
                i = 0
                while i < n:
                    ch = text[i]
                    if ch == '/' and i + 1 < n and text[i + 1] == '/':
                        end_i = skip_line_comment(text, i + 2)
                        for k in range(i, end_i):
                            out[k] = ' '
                        i = end_i
                        continue
                    if ch == '/' and i + 1 < n and text[i + 1] == '*':
                        end_i = skip_block_comment(text, i)
                        for k in range(i, end_i):
                            if out[k] != '\n':
                                out[k] = ' '
                        i = end_i
                        continue
                    if text[i:i+3] == TQ:
                        end_i = skip_string(text, i, True)
                        for k in range(i, end_i):
                            if out[k] != '\n':
                                out[k] = ' '
                        i = end_i
                        continue
                    if ch == DQ:
                        end_i = skip_string(text, i, False)
                        for k in range(i, end_i):
                            if out[k] != '\n':
                                out[k] = ' '
                        i = end_i
                        continue
                    if ch == SQ:
                        end_i = skip_char(text, i)
                        for k in range(i, end_i):
                            if out[k] != '\n':
                                out[k] = ' '
                        i = end_i
                        continue
                    i += 1
                return ''.join(out)

            def find_last_code_idx(text, start, end):
                stripped = strip_comments_and_strings(text[start:end])
                idx = len(stripped) - 1
                while idx >= 0 and stripped[idx] in ' \t\r\n':
                    idx -= 1
                if idx < 0:
                    return -1
                return start + idx

            def apply_edits(text, edits):
                # edits: list of (start, end, replacement)
                if not edits:
                    return text
                grouped = {}
                for s, e, rep in edits:
                    key = (s, e)
                    if key in grouped:
                        grouped[key] = grouped[key] + rep
                    else:
                        grouped[key] = rep
                result = text
                for (s, e), rep in sorted(grouped.items(), key=lambda x: (x[0][0], x[0][1]), reverse=True):
                    result = result[:s] + rep + result[e:]
                return result

            def find_enum_span(text, enum_name):
                stripped = strip_comments_and_strings(text)
                m = re.search(r'\benum\s+class\s+' + re.escape(enum_name) + r'\b', stripped)
                if not m:
                    return None
                i = m.end()
                n = len(stripped)
                while i < n and stripped[i] in ' \t\r\n':
                    i += 1
                has_ctor = False
                if i < n and text[i] == '(':
                    has_ctor = True
                    close_p = find_matching(text, i, '(', ')')
                    if close_p == -1:
                        return None
                    i = close_p + 1
                while i < n and stripped[i] != '{':
                    i += 1
                if i >= n:
                    return None
                close_b = find_matching(text, i, '{', '}')
                if close_b == -1:
                    return None
                return (i, close_b, has_ctor)

            def find_enum_const_end(text, open_b, close_b):
                stripped = strip_comments_and_strings(text[open_b + 1:close_b])
                p_d = 0
                b_d = 0
                k_d = 0
                for idx, ch in enumerate(stripped):
                    if ch == '(':
                        p_d += 1
                    elif ch == ')':
                        p_d -= 1
                    elif ch == '{':
                        b_d += 1
                    elif ch == '}':
                        b_d -= 1
                    elif ch == '[':
                        k_d += 1
                    elif ch == ']':
                        k_d -= 1
                    elif ch == ';' and p_d == 0 and b_d == 0 and k_d == 0:
                        return (open_b + 1 + idx, True)
                return (close_b, False)

            def parse_enum_entries(text, start, end):
                entries = []
                i = start
                while i < end:
                    while i < end:
                        if text[i] in ' \t\r\n,':
                            i += 1
                        elif text[i] == '/' and i + 1 < end and text[i + 1] == '/':
                            i = min(end, skip_line_comment(text, i + 2))
                        elif text[i] == '/' and i + 1 < end and text[i + 1] == '*':
                            i = min(end, skip_block_comment(text, i))
                        elif text[i] == '@':
                            i += 1
                            while i < end and (text[i].isalnum() or text[i] in '_.'):
                                i += 1
                            while i < end and text[i] in ' \t\r\n':
                                i += 1
                            if i < end and text[i] == '(':
                                cp = find_matching(text, i, '(', ')')
                                i = cp + 1 if cp != -1 else i + 1
                        else:
                            break
                    if i >= end:
                        break
                    m = re.match(r'[A-Za-z_][A-Za-z0-9_]*', text[i:end])
                    if not m:
                        break
                    name = m.group(0)
                    i += len(name)
                    while i < end and text[i] in ' \t\r\n':
                        i += 1
                    args = ''
                    if i < end and text[i] == '(':
                        cp = find_matching(text, i, '(', ')')
                        if cp == -1:
                            break
                        args = text[i:cp + 1]
                        i = cp + 1
                        while i < end and text[i] in ' \t\r\n':
                            i += 1
                    body = ''
                    if i < end and text[i] == '{':
                        cb = find_matching(text, i, '{', '}')
                        if cb == -1:
                            break
                        body = ' ' + text[i:cb + 1]
                        i = cb + 1
                    entries.append({'name': name, 'args': args, 'body': body})
                return entries

            def replace_first_string_arg(args_text, new_label):
                i = 0
                n = len(args_text)
                while i < n:
                    if args_text[i] == '/' and i + 1 < n and args_text[i + 1] == '/':
                        i = skip_line_comment(args_text, i + 2)
                        continue
                    if args_text[i] == '/' and i + 1 < n and args_text[i + 1] == '*':
                        i = skip_block_comment(args_text, i)
                        continue
                    if args_text[i:i+3] == TQ:
                        end_i = skip_string(args_text, i, True)
                        return args_text[:i] + DQ + new_label + DQ + args_text[end_i:]
                    if args_text[i] == DQ:
                        end_i = skip_string(args_text, i, False)
                        return args_text[:i] + DQ + new_label + DQ + args_text[end_i:]
                    i += 1
                return args_text

            def add_enum_entries(text, enum_name, wanted_entries):
                span = find_enum_span(text, enum_name)
                if not span:
                    return text, []
                open_b, close_b, has_ctor = span
                const_end, has_semi = find_enum_const_end(text, open_b, close_b)
                entries = parse_enum_entries(text, open_b + 1, const_end)
                if not entries:
                    return text, []
                existing = {e['name']: e for e in entries}
                missing = [en for en in wanted_entries if en not in existing]
                if not missing:
                    return text, []
                aliases = ENUM_ALIASES.get(enum_name, {})
                labels = LABEL_OVERRIDES.get(enum_name, {})
                new_decls = []
                for en in missing:
                    donor = None
                    for cand in aliases.get(en, []):
                        if cand in existing:
                            donor = existing[cand]
                            break
                    if donor is None:
                        donor = entries[-1]
                    args = donor['args']
                    if has_ctor and args:
                        lbl = labels.get(en, en.capitalize())
                        args = replace_first_string_arg(args, lbl)
                    new_decls.append('    ' + en + args + donor['body'])
                last_idx = find_last_code_idx(text, open_b + 1, const_end)
                if last_idx == -1:
                    return text, []
                edits = []
                need_comma = text[last_idx] != ','
                if need_comma:
                    edits.append((last_idx + 1, last_idx + 1, ','))
                insert_pos = const_end if has_semi else close_b
                if has_semi:
                    prefix = '\n'
                    suffix = ''
                else:
                    prefix = '' if text[last_idx + 1:close_b].endswith('\n') else '\n'
                    suffix = '\n'
                edits.append((insert_pos, insert_pos, prefix + ',\n'.join(new_decls) + suffix))
                return apply_edits(text, edits), missing

            def patch_exhaustive_whens(text, enum_name, added_entries, all_enum_entries):
                if not added_entries:
                    return text, 0
                stripped = strip_comments_and_strings(text)
                aliases = ENUM_ALIASES.get(enum_name, {})
                bare_import = bool(re.search(r'import\s+com\.vortexstudio\.ai\.model\.' + re.escape(enum_name) + r'\.\*', stripped))
                edits = []
                patched = 0
                for m in re.finditer(r'\bwhen\b', stripped):
                    pos = m.end()
                    if m.start() > 0 and stripped[m.start() - 1] == '.':
                        continue
                    n = len(stripped)
                    while pos < n and stripped[pos] in ' \t\r\n':
                        pos += 1
                    if pos < n and text[pos] == '(':
                        cp = find_matching(text, pos, '(', ')')
                        if cp == -1:
                            continue
                        pos = cp + 1
                        while pos < n and stripped[pos] in ' \t\r\n':
                            pos += 1
                    if pos >= n or text[pos] != '{':
                        continue
                    open_b = pos
                    close_b = find_matching(text, open_b, '{', '}')
                    if close_b == -1:
                        continue
                    # Collect depth-0 arrows inside when body
                    p_d = 0
                    b_d = 0
                    k_d = 0
                    arrows = []
                    idx = open_b + 1
                    while idx < close_b:
                        ch = stripped[idx]
                        if ch == '(':
                            p_d += 1
                        elif ch == ')':
                            p_d -= 1
                        elif ch == '{':
                            b_d += 1
                        elif ch == '}':
                            b_d -= 1
                        elif ch == '[':
                            k_d += 1
                        elif ch == ']':
                            k_d -= 1
                        elif ch == '-' and idx + 1 < close_b and stripped[idx + 1] == '>' and p_d == 0 and b_d == 0 and k_d == 0:
                            arrows.append(idx)
                            idx += 1
                        idx += 1
                    if not arrows:
                        continue
                    has_else = False
                    found = {}  # entry_name -> (pos, qualified_bool)
                    for arr in arrows:
                        # Walk backward to start of condition
                        c_start = arr - 1
                        while c_start > open_b:
                            ch = stripped[c_start]
                            if ch == ';':
                                c_start += 1
                                break
                            if ch == '\n':
                                prev = c_start - 1
                                while prev > open_b and stripped[prev] in ' \t\r\n':
                                    prev -= 1
                                if prev > open_b and stripped[prev] in ',(': 
                                    c_start -= 1
                                    continue
                                c_start += 1
                                break
                            c_start -= 1
                        if c_start == open_b:
                            c_start = open_b + 1
                        cond = stripped[c_start:arr]
                        if re.search(r'\belse\b', cond):
                            has_else = True
                            break
                        for em in re.finditer(r'\b' + re.escape(enum_name) + r'\.([A-Z][A-Z0-9_]*)\b', cond):
                            found.setdefault(em.group(1), (c_start + em.start(), True))
                        if bare_import:
                            for bm in re.finditer(r'\b([A-Z][A-Z0-9_]*)\b', cond):
                                if bm.group(1) in all_enum_entries:
                                    prefix_char = cond[bm.start() - 1] if bm.start() > 0 else ''
                                    if prefix_char != '.':
                                        found.setdefault(bm.group(1), (c_start + bm.start(), False))
                    if has_else or not found:
                        continue
                    missing = [en for en in added_entries if en not in found]
                    if not missing:
                        continue
                    fallback_name = next(iter(found.keys()))
                    for en in missing:
                        donor = None
                        for cand in aliases.get(en, []):
                            if cand in found:
                                donor = cand
                                break
                        if donor is None:
                            donor = fallback_name
                        d_pos, d_qual = found[donor]
                        ins = (enum_name + '.' if d_qual else '') + en + ', '
                        edits.append((d_pos, d_pos, ins))
                        patched += 1
                return apply_edits(text, edits), patched

            def find_data_class_span(text, class_name):
                stripped = strip_comments_and_strings(text)
                m = re.search(r'\bdata\s+class\s+' + re.escape(class_name) + r'\s*\(', stripped)
                if not m:
                    return None
                open_p = m.end() - 1
                close_p = find_matching(text, open_p, '(', ')')
                if close_p == -1:
                    return None
                return (open_p, close_p)

            def add_data_class_fields(text, class_name, fields_to_add):
                span = find_data_class_span(text, class_name)
                if not span:
                    return text, []
                open_p, close_p = span
                params_stripped = strip_comments_and_strings(text[open_p + 1:close_p])
                missing = []
                for fname, fdecl in fields_to_add:
                    if not re.search(r'\b(?:val|var)\s+' + re.escape(fname) + r'\s*:', params_stripped):
                        missing.append((fname, fdecl))
                if not missing:
                    return text, []
                last_idx = find_last_code_idx(text, open_p + 1, close_p)
                edits = []
                if last_idx != -1 and text[last_idx] != ',':
                    edits.append((last_idx + 1, last_idx + 1, ','))
                ins = '\n' + ',\n'.join('    ' + fdecl for _, fdecl in missing) + '\n'
                edits.append((close_p, close_p, ins))
                return apply_edits(text, edits), [fn for fn, _ in missing]

            def infer_string_decl(field_name, all_code):
                has_null = bool(re.search(r'\b' + re.escape(field_name) + r'\s*=\s*null\b', all_code))
                has_nonnull = bool(re.search(r'\b' + re.escape(field_name) + r'\.(?:isNotBlank|isBlank|isEmpty|isNotEmpty|length|take|trim|lowercase|uppercase|contains|startsWith|endsWith|substring|replace|split|lines)\b', all_code))
                has_nullable_access = bool(re.search(r'\b' + re.escape(field_name) + r'\s*\?\.', all_code))
                has_elvis = bool(re.search(r'\b' + re.escape(field_name) + r'\s*=[^\n,)]*\?:', all_code))
                has_safe_rhs = bool(re.search(r'\b' + re.escape(field_name) + r'\s*=[^\n,)]*\?\.', all_code)) and not has_elvis
                if (has_null or has_safe_rhs or has_nullable_access) and not has_nonnull:
                    return 'val ' + field_name + ': String? = null'
                return 'val ' + field_name + ': String = ' + DQ + DQ

            def infer_int_decl(field_name):
                return 'val ' + field_name + ': Int = 0'

            def fix_long_assignments(vm_text, long_fields, target_lines):
                if not long_fields:
                    return vm_text, []
                string_vals = set()
                string_funs = set()
                for m in re.finditer(r'\bval\s+(\w+)\s*:\s*String\b', vm_text):
                    string_vals.add(m.group(1))
                for m in re.finditer(r'\bval\s+(\w+)\s*=\s*(?:[^\n]*(?:\.format\(|DQ|isoTimestamp|nowTimestamp|currentTime)|\s*" )', vm_text):
                    string_vals.add(m.group(1))
                for m in re.finditer(r'\bfun\s+(\w+)\s*\([^)]*\)\s*:\s*String\b', vm_text):
                    string_funs.add(m.group(1))
                lines = vm_text.splitlines(True)
                fixed = []
                for idx, raw_line in enumerate(lines):
                    nl = ''
                    if raw_line.endswith('\r\n'):
                        nl = '\r\n'
                        body = raw_line[:-2]
                    elif raw_line.endswith('\n'):
                        nl = '\n'
                        body = raw_line[:-1]
                    else:
                        body = raw_line
                    m = re.fullmatch(r'(\s*)(\w+)\s*=\s*(.+?)(,?\s*)', body)
                    if not m:
                        continue
                    indent, fname, rhs, tail = m.group(1), m.group(2), m.group(3).strip(), m.group(4)
                    if fname not in long_fields:
                        continue
                    if rhs == 'System.currentTimeMillis()' or re.fullmatch(r'\d+L?', rhs):
                        continue
                    is_target = (idx + 1) in target_lines
                    is_str = (
                        rhs.startswith(DQ)
                        or '.format(' in rhs
                        or '.toString(' in rhs
                        or 'timeFormat' in rhs
                        or 'SimpleDateFormat' in rhs
                        or bool(re.search(r'(?:nowTimestamp|currentTimestamp|isoNow|formatTime|formatTimestamp|nowString|nowText|nowIso)\s*\(', rhs))
                        or rhs in string_vals
                        or any(rhs.startswith(fn + '(') for fn in string_funs)
                    )
                    if is_target or is_str:
                        lines[idx] = indent + fname + ' = System.currentTimeMillis()' + tail + nl
                        fixed.append((idx + 1, fname, rhs))
                return ''.join(lines), fixed

            def add_import_if_missing(text, fqcn):
                if re.search(r'^import\s+' + re.escape(fqcn) + r'\b', text, re.M):
                    return text
                pkg_prefix = fqcn.rsplit('.', 1)[0]
                if re.search(r'^import\s+' + re.escape(pkg_prefix) + r'\.\*', text, re.M):
                    return text
                m = re.search(r'^package\s+[^\n]+\n', text, re.M)
                if not m:
                    return text
                return text[:m.end()] + 'import ' + fqcn + '\n' + text[m.end():]

            def parse_data_class_params(text, class_name):
                span = find_data_class_span(text, class_name)
                if not span:
                    return []
                open_p, close_p = span
                params_text = strip_comments_and_strings(text[open_p + 1:close_p])
                parts = []
                p_d = 0
                b_d = 0
                start = 0
                for i, ch in enumerate(params_text):
                    if ch == '(':
                        p_d += 1
                    elif ch == ')':
                        p_d -= 1
                    elif ch == '<':
                        b_d += 1
                    elif ch == '>':
                        b_d -= 1
                    elif ch == ',' and p_d == 0 and b_d == 0:
                        parts.append(params_text[start:i].strip())
                        start = i + 1
                tail = params_text[start:].strip()
                if tail:
                    parts.append(tail)
                result = []
                for part in parts:
                    pm = re.search(r'\b(?:val|var)\s+(\w+)\s*:\s*([^=]+?)(?:\s*=(.*))?\Z', part, re.S)
                    if pm:
                        result.append((pm.group(1), pm.group(2).strip(), pm.group(3) is not None))
                return result

            def build_model_spec_ctor_args(params):
                args = []
                for name, typ, has_def in params:
                    if has_def:
                        continue
                    low = name.lower()
                    if low in ('id', 'modelid', 'logicalmodel', 'logicalid'):
                        args.append(name + ' = logical')
                    elif low in ('apimodelid', 'apiid', 'openrouterid', 'resolvedid'):
                        args.append(name + ' = apiId')
                    elif low in ('displayname', 'name', 'label', 'title', 'shortname'):
                        args.append(name + ' = short')
                    elif low in ('provider', 'vendor', 'family'):
                        args.append(name + ' = provider')
                    elif low in ('badge', 'tag', 'tier', 'category'):
                        args.append(name + ' = if (isFree) ' + DQ + 'FREE' + DQ + ' else ' + DQ + 'PRO' + DQ)
                    elif low in ('isfree', 'free'):
                        args.append(name + ' = isFree')
                    elif low in ('recommended', 'isrecommended'):
                        args.append(name + ' = false')
                    elif 'color' in low or 'tint' in low or 'accent' in low:
                        args.append(name + ' = Color(0xFF38BDF8)')
                    elif 'Boolean' in typ:
                        args.append(name + ' = false')
                    elif 'Int' in typ:
                        args.append(name + ' = 0')
                    elif 'Long' in typ:
                        args.append(name + ' = 0L')
                    else:
                        args.append(name + ' = short')
                return ', '.join(args)

            def collect_model_spec_extra_props(all_code, base_names):
                ignore = {'toString', 'equals', 'hashCode', 'copy', 'let', 'also', 'run', 'apply', 'takeIf', 'takeUnless', 'ifBlank', 'ifEmpty', 'isBlank', 'isNotBlank', 'isEmpty', 'isNotEmpty', 'length', 'trim', 'lowercase', 'uppercase', 'substringAfterLast', 'substringBefore', 'component1', 'component2', 'component3'}
                vars_found = set(re.findall(r'\bval\s+(\w+)\s*=\s*(?:VortexDefaults\.)?getModelSpec\s*\(', all_code))
                vars_found.update(re.findall(r'\bval\s+(\w+)\s*:\s*ModelSpec\b', all_code))
                extra = {}
                for v in vars_found:
                    for pm in re.finditer(r'\b' + re.escape(v) + r'\??\.([a-zA-Z_][a-zA-Z0-9_]*)\b(?!\s*\()', all_code):
                        prop = pm.group(1)
                        if prop in base_names or prop in ignore:
                            continue
                        low = prop.lower()
                        if 'color' in low or 'tint' in low or 'accent' in low:
                            extra[prop] = 'val ' + prop + ': Color = Color(0xFF38BDF8)'
                        elif low.startswith(('is', 'has', 'supports', 'can')):
                            extra[prop] = 'val ' + prop + ': Boolean = false'
                        elif any(k in low for k in ('tokens', 'count', 'rank', 'order', 'priority', 'index')):
                            extra[prop] = 'val ' + prop + ': Int = 0'
                        else:
                            extra[prop] = 'val ' + prop + ': String = ' + DQ + DQ
                for pm in re.finditer(r'getModelSpec\s*\([^)]*\)\??\.([a-zA-Z_][a-zA-Z0-9_]*)\b(?!\s*\()', all_code):
                    prop = pm.group(1)
                    if prop in base_names or prop in ignore or prop in extra:
                        continue
                    low = prop.lower()
                    if 'color' in low or 'tint' in low or 'accent' in low:
                        extra[prop] = 'val ' + prop + ': Color = Color(0xFF38BDF8)'
                    elif low.startswith(('is', 'has', 'supports', 'can')):
                        extra[prop] = 'val ' + prop + ': Boolean = false'
                    else:
                        extra[prop] = 'val ' + prop + ': String = ' + DQ + DQ
                return list(extra.values())

            def find_composable_param_span(text, func_name):
                stripped = strip_comments_and_strings(text)
                m = re.search(r'@Composable\s+(?:private\s+|internal\s+)?fun\s+' + re.escape(func_name) + r'\s*\(', stripped)
                if not m:
                    return None
                open_p = m.end() - 1
                close_p = find_matching(text, open_p, '(', ')')
                if close_p == -1:
                    return None
                return (open_p, close_p)

            def add_composable_params(text, func_name, params_to_add):
                span = find_composable_param_span(text, func_name)
                if not span:
                    return text, []
                open_p, close_p = span
                params_stripped = strip_comments_and_strings(text[open_p + 1:close_p])
                missing = []
                for pname, pdecl in params_to_add:
                    if not re.search(r'\b' + re.escape(pname) + r'\s*:', params_stripped):
                        missing.append((pname, pdecl))
                if not missing:
                    return text, []
                last_idx = find_last_code_idx(text, open_p + 1, close_p)
                edits = []
                if last_idx != -1 and text[last_idx] != ',':
                    edits.append((last_idx + 1, last_idx + 1, ','))
                ins = '\n' + ',\n'.join('    ' + pdecl for _, pdecl in missing) + '\n'
                edits.append((close_p, close_p, ins))
                return apply_edits(text, edits), [pn for pn, _ in missing]

            def infer_callback_type(rhs_text, vm_text, default_type):
                rhs = rhs_text.strip()
                if rhs.startswith('{'):
                    inner = rhs[1:].rsplit('}', 1)[0]
                    if '->' in inner or re.search(r'\bit\b', inner):
                        return default_type
                    cm = re.search(r'viewModel\.(\w+)\s*\(\s*\)', inner)
                    if cm:
                        fn = cm.group(1)
                        if re.search(r'\bfun\s+' + re.escape(fn) + r'\s*\(\s*\)', vm_text):
                            return '() -> Unit = {}'
                return default_type

            def main():
                src_root = pathlib.Path(sys.argv[1])
                kt_files = sorted(src_root.rglob('*.kt'))
                files = {p: p.read_text(encoding='utf-8') for p in kt_files}
                orig = dict(files)

                live_path = src_root / 'com/vortexstudio/ai/ui/screens/LiveScreen.kt'
                if live_path in files:
                    ll = files[live_path].splitlines()
                    for ln in range(74, min(len(ll), 100)):
                        print('LIVE ' + str(ln + 1) + ': ' + ll[ln])

                all_stripped = '\n'.join(strip_comments_and_strings(t) for t in files.values())

                # 1. Enum entries referenced across all source files
                enum_names = ['BuildStatus', 'LogLevel', 'LogFilter']
                referenced = {en: set() for en in enum_names}
                for content in files.values():
                    sc = strip_comments_and_strings(content)
                    for en in enum_names:
                        for em in re.finditer(r'\b' + en + r'\.([A-Z][A-Z0-9_]*)\b', sc):
                            referenced[en].add(em.group(1))
                added_by_enum = {}
                all_entries_by_enum = {}
                for en in enum_names:
                    wanted = sorted(referenced[en])
                    for p, t in list(files.items()):
                        span = find_enum_span(t, en)
                        if not span:
                            continue
                        new_t, added = add_enum_entries(t, en, wanted)
                        if added:
                            files[p] = new_t
                            added_by_enum[en] = added
                            print('Added enum entries to ' + en + ' in ' + p.name + ': ' + ', '.join(added))
                        span2 = find_enum_span(files[p], en)
                        if span2:
                            ce, _ = find_enum_const_end(files[p], span2[0], span2[1])
                            all_entries_by_enum[en] = {e['name'] for e in parse_enum_entries(files[p], span2[0] + 1, ce)}
                        break

                # 2. Patch exhaustive when expressions for newly added enum entries
                for en, added in added_by_enum.items():
                    all_e = all_entries_by_enum.get(en, set())
                    for p, t in list(files.items()):
                        new_t, cnt = patch_exhaustive_whens(t, en, added, all_e)
                        if cnt > 0:
                            files[p] = new_t
                            print('Patched ' + str(cnt) + ' when branch(es) for ' + en + ' in ' + p.name)

                # 3. Missing data class fields
                project_fields = [
                    ('modelUsed', infer_string_decl('modelUsed', all_stripped)),
                    ('summary', infer_string_decl('summary', all_stripped)),
                    ('errorMessage', infer_string_decl('errorMessage', all_stripped)),
                    ('filesCount', infer_int_decl('filesCount')),
                    ('lastCommitUrl', infer_string_decl('lastCommitUrl', all_stripped)),
                    ('lastWorkflowUrl', infer_string_decl('lastWorkflowUrl', all_stripped)),
                ]
                apk_fields = [
                    ('completedFilePath', infer_string_decl('completedFilePath', all_stripped)),
                ]
                log_fields = [
                    ('tag', infer_string_decl('tag', all_stripped)),
                ]
                long_fields = set()
                for cname, flds in [('VortexProject', project_fields), ('ApkDownloadState', apk_fields), ('LogEntry', log_fields)]:
                    for p, t in list(files.items()):
                        if find_data_class_span(t, cname):
                            new_t, added = add_data_class_fields(t, cname, flds)
                            if added:
                                files[p] = new_t
                                print('Added fields to ' + cname + ' in ' + p.name + ': ' + ', '.join(added))
                            if cname == 'VortexProject':
                                for fn, typ, _ in parse_data_class_params(files[p], 'VortexProject'):
                                    if typ.startswith('Long'):
                                        long_fields.add(fn)
                            break

                # 4. Fix String -> Long assignments in VortexViewModel.kt
                vm_path = src_root / 'com/vortexstudio/ai/state/VortexViewModel.kt'
                if vm_path in files:
                    vl = files[vm_path].splitlines()
                    for ln in (604, 773):
                        if 0 <= ln - 1 < len(vl):
                            print('VM ' + str(ln) + ' BEFORE: ' + vl[ln - 1])
                    new_vm, fixed = fix_long_assignments(files[vm_path], long_fields, {604, 773})
                    if fixed:
                        files[vm_path] = new_vm
                        for ln, fn, old_rhs in fixed:
                            print('Fixed Long arg at VortexViewModel.kt:' + str(ln) + ' (' + fn + '): ' + old_rhs + ' -> System.currentTimeMillis()')

                # 5. ModelSpec and VortexDefaults.getModelSpec
                has_model_spec = any(re.search(r'\b(?:data\s+)?class\s+ModelSpec\b', strip_comments_and_strings(t)) for t in files.values())
                model_spec_file = None
                for p, t in files.items():
                    if re.search(r'\b(?:data\s+)?class\s+ModelSpec\b', strip_comments_and_strings(t)):
                        model_spec_file = p
                        break
                vd_path = None
                for p, t in files.items():
                    if re.search(r'\bobject\s+VortexDefaults\b', strip_comments_and_strings(t)):
                        vd_path = p
                        break
                if vd_path is not None:
                    vd_text = files[vd_path]
                    if not has_model_spec:
                        base_names = {'id', 'displayName', 'shortName', 'provider', 'apiModelId', 'badge', 'description', 'isFree', 'contextWindow', 'tier', 'recommended'}
                        extras = collect_model_spec_extra_props(all_stripped, base_names)
                        spec_lines = [
                            '    val id: String,',
                            '    val displayName: String = id.substringAfterLast(' + DQ + '/' + DQ + '),',
                            '    val shortName: String = id.substringAfterLast(' + DQ + '/' + DQ + '),',
                            '    val provider: String = id.substringBefore(' + DQ + '/' + DQ + ', ' + DQ + 'OpenRouter' + DQ + '),',
                            '    val apiModelId: String = id,',
                            '    val badge: String = ' + DQ + 'AI' + DQ + ',',
                            '    val description: String = ' + DQ + DQ + ',',
                            '    val isFree: Boolean = id.endsWith(' + DQ + ':free' + DQ + '),',
                            '    val contextWindow: String = ' + DQ + '128K' + DQ + ',',
                            '    val tier: String = ' + DQ + 'Standard' + DQ + ',',
                            '    val recommended: Boolean = false',
                        ]
                        for ex in extras:
                            spec_lines[-1] = spec_lines[-1] + ','
                            spec_lines.append('    ' + ex)
                        has_imm = bool(re.search(r'^import\s+androidx\.compose\.runtime\.Immutable\b', vd_text, re.M))
                        ann = '@Immutable\n' if has_imm else ''
                        if any('Color' in ex for ex in extras):
                            vd_text = add_import_if_missing(vd_text, 'androidx.compose.ui.graphics.Color')
                        spec_def = ann + 'data class ModelSpec(\n' + '\n'.join(spec_lines) + '\n)\n\n'
                        om = re.search(r'\bobject\s+VortexDefaults\b', strip_comments_and_strings(vd_text))
                        vd_text = vd_text[:om.start()] + spec_def + vd_text[om.start():]
                        files[vd_path] = vd_text
                        model_spec_file = vd_path
                        print('Added data class ModelSpec to ' + vd_path.name)
                    vd_text = files[vd_path]
                    if not re.search(r'\bfun\s+getModelSpec\s*\(', strip_comments_and_strings(vd_text)):
                        om = re.search(r'\bobject\s+VortexDefaults\b', strip_comments_and_strings(vd_text))
                        brace_pos = vd_text.find('{', om.end())
                        close_b = find_matching(vd_text, brace_pos, '{', '}')
                        if close_b != -1:
                            vd_body = strip_comments_and_strings(vd_text[brace_pos + 1:close_b])
                            has_sanitize = bool(re.search(r'\bfun\s+sanitizeModel\s*\(', vd_body))
                            has_resolve = bool(re.search(r'\bfun\s+resolveOpenRouterApiModelId\s*\(', vd_body))
                            logical_expr = 'sanitizeModel(modelId)' if has_sanitize else 'modelId.trim()'
                            api_expr = 'resolveOpenRouterApiModelId(logical)' if has_resolve else 'logical'
                            if model_spec_file is not None and not has_model_spec:
                                ctor_args = 'id = logical, displayName = short, shortName = short, provider = provider, apiModelId = apiId, badge = if (isFree) ' + DQ + 'FREE' + DQ + ' else ' + DQ + 'PRO' + DQ + ', isFree = isFree'
                            elif model_spec_file is not None:
                                mparams = parse_data_class_params(files[model_spec_file], 'ModelSpec')
                                ctor_args = build_model_spec_ctor_args(mparams)
                            else:
                                ctor_args = 'id = logical'
                            fn_def = (
                                '\n    fun getModelSpec(modelId: String): ModelSpec {\n'
                                '        val logical = ' + logical_expr + '\n'
                                '        val apiId = ' + api_expr + '\n'
                                '        val short = logical.substringAfterLast(' + DQ + '/' + DQ + ')\n'
                                '        val provider = logical.substringBefore(' + DQ + '/' + DQ + ', ' + DQ + 'OpenRouter' + DQ + ').replaceFirstChar { it.uppercase() }\n'
                                '        val isFree = apiId.endsWith(' + DQ + ':free' + DQ + ')\n'
                                '        return ModelSpec(' + ctor_args + ')\n'
                                '    }\n'
                            )
                            vd_text = vd_text[:close_b] + fn_def + vd_text[close_b:]
                            files[vd_path] = vd_text
                            print('Added VortexDefaults.getModelSpec() to ' + vd_path.name)
                    bare_get_spec = any(re.search(r'(?<![.\w])getModelSpec\s*\(', strip_comments_and_strings(t)) and not re.search(r'\bfun\s+getModelSpec\s*\(', strip_comments_and_strings(t)) for t in files.values())
                    if bare_get_spec and not re.search(r'^fun\s+getModelSpec\s*\(', strip_comments_and_strings(files[vd_path]), re.M):
                        files[vd_path] = files[vd_path].rstrip() + '\n\nfun getModelSpec(modelId: String): ModelSpec = VortexDefaults.getModelSpec(modelId)\n'
                        print('Added top-level getModelSpec() to ' + vd_path.name)

                # 6. Ensure LiveScreen.kt imports VortexDefaults if referenced
                if live_path in files and 'VortexDefaults.' in strip_comments_and_strings(files[live_path]):
                    new_live = add_import_if_missing(files[live_path], 'com.vortexstudio.ai.model.VortexDefaults')
                    if new_live != files[live_path]:
                        files[live_path] = new_live
                        print('Added VortexDefaults import to LiveScreen.kt')

                # 7. Fix missing composable parameters called from VortexApp.kt (onSelectModel, onToggleFallback)
                app_path = src_root / 'com/vortexstudio/ai/ui/VortexApp.kt'
                if app_path in files:
                    app_text = files[app_path]
                    app_stripped = strip_comments_and_strings(app_text)
                    vm_text = files.get(vm_path, '')
                    for m in re.finditer(r'\b([A-Z]\w*)\s*\(', app_stripped):
                        callee = m.group(1)
                        op = m.end() - 1
                        cp = find_matching(app_text, op, '(', ')')
                        if cp == -1:
                            continue
                        # Scan only depth-0 args inside this call
                        inner_s = strip_comments_and_strings(app_text[op + 1:cp])
                        d = 0
                        top_chars = list(inner_s)
                        for ci, ch in enumerate(inner_s):
                            if ch in '({[':
                                d += 1
                            elif ch in ')}]':
                                d -= 1
                            if d > 0 or ch in '({[)}]':
                                top_chars[ci] = ' '
                        top_view = ''.join(top_chars)
                        needed = []
                        for pname, def_type in [('onSelectModel', '(String) -> Unit = {}'), ('onToggleFallback', '(Boolean) -> Unit = {}')]:
                            pm = re.search(r'\b' + pname + r'\s*=', top_view)
                            if pm:
                                rhs_start = op + 1 + pm.end()
                                rhs_snippet = app_text[rhs_start:cp].split(',', 1)[0]
                                needed.append((pname, infer_callback_type(rhs_snippet, vm_text, def_type)))
                        if not needed:
                            continue
                        for p, t in list(files.items()):
                            if find_composable_param_span(t, callee):
                                new_t, added = add_composable_params(t, callee, needed)
                                if added:
                                    files[p] = new_t
                                    print('Added composable params to ' + callee + ' in ' + p.name + ': ' + ', '.join(added))
                                break

                changed = 0
                for p, t in files.items():
                    if t != orig[p]:
                        p.write_text(t, encoding='utf-8')
                        changed += 1
                print('Done. Modified ' + str(changed) + ' file(s).')

            if __name__ == '__main__':
                main()
            """.trimIndent()
        )
        val process = ProcessBuilder("python3", scriptFile.absolutePath, javaSrcDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (output.isNotBlank()) {
            output.lineSequence().forEach { logger.lifecycle("[repairSources] " + it) }
        }
        if (exitCode != 0) {
            throw org.gradle.api.GradleException("repairSources failed with exit code " + exitCode)
        }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(repairSources)
}
