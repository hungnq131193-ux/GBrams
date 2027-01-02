#!/usr/bin/env python3
"""Self-contained end-to-end builder for GBrams-X.Y.Z-vi.apk (works identically on local workstation & GitHub Actions)."""
import glob
import hashlib
import os
import re
import shutil
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor

import build_gboard_stubs

CLEAN = os.path.dirname(os.path.abspath(__file__))
TOOLS_DIR = os.path.join(CLEAN, "tools")


def resolve_target_version() -> str:
    env_v = os.environ.get("GBRAMS_VERSION", "").strip()
    if env_v:
        return env_v.lstrip("vV")
    vf = os.path.join(CLEAN, "VERSION")
    if os.path.isfile(vf):
        return open(vf, "r", encoding="utf-8").read().strip().lstrip("vV")
    return "1.0.3"


def find_sdk_roots():
    roots = []
    for k in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        v = os.environ.get(k, "").strip()
        if v and os.path.isdir(v):
            roots.append(v)
    for p in ("/root/android-sdk", "/root/Android/Sdk", "/usr/local/lib/android/sdk", "/opt/android-sdk"):
        if os.path.isdir(p) and p not in roots:
            roots.append(p)
    return roots


def resolve_build_tools() -> str:
    env_bt = os.environ.get("ANDROID_BUILD_TOOLS", "").strip()
    if env_bt and os.path.isdir(env_bt):
        return env_bt
    candidates = []
    for sr in find_sdk_roots():
        for d in glob.glob(os.path.join(sr, "build-tools", "*")):
            if os.path.isfile(os.path.join(d, "d8")) and os.path.isfile(os.path.join(d, "zipalign")):
                candidates.append(d)
    assert candidates, "Android SDK build-tools not found!"
    candidates.sort(key=lambda p: [int(x) if x.isdigit() else 0 for x in os.path.basename(p).split(".")])
    return candidates[-1]


def resolve_android_jar() -> str:
    env_aj = os.environ.get("ANDROID_JAR", "").strip()
    if env_aj and os.path.isfile(env_aj):
        return env_aj
    candidates = []
    for sr in find_sdk_roots():
        for j in glob.glob(os.path.join(sr, "platforms", "android-*", "android.jar")):
            candidates.append(j)
    assert candidates, "Android SDK platform android.jar not found!"
    candidates.sort(key=lambda p: [int(x) if x.isdigit() else 0 for x in os.path.basename(os.path.dirname(p)).replace("android-", "").split(".")])
    return candidates[-1]


def resolve_apktool_jar() -> str:
    for p in (
        os.environ.get("APKTOOL_JAR", "").strip(),
        os.path.join(TOOLS_DIR, "apktool.jar"),
        "/opt/openclaw/tools/apktool.jar",
    ):
        if p and os.path.isfile(p):
            return p
    raise FileNotFoundError("apktool.jar not found (set APKTOOL_JAR or place tools/apktool.jar)")


BT = resolve_build_tools()
ANDROID_JAR = resolve_android_jar()
APKTOOL_JAR = resolve_apktool_jar()
TARGET_VERSION = resolve_target_version()

IN_APK = os.path.join(CLEAN, "input", "199580_GboardSamsung_v18_5_4_993608717_release_arm64_v8a_GboardSamsung.apk")
LIQUID_APK = os.path.join(CLEAN, "input", "LiquidGboard-18.6.3.1002251336-release-arm64-v8a.apk")
UNSIGNED_APK = os.path.join(CLEAN, "out", "unsigned.apk")
ALIGNED_APK = os.path.join(CLEAN, "out", "aligned.apk")
FINAL_APK = os.path.join(CLEAN, "out", f"GBrams-{TARGET_VERSION}-vi.apk")

KEYSTORE = os.environ.get("GBRAMS_KEYSTORE_FILE", "").strip() or os.path.join(CLEAN, "keystore", "liquidgboard-brams.jks")
if not os.path.isfile(KEYSTORE) and os.path.isfile("/opt/openclaw/gboard-mod/keystore/liquidgboard-brams.jks"):
    KEYSTORE = "/opt/openclaw/gboard-mod/keystore/liquidgboard-brams.jks"
KEY_ALIAS = os.environ.get("GBRAMS_KEY_ALIAS", "").strip() or "liquidgboard"
KEY_PASS = os.environ.get("GBRAMS_KEYSTORE_PASSWORD", "").strip() or "liquidgboard"


def run(cmd, cwd=CLEAN):
    print(">>", " ".join(cmd))
    res = subprocess.run(cmd, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if res.stdout.strip():
        print(res.stdout.rstrip())
    if res.returncode != 0:
        raise RuntimeError(f"Command failed ({res.returncode}): {' '.join(cmd)}")


def collect_files(root_dir, suffix):
    out = []
    for dp, _, fns in os.walk(root_dir):
        for fn in fns:
            if fn.endswith(suffix):
                out.append(os.path.join(dp, fn))
    return sorted(out)


def ensure_base_apk_and_prebuilts():
    os.makedirs(os.path.join(CLEAN, "input"), exist_ok=True)
    os.makedirs(os.path.join(CLEAN, "out_dex"), exist_ok=True)
    os.makedirs(os.path.join(CLEAN, "out_res"), exist_ok=True)

    if not os.path.isfile(IN_APK):
        parts = sorted(glob.glob(os.path.join(CLEAN, "prebuilt", "base_gboard.apk.part*")))
        assert parts, f"Missing {IN_APK} and no prebuilt/base_gboard.apk.part* found!"
        h = hashlib.sha256()
        with open(IN_APK, "wb") as out_f:
            for p in parts:
                chunk = open(p, "rb").read()
                h.update(chunk)
                out_f.write(chunk)
        sha_file = os.path.join(CLEAN, "prebuilt", "base_gboard.apk.sha256")
        if os.path.isfile(sha_file):
            exp = open(sha_file, "r", encoding="utf-8").read().strip()
            assert h.hexdigest() == exp, f"Base APK SHA-256 mismatch: {h.hexdigest()} != {exp}"
        print(f"Reassembled {IN_APK} ({os.path.getsize(IN_APK):,} bytes, SHA-256 verified).")

    c10_out = os.path.join(CLEAN, "out_dex", "classes10.dex")
    bres_out = os.path.join(CLEAN, "out_res", "brams_res.apk")
    if not os.path.isfile(c10_out) and os.path.isfile(os.path.join(CLEAN, "prebuilt", "classes10.dex")):
        shutil.copy2(os.path.join(CLEAN, "prebuilt", "classes10.dex"), c10_out)
    if not os.path.isfile(bres_out) and os.path.isfile(os.path.join(CLEAN, "prebuilt", "brams_res.apk")):
        shutil.copy2(os.path.join(CLEAN, "prebuilt", "brams_res.apk"), bres_out)
    if not (os.path.isfile(c10_out) and os.path.isfile(bres_out)):
        run(["python3", os.path.join(CLEAN, "build_brams_core.py")])

    c11_out = os.path.join(CLEAN, "out_dex", "classes11.dex")
    c11_prebuilt = os.path.join(CLEAN, "prebuilt", "classes11.dex")
    if os.path.isfile(c11_prebuilt):
        shutil.copy2(c11_prebuilt, c11_out)
    elif os.path.isfile(LIQUID_APK):
        with zipfile.ZipFile(LIQUID_APK, "r") as lzf:
            open(c11_out, "wb").write(lzf.read("classes6.dex"))
    assert os.path.isfile(c11_out), "Missing verbatim LiquidGboard 18.6.3 classes11.dex!"

    c12_out = os.path.join(CLEAN, "out_dex", "classes12.dex")
    c12_prebuilt = os.path.join(CLEAN, "prebuilt", "classes12.dex")
    smart_so = os.path.join(CLEAN, "prebuilt", "smart_ime", "libsmart_ime_core.so")
    smart_pack = os.path.join(CLEAN, "prebuilt", "smart_ime", "smart_dict_pack.bin")
    smart_stub = os.path.join(CLEAN, "smart_stubs", "com", "bramsgboard", "smart", "SmartNativeBridge.java")
    if os.path.isfile(c12_prebuilt):
        shutil.copy2(c12_prebuilt, c12_out)
    if not (os.path.isfile(c12_out) and os.path.isfile(smart_stub)):
        run(["python3", os.path.join(CLEAN, "build_smart_ime_core.py")])
    assert os.path.isfile(c12_out) and os.path.isfile(smart_so) and os.path.isfile(smart_pack), (
        "Missing prebuilt smart_ime native core / dict pack / classes12.dex!"
    )

    dictation_so = os.path.join(CLEAN, "prebuilt", "voice_ime", "libdictation_jni.so")
    if not os.path.isfile(dictation_so) and os.path.isfile(LIQUID_APK):
        os.makedirs(os.path.dirname(dictation_so), exist_ok=True)
        with zipfile.ZipFile(LIQUID_APK, "r") as lzf:
            open(dictation_so, "wb").write(lzf.read("lib/arm64-v8a/libdictation_jni.so"))
    assert os.path.isfile(dictation_so), "Missing prebuilt/voice_ime/libdictation_jni.so for Voice Dictation!"


def sync_version_constant_in_source():
    hig_path = os.path.join(CLEAN, "src", "com", "bramsgboard", "mod", "AppleHigUi.java")
    src = open(hig_path, "r", encoding="utf-8").read()
    updated = re.sub(
        r'public static final String GBRAMS_VERSION = "[^"]+";',
        f'public static final String GBRAMS_VERSION = "{TARGET_VERSION}";',
        src,
        count=1,
    )
    if updated != src:
        open(hig_path, "w", encoding="utf-8").write(updated)


def ensure_smali_trees_and_overlay():
    with zipfile.ZipFile(IN_APK, "r") as zf:
        for idx, dex_name in [(1, "classes.dex"), (2, "classes2.dex"), (5, "classes5.dex"), (6, "classes6.dex")]:
            bsm_dir = os.path.join(CLEAN, f"bsm_c{idx}")
            if not os.path.isdir(bsm_dir):
                os.makedirs(os.path.join(CLEAN, "orig_dex"), exist_ok=True)
                tmp_dex = os.path.join(CLEAN, "orig_dex", dex_name)
                open(tmp_dex, "wb").write(zf.read(dex_name))
                run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "DisassembleDex", tmp_dex, bsm_dir, "29"])
            patch_root = os.path.join(CLEAN, "smali_patches", f"c{idx}")
            if os.path.isdir(patch_root):
                for dp, _, fns in os.walk(patch_root):
                    for fn in fns:
                        if fn.endswith(".smali"):
                            sp = os.path.join(dp, fn)
                            rel = os.path.relpath(sp, patch_root)
                            dst = os.path.join(bsm_dir, rel)
                            os.makedirs(os.path.dirname(dst), exist_ok=True)
                            shutil.copy2(sp, dst)


def patch_arsc_gbrams(arsc: bytes) -> bytes:
    old_app = b"\r\rGboardSamsung\x00"
    new_app = b"\x06\x06GBrams\x00\x00\x00\x00\x00\x00\x00\x00"
    assert len(old_app) == len(new_app)
    assert arsc.count(old_app) == 1, f"Expected 1 GboardSamsung in resources.arsc, got {arsc.count(old_app)}"
    arsc = arsc.replace(old_app, new_app, 1)

    old_vi = b"\x0e\x12" + "Cài đặt Gboard".encode("utf-8") + b"\x00"
    new_vi = b"\x0e\x12" + "Cài đặt GBrams".encode("utf-8") + b"\x00"
    assert len(old_vi) == len(new_vi)
    assert arsc.count(old_vi) == 1, f"Expected 1 'Cài đặt Gboard' in resources.arsc, got {arsc.count(old_vi)}"
    arsc = arsc.replace(old_vi, new_vi, 1)

    old_en = b"\x0f\x0fGboard settings\x00"
    new_en = b"\x0f\x0fGBrams settings\x00"
    assert len(old_en) == len(new_en)
    assert arsc.count(old_en) == 1, f"Expected 1 'Gboard settings' in resources.arsc, got {arsc.count(old_en)}"
    arsc = arsc.replace(old_en, new_en, 1)
    return arsc


def main():
    # 0. Prepare prebuilts, launcher icons, and smali helper classes
    ensure_base_apk_and_prebuilts()
    sync_version_constant_in_source()
    run(["python3", os.path.join(CLEAN, "build_gbrams_icons.py")])
    run(["javac", "-cp", APKTOOL_JAR, "AssembleDex.java", "DisassembleDex.java"], cwd=TOOLS_DIR)
    ensure_smali_trees_and_overlay()

    # 1. Compile compile-time Brams + Gboard + Liquid stubs -> stub_cls/, then compile mod sources + bridges -> cls/
    shutil.rmtree(os.path.join(CLEAN, "stub_cls"), ignore_errors=True)
    os.makedirs(os.path.join(CLEAN, "stub_cls"), exist_ok=True)
    stub_srcs = (
        collect_files(os.path.join(CLEAN, "brams_stubs"), ".java")
        + collect_files(os.path.join(CLEAN, "gboard_stubs"), ".java")
        + collect_files(os.path.join(CLEAN, "liquid_stubs"), ".java")
        + collect_files(os.path.join(CLEAN, "smart_stubs"), ".java")
    )
    run([
        "javac", "-source", "8", "-target", "8",
        "-bootclasspath", ANDROID_JAR,
        "-classpath", ANDROID_JAR,
        "-d", os.path.join(CLEAN, "stub_cls"),
        *stub_srcs,
    ])
    build_gboard_stubs.generate(os.path.join(CLEAN, "stub_cls"))

    shutil.rmtree(os.path.join(CLEAN, "cls"), ignore_errors=True)
    os.makedirs(os.path.join(CLEAN, "cls"), exist_ok=True)
    srcs = (
        sorted(glob.glob(os.path.join(CLEAN, "src", "com", "bramsgboard", "mod", "*.java")))
        + sorted(glob.glob(os.path.join(CLEAN, "src_liquid", "com", "liquidglass", "kb", "*.java")))
        + sorted(glob.glob(os.path.join(CLEAN, "src_root", "*.java")))
    )
    run([
        "javac", "-source", "8", "-target", "8",
        "-bootclasspath", ANDROID_JAR,
        "-classpath", f"{CLEAN}/stub_cls:{ANDROID_JAR}",
        "-d", os.path.join(CLEAN, "cls"),
        *srcs,
    ])

    # 2. Run JVM unit test suite (TestCleanBrams)
    shutil.rmtree(os.path.join(CLEAN, "test_cls"), ignore_errors=True)
    os.makedirs(os.path.join(CLEAN, "test_cls"), exist_ok=True)
    run([
        "javac", "-source", "8", "-target", "8",
        "-classpath", ANDROID_JAR,
        "-d", os.path.join(CLEAN, "test_cls"),
        *collect_files(os.path.join(CLEAN, "test_shims"), ".java"),
    ])
    run([
        "javac", "-source", "8", "-target", "8",
        "-classpath", f"{CLEAN}/test_cls:{CLEAN}/cls:{CLEAN}/stub_cls:{ANDROID_JAR}",
        "-d", os.path.join(CLEAN, "test_cls"),
        os.path.join(CLEAN, "TestCleanBrams.java"),
    ])
    run(["java", "-cp", f"{CLEAN}/test_cls:{CLEAN}/cls:{CLEAN}/stub_cls:{ANDROID_JAR}", "com.bramsgboard.mod.TestCleanBrams"])

    # 3. Build classes9.dex via d8
    shutil.rmtree(os.path.join(CLEAN, "dx"), ignore_errors=True)
    os.makedirs(os.path.join(CLEAN, "dx"), exist_ok=True)
    class_files = collect_files(os.path.join(CLEAN, "cls"), ".class")
    stub_jar = os.path.join(CLEAN, "stub_cls.jar")
    if os.path.exists(stub_jar):
        os.remove(stub_jar)
    run(["jar", "cf", stub_jar, "-C", os.path.join(CLEAN, "stub_cls"), "."])
    print(f"Packaging {len(class_files)} .class files into classes9.dex...")
    run([
        os.path.join(BT, "d8"),
        "--min-api", "29",
        "--lib", ANDROID_JAR,
        "--classpath", stub_jar,
        "--output", os.path.join(CLEAN, "dx"),
        *class_files,
    ])

    # 4. Patch binary XMLs
    env = os.environ.copy()
    env["GBRAMS_VERSION"] = TARGET_VERSION
    res = subprocess.run(["python3", os.path.join(CLEAN, "patch_clean_axml.py")], cwd=CLEAN, env=env,
                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if res.stdout.strip():
        print(res.stdout.rstrip())
    if res.returncode != 0:
        raise RuntimeError("patch_clean_axml.py failed")

    # 5. Reassemble patched DEXes
    with ThreadPoolExecutor(max_workers=2) as pool:
        list(pool.map(
            lambda idx: run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "AssembleDex",
                             os.path.join(CLEAN, f"bsm_c{idx}"),
                             os.path.join(CLEAN, "out_dex", "classes.dex" if idx == 1 else f"classes{idx}.dex"), "29"]),
            (1, 2, 5, 6)))
    shutil.copy2(os.path.join(CLEAN, "dx", "classes.dex"), os.path.join(CLEAN, "out_dex", "classes9.dex"))

    # 6. Repackage APK
    os.makedirs(os.path.join(CLEAN, "out"), exist_ok=True)
    for f in (UNSIGNED_APK, ALIGNED_APK, FINAL_APK):
        if os.path.exists(f):
            os.remove(f)

    layer_png = open(os.path.join(CLEAN, "out_res", "ic_gboardsamsung_launcher_layer.png"), "rb").read()
    legacy_png = open(os.path.join(CLEAN, "out_res", "ic_gboardsamsung_app.png"), "rb").read()

    replacements = {
        "AndroidManifest.xml": open(os.path.join(CLEAN, "patched_xml", "AndroidManifest.xml"), "rb").read(),
        "res/aYz.xml": open(os.path.join(CLEAN, "patched_xml", "res", "aYz.xml"), "rb").read(),
        "res/B_o.xml": open(os.path.join(CLEAN, "patched_xml", "res", "B_o.xml"), "rb").read(),
        "res/IeH.xml": open(os.path.join(CLEAN, "patched_xml", "res", "IeH.xml"), "rb").read(),
        "res/0CM.xml": open(os.path.join(CLEAN, "patched_xml", "res", "0CM.xml"), "rb").read(),
        "res/a0i.xml": open(os.path.join(CLEAN, "patched_xml", "res", "a0i.xml"), "rb").read(),
        "res/8Cq.xml": open(os.path.join(CLEAN, "patched_xml", "res", "8Cq.xml"), "rb").read(),
        "res/aa5.xml": open(os.path.join(CLEAN, "patched_xml", "res", "aa5.xml"), "rb").read(),
        "res/nBM.xml": open(os.path.join(CLEAN, "patched_xml", "res", "nBM.xml"), "rb").read(),
        "res/7Yf1.xml": open(os.path.join(CLEAN, "patched_xml", "res", "7Yf1.xml"), "rb").read(),
        "res/Ki_.xml": open(os.path.join(CLEAN, "patched_xml", "res", "Ki_.xml"), "rb").read(),
        "res/31D.xml": open(os.path.join(CLEAN, "patched_xml", "res", "31D.xml"), "rb").read(),
        "res/drawable-nodpi/ic_gboardsamsung_launcher_layer.png": layer_png,
        "res/drawable-night-nodpi/ic_gboardsamsung_launcher_layer.png": layer_png,
        "res/mipmap-xxxhdpi/ic_gboardsamsung_app.png": legacy_png,
        "classes.dex": open(os.path.join(CLEAN, "out_dex", "classes.dex"), "rb").read(),
        "classes2.dex": open(os.path.join(CLEAN, "out_dex", "classes2.dex"), "rb").read(),
        "classes5.dex": open(os.path.join(CLEAN, "out_dex", "classes5.dex"), "rb").read(),
        "classes6.dex": open(os.path.join(CLEAN, "out_dex", "classes6.dex"), "rb").read(),
    }

    wav_dir = os.path.join(CLEAN, "prebuilt", "brams_snd")
    if not os.path.isdir(wav_dir):
        wav_dir = "/opt/openclaw/gboard-mod/brams_raw/res/raw"
    wav_files = sorted(glob.glob(os.path.join(wav_dir, "snd_*.wav")))
    assert len(wav_files) == 231, f"Expected 231 wavs, found {len(wav_files)}"

    stripped_theme_assets = 0
    with zipfile.ZipFile(IN_APK, "r") as zin, zipfile.ZipFile(UNSIGNED_APK, "w") as zout:
        for info in zin.infolist():
            fn = info.filename
            if fn.startswith("META-INF/") and (
                fn.endswith(".SF") or fn.endswith(".RSA") or fn.endswith(".DSA") or fn == "META-INF/MANIFEST.MF"
            ):
                continue
            if fn.startswith("assets/gboard-custom-themes/") or fn.startswith("assets/settings-previews/customtheme/"):
                stripped_theme_assets += 1
                continue

            ni = zipfile.ZipInfo(fn)
            ni.date_time = (2026, 1, 1, 0, 0, 0)
            ni.external_attr = info.external_attr
            if fn == "resources.arsc" or fn.endswith(".so"):
                ni.compress_type = zipfile.ZIP_STORED
            else:
                ni.compress_type = info.compress_type

            if fn == "resources.arsc":
                raw = patch_arsc_gbrams(zin.read(fn))
            else:
                raw = replacements.get(fn)
                if raw is None:
                    raw = zin.read(fn)
            zout.writestr(ni, raw)

        for dex_name in ("classes9.dex", "classes10.dex", "classes11.dex", "classes12.dex"):
            ni_dex = zipfile.ZipInfo(dex_name)
            ni_dex.date_time = (2026, 1, 1, 0, 0, 0)
            ni_dex.compress_type = zipfile.ZIP_DEFLATED
            zout.writestr(ni_dex, open(os.path.join(CLEAN, "out_dex", dex_name), "rb").read())

        ni_smart_so = zipfile.ZipInfo("lib/arm64-v8a/libsmart_ime_core.so")
        ni_smart_so.date_time = (2026, 1, 1, 0, 0, 0)
        ni_smart_so.compress_type = zipfile.ZIP_STORED
        zout.writestr(
            ni_smart_so,
            open(os.path.join(CLEAN, "prebuilt", "smart_ime", "libsmart_ime_core.so"), "rb").read(),
        )

        ni_dict_so = zipfile.ZipInfo("lib/arm64-v8a/libdictation_jni.so")
        ni_dict_so.date_time = (2026, 1, 1, 0, 0, 0)
        ni_dict_so.compress_type = zipfile.ZIP_STORED
        zout.writestr(
            ni_dict_so,
            open(os.path.join(CLEAN, "prebuilt", "voice_ime", "libdictation_jni.so"), "rb").read(),
        )

        ni_smart_pack = zipfile.ZipInfo("assets/smart_ime/smart_dict_pack.bin")
        ni_smart_pack.date_time = (2026, 1, 1, 0, 0, 0)
        ni_smart_pack.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(
            ni_smart_pack,
            open(os.path.join(CLEAN, "prebuilt", "smart_ime", "smart_dict_pack.bin"), "rb").read(),
        )

        ni_res = zipfile.ZipInfo("assets/brams_res.apk")
        ni_res.date_time = (2026, 1, 1, 0, 0, 0)
        ni_res.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(ni_res, open(os.path.join(CLEAN, "out_res", "brams_res.apk"), "rb").read())

        for wf in wav_files:
            arc_name = "assets/brams_snd/" + os.path.basename(wf)
            ni = zipfile.ZipInfo(arc_name)
            ni.date_time = (2026, 1, 1, 0, 0, 0)
            ni.compress_type = zipfile.ZIP_STORED
            zout.writestr(ni, open(wf, "rb").read())

    print(f"Stripped {stripped_theme_assets} stock Gboard custom-theme asset files.")

    # 7. Align (16KB page for native .so + 4-byte for ZIP_STORED) and sign (v2 + v3)
    run([os.path.join(BT, "zipalign"), "-f", "-P", "16", "4", UNSIGNED_APK, ALIGNED_APK])
    run([
        os.path.join(BT, "apksigner"), "sign",
        "--ks", KEYSTORE,
        "--ks-key-alias", KEY_ALIAS,
        "--ks-pass", f"pass:{KEY_PASS}",
        "--key-pass", f"pass:{KEY_PASS}",
        "--min-sdk-version", "24",
        "--v1-signing-enabled", "false",
        "--v2-signing-enabled", "true",
        "--v3-signing-enabled", "true",
        "--out", FINAL_APK,
        ALIGNED_APK,
    ])
    os.remove(UNSIGNED_APK)
    os.remove(ALIGNED_APK)
    if os.path.isdir("/root"):
        try:
            os.makedirs("/root/mod-apks", exist_ok=True)
            shutil.copy2(FINAL_APK, f"/root/mod-apks/GBrams-{TARGET_VERSION}-vi.apk")
        except PermissionError:
            pass
    print(f"Built signed APK: {FINAL_APK} ({os.path.getsize(FINAL_APK):,} bytes)")


if __name__ == "__main__":
    main()
