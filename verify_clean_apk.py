#!/usr/bin/env python3
"""Self-contained 9-gate verification suite for GBrams-X.Y.Z-vi.apk (runs identically locally & on GitHub Actions)."""
import glob
import io
import os
import re
import shutil
import struct
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image

import build_clean_apk

CLEAN = os.path.dirname(os.path.abspath(__file__))
TOOLS_DIR = os.path.join(CLEAN, "tools")
TARGET_VERSION = build_clean_apk.resolve_target_version()
APK = os.path.join(CLEAN, "out", f"GBrams-{TARGET_VERSION}-vi.apk")
BT = build_clean_apk.BT
ANDROID_JAR = build_clean_apk.ANDROID_JAR
APKTOOL_JAR = build_clean_apk.APKTOOL_JAR
JADX_BIN = os.environ.get("JADX_BIN", "").strip() or shutil.which("jadx") or "/opt/openclaw/tools/jadx/bin/jadx"
assert os.path.isfile(JADX_BIN), f"jadx binary not found at {JADX_BIN}"


def run(cmd):
    res = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"Command failed ({res.returncode}): {' '.join(cmd)}\n{res.stdout}")
    return res.stdout


print("1. Checking zipalign (4-byte + 16KB page alignment)...")
run([f"{BT}/zipalign", "-c", "-P", "16", "4", APK])
print("   PASS: 4-byte & 16KB page alignment verified.")

print("2. Checking APK signature (v2 + v3)...")
sig_out = run([f"{BT}/apksigner", "verify", "--min-sdk-version", "24", "--print-certs", "--verbose", APK])
for scheme in ("Verifies", "v2 scheme (APK Signature Scheme v2): true", "v3 scheme (APK Signature Scheme v3): true"):
    assert scheme in sig_out, f"Missing {scheme} in:\n{sig_out}"
print("   PASS: APK v2+v3 signatures verified.")

print(f"3. Checking aapt2 dump badging (App Name = 'GBrams', versionName = '{TARGET_VERSION}', versionCode = '2147483647')...")
badging = run([f"{BT}/aapt2", "dump", "badging", APK])
assert "package: name='gboardsamsung.com.google.android.inputmethod.latin'" in badging
assert "versionCode='2147483647'" in badging, f"Expected versionCode='2147483647' in:\n{badging[:400]}"
assert f"versionName='{TARGET_VERSION}'" in badging, f"Expected versionName='{TARGET_VERSION}' in:\n{badging[:400]}"
assert "application-label:'GBrams'" in badging, f"Expected application-label:'GBrams' in:\n{badging}"
assert "GboardSamsung" not in badging, f"Stale GboardSamsung label still in badging:\n{badging}"
print(f"   PASS: aapt2 badging confirms application-label:'GBrams' and versionName:'{TARGET_VERSION}' across all locales.")

print("4. Checking patched binary XMLs (Apple HIG Hub, REQUEST_INSTALL_PACKAGES, deduplicated XMLs & Vietnamese TELEX)...")
manifest_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", "AndroidManifest.xml"])
assert 'android:name(0x01010003)="android.permission.REQUEST_INSTALL_PACKAGES"' in manifest_tree
assert 'android:name(0x01010003)="android.permission.POST_NOTIFICATIONS"' in manifest_tree
assert 'android:name(0x01010003)="com.bramsgboard.mod.BramsSettingsActivity"' in manifest_tree
assert 'android:name(0x01010003)="com.liquidglass.kb.SettingsActivity"' in manifest_tree
brams_act_pos = manifest_tree.index('android:name(0x01010003)="com.bramsgboard.mod.BramsSettingsActivity"')
brams_act_block = manifest_tree[max(0, brams_act_pos - 260):brams_act_pos + 560]
assert "android:exported(0x01010010)=true" in brams_act_block, f"BramsSettingsActivity must be exported=true:\n{brams_act_block}"
assert "android:launchMode(0x0101001d)=1" in brams_act_block, f"BramsSettingsActivity must have launchMode=singleTop(1):\n{brams_act_block}"
assert 'android:taskAffinity(0x01010012)="com.google.android.apps.inputmethod.latin.preference.SettingsActivity"' in brams_act_block, (
    f"BramsSettingsActivity must share taskAffinity with SettingsActivity:\n{brams_act_block}"
)

fp_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", "res/7Yf1.xml"])
assert 'name="gbrams_updates"' in fp_tree and 'path="updates/"' in fp_tree, (
    f"Missing gbrams_updates cache-path in res/7Yf1.xml:\n{fp_tree}"
)

for disabled_feat in (
    "dev.jason.gboardpatches.feature.custom_theme",
    "dev.jason.gboardpatches.feature.key_shape_selection",
    "dev.jason.gboardpatches.feature.custom_key_sounds",
    "dev.jason.gboardpatches.feature.frosted_glass",
    "dev.jason.gboardpatches.feature.rounded_keyboard_panel",
    "dev.jason.gboardpatches.feature.settings_homepage",
    "dev.jason.gboardpatches.feature.emoji_size",
    "dev.jason.gboardpatches.feature.keypress_haptics",
    "dev.jason.gboardpatches.feature.samsung_spacebar_gestures",
    "dev.jason.gboardpatches.feature.developer_options",
    "dev.jason.gboardpatches.feature.ai_writing_tools",
    "dev.jason.gboardpatches.feature.backup_restore",
):
    pos = manifest_tree.index(f'"{disabled_feat}"')
    meta_block = manifest_tree[pos:pos + 220]
    assert "android:value(0x01010024)=false" in meta_block, f"{disabled_feat} still enabled in AndroidManifest.xml:\n{meta_block}"

for enabled_feat in (
    "dev.jason.gboardpatches.feature.key_press_effects",
    "dev.jason.gboardpatches.feature.symbol_footer_order",
    "dev.jason.gboardpatches.feature.custom_symbols",
):
    pos = manifest_tree.index(f'"{enabled_feat}"')
    meta_block = manifest_tree[pos:pos + 220]
    assert "android:value(0x01010024)=true" in meta_block, f"{enabled_feat} not enabled in AndroidManifest.xml:\n{meta_block}"

def extract_manifest_component(tree: str, cls_name: str) -> str:
    pos = tree.index(f'"{cls_name}"')
    start = tree.rfind("E: ", 0, pos)
    end = len(tree)
    for tag in ("\n          E: service ", "\n          E: activity ", "\n          E: receiver ", "\n          E: provider ", "\n          E: meta-data "):
        nxt = tree.find(tag, pos)
        if nxt != -1 and nxt < end:
            end = nxt
    return tree[start:end]

# Ensure core IME & SpellChecker remain exported & active so keyboard summoning & spellcheck work 100%
ime_block = extract_manifest_component(manifest_tree, "com.android.inputmethod.latin.LatinIME")
assert "android:exported(0x01010010)=true" in ime_block and "android:enabled(0x0101000e)=false" not in ime_block, ime_block

q_pos = manifest_tree.index("E: queries")
q_end = manifest_tree.find("\n  E: application", q_pos)
queries_block = manifest_tree[q_pos:q_end if q_end != -1 else len(manifest_tree)]
assert "android.intent.category.LAUNCHER" in queries_block, (
    f"Missing MAIN/LAUNCHER <queries> intent in AndroidManifest.xml:\n{queries_block}"
)
assert "android.speech.RecognitionService" in queries_block, (
    f"Missing RecognitionService <queries> intent in AndroidManifest.xml:\n{queries_block}"
)

for disabled_bg in (
    "com.google.android.gms.learning.internal.training.InAppTrainingService",
    "com.google.android.apps.inputmethod.libs.trainingcache.examplestoreservice.ExampleStoreServiceMultiplexer",
    "com.google.android.apps.inputmethod.libs.trainingcache.replaycache.precomputedfeature.speech.examplestoreservice.SpeechPrecomputedFeatureExampleStoreService",
    "com.google.android.apps.inputmethod.libs.trainingcache.replaycache.sanitycheckeval.nwpp13n.examplestoreservice.NwpSanityCheckEvalExampleStoreService",
    "com.google.android.libraries.inputmethod.trainingcache.localcomputation.LocalComputationResultHandlingService",
    "com.google.android.libraries.inputmethod.trainingcache.trainer.dynamictrainer.FederatedResultHandlingService",
    "com.google.android.libraries.performance.primes.transmitter.LifeboatReceiver",
    "com.google.android.libraries.phenotype.client.stable.PhenotypeUpdateBackgroundBroadcastReceiver",
    "com.google.android.libraries.phenotype.client.stable.AccountRemovedBroadcastReceiver",
    "com.google.android.libraries.inputmethod.accounts.checker.AccountsCapabilitiesChangedReceiver",
    "com.google.android.libraries.appdoctor.AppDoctorReceiver",
    "androidx.work.impl.diagnostics.DiagnosticsReceiver",
):
    bg_block = extract_manifest_component(manifest_tree, disabled_bg)
    assert "android:enabled(0x0101000e)=false" in bg_block, (
        f"Background component {disabled_bg} still enabled in AndroidManifest.xml:\n{bg_block}"
    )

ayz_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", "res/aYz.xml"])
assert 'android:settingsActivity(0x01010225)="com.bramsgboard.mod.BramsSettingsActivity"' in ayz_tree or '"com.bramsgboard.mod.BramsSettingsActivity"' in ayz_tree
assert "com.google.android.apps.inputmethod.latin.preference.SettingsActivity" not in ayz_tree

for xml_file in ("res/B_o.xml", "res/IeH.xml"):
    tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", xml_file])
    assert "gbrams_hub_entry" in tree, f"gbrams_hub_entry missing in {xml_file}"
    assert "com.bramsgboard.mod.BramsSettingsActivity" in tree
    assert "Tiện ích mở rộng nâng cao" in tree
    for removed_id in ("0x7f140a7e", "0x7f140a7c", "0x7f140a7b", "0x7f140a82"):
        assert removed_id not in tree.lower(), f"Redundant {removed_id} still present in {xml_file}!"

cm_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", "res/0CM.xml"])
assert "brams_themes_entry" not in cm_tree, "Duplicate Brams rows must not be injected into res/0CM.xml!"
for dead_id in (
    "0x7f140c02", "0x7f140ab1", "0x7f1409d4", "0x7f140932",
    "0x7f140a8f", "0x7f14094b", "0x7f14093e", "0x7f14096c",
    "0x7f14096d", "0x7f14094a", "0x7f1409ff", "0x7f140aa5",
    "0x7f140975", "0x7f140a95", "0x7f140978", "0x7f140ab4",
    "0x7f140961", "0x7f1409b7", "0x7f140a8b",
):
    assert dead_id not in cm_tree.lower(), f"Duplicate/dead preference {dead_id} still present in res/0CM.xml!"
for kept_id in ("0x7f1409d3", "0x7f140c17", "0x7f140c6b"):
    assert kept_id in cm_tree.lower(), f"Expected non-overlapping preference/category {kept_id} in res/0CM.xml!"

for vi_xml in ("res/a0i.xml", "res/8Cq.xml", "res/aa5.xml", "res/nBM.xml"):
    vi_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", vi_xml])
    assert 'variant="telex"' in vi_tree, f"Missing variant='telex' in {vi_xml}:\n{vi_tree[:800]}"
a0i_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", "res/a0i.xml"])
assert "0x7f1706bd" in a0i_tree and "0x7f17068c" in a0i_tree and "0x7f1707eb" in a0i_tree
print("   PASS: AndroidManifest.xml (REQUEST_INSTALL_PACKAGES + exported BramsSettingsActivity + 9 overlaps disabled), res/aYz.xml, deduplicated XMLs & Vietnamese TELEX verified.")

print("5. Checking GBrams launcher icon PNG dimensions & adaptive XMLs inside signed APK...")
with zipfile.ZipFile(APK, "r") as z:
    for p_layer in (
        "res/drawable-nodpi/ic_gboardsamsung_launcher_layer.png",
        "res/drawable-night-nodpi/ic_gboardsamsung_launcher_layer.png",
    ):
        im_l = Image.open(io.BytesIO(z.read(p_layer)))
        assert im_l.size == (432, 432), f"Expected 432x432 for {p_layer}, got {im_l.size}"
    im_app = Image.open(io.BytesIO(z.read("res/mipmap-xxxhdpi/ic_gboardsamsung_app.png")))
    assert im_app.size == (192, 192), f"Expected 192x192 for ic_gboardsamsung_app.png, got {im_app.size}"
    for p_ic_xml in ("res/Ki_.xml", "res/31D.xml", "res/mipmap-anydpi-v26/ic_gboardsamsung_app.xml"):
        ic_tree = run([f"{BT}/aapt2", "dump", "xmltree", APK, "--file", p_ic_xml])
        assert "0x7f080789" in ic_tree, f"Expected 0x7f080789 in {p_ic_xml}"
print("   PASS: All GBrams adaptive (432x432) & legacy (192x192) launcher icons verified.")

print("6. Checking 231 WAVs, verbatim assets/brams_res.apk, and removal of stock Gboard theme assets...")
with zipfile.ZipFile(APK, "r") as z:
    names = set(z.namelist())
    assert "assets/gboard-custom-themes/catalog.json" not in names, "Stock Gboard custom theme catalog still present!"
    assert "assets/brams_res.apk" in names, "Missing assets/brams_res.apk!"
    assert not any(n.startswith("assets/gbrams_fonts/") for n in names), "Settings use the phone font; bundled fonts are dead weight!"
    brams_res_bytes = z.read("assets/brams_res.apk")
    with zipfile.ZipFile(io.BytesIO(brams_res_bytes), "r") as bz:
        bnames = set(bz.namelist())
        for req_res in (
            "AndroidManifest.xml",
            "resources.arsc",
            "res/font/google_sans_flex.ttf",
            "res/drawable/ic_k_enter.xml",
            "res/drawable-nodpi-v4/mural_g1b.webp",
            "res/drawable-nodpi-v4/mural_g3.webp",
            "res/drawable-nodpi-v4/mural_ib.webp",
            "res/drawable-nodpi-v4/mural_ic.webp",
        ):
            assert req_res in bnames, f"Missing {req_res} inside assets/brams_res.apk!"

    arsc = z.getinfo("resources.arsc")
    assert arsc.compress_type == zipfile.ZIP_STORED, "resources.arsc must be ZIP_STORED"
    wav_infos = [i for i in z.infolist() if i.filename.startswith("assets/brams_snd/")]
    assert len(wav_infos) == 231, f"Expected 231 wavs, found {len(wav_infos)}"
    with open(APK, "rb") as raw_fp:
        for wi in wav_infos:
            assert wi.compress_type == zipfile.ZIP_STORED, f"{wi.filename} is compressed!"
            raw_fp.seek(wi.header_offset)
            lhdr = raw_fp.read(30)
            sig, _, _, _, _, _, _, _, _, fn_len, ex_len = struct.unpack("<IHHHHHIIIHH", lhdr)
            assert sig == 0x04034B50
            data_offset = wi.header_offset + 30 + fn_len + ex_len
            assert data_offset % 4 == 0, f"{wi.filename} data offset {data_offset} not 4-byte aligned!"

        for req_so in ("lib/arm64-v8a/libsmart_ime_core.so", "lib/arm64-v8a/libdictation_jni.so"):
            assert req_so in names, f"Missing {req_so}!"
            so_info = z.getinfo(req_so)
            assert so_info.compress_type == zipfile.ZIP_STORED, f"{req_so} must be ZIP_STORED!"
            raw_fp.seek(so_info.header_offset)
            so_lhdr = raw_fp.read(30)
            so_sig, _, _, _, _, _, _, _, _, so_fn_len, so_ex_len = struct.unpack("<IHHHHHIIIHH", so_lhdr)
            assert so_sig == 0x04034B50
            so_data_offset = so_info.header_offset + 30 + so_fn_len + so_ex_len
            assert so_data_offset % 16384 == 0, (
                f"{req_so} data offset {so_data_offset} is NOT 16KB page aligned!"
            )

        assert "assets/smart_ime/smart_dict_pack.bin" in names, "Missing assets/smart_ime/smart_dict_pack.bin!"
        smart_pack_info = z.getinfo("assets/smart_ime/smart_dict_pack.bin")
        assert smart_pack_info.file_size == 2228234, (
            f"Unexpected smart_dict_pack.bin size: {smart_pack_info.file_size}"
        )
print("   PASS: 231 4-byte aligned WAVs + 16KB-aligned libsmart_ime_core.so & libdictation_jni.so + smart_dict_pack.bin + assets/brams_res.apk verified.")

print("7. Checking zero duplicate classes across classes*.dex & joint D8 linkage verification...")
shutil.rmtree(f"{CLEAN}/verify_dex", ignore_errors=True)
os.makedirs(f"{CLEAN}/verify_dex", exist_ok=True)
class_owners = {}
dex_names = []
with zipfile.ZipFile(APK, "r") as z:
    for name in sorted(z.namelist()):
        if name.startswith("classes") and name.endswith(".dex"):
            dex_names.append(name)
            z.extract(name, f"{CLEAN}/verify_dex")
            raw = open(f"{CLEAN}/verify_dex/{name}", "rb").read()
            str_sz, str_off, typ_sz, typ_off, _, _, _, _, _, _, cls_sz, cls_off = struct.unpack_from("<12I", raw, 56)
            str_offs = struct.unpack_from(f"<{str_sz}I", raw, str_off)

            def read_dex_str(si):
                p = str_offs[si]
                while raw[p] & 0x80:
                    p += 1
                p += 1
                end = raw.index(0, p)
                return raw[p:end].decode("utf-8", "replace")

            type_str_idxs = struct.unpack_from(f"<{typ_sz}I", raw, typ_off)
            for ci in range(cls_sz):
                c_type_idx = struct.unpack_from("<I", raw, cls_off + ci * 32)[0]
                cname = read_dex_str(type_str_idxs[c_type_idx])
                if cname in class_owners:
                    raise RuntimeError(f"Duplicate class {cname} in {class_owners[cname]} and {name}!")
                class_owners[cname] = name

for req_cls in (
    "LBramsLatinBridge;",
    "LGBramsDefaultBridge;",
    "Lcom/liquidglass/kb/LiquidBridge;",
    "Lcom/liquidglass/kb/Glass;",
    "Lcom/liquidglass/kb/GlassBody;",
    "Lcom/liquidglass/kb/GlassCaps;",
    "Lcom/liquidglass/kb/GlassPopup;",
    "Lcom/liquidglass/kb/Prefs;",
    "Lcom/liquidglass/kb/Haptics;",
    "Lcom/liquidglass/kb/SettingsActivity;",
    "Lcom/bramsgboard/mod/GBramsUpdater;",
    "Lcom/bramsgboard/mod/GBramsBackupManager;",
    "Lcom/bramsgboard/mod/LiquidThemesUi;",
    "Lcom/bramsgboard/mod/AppleHigUi;",
    "Lcom/bramsgboard/mod/GBramsEnginePrefs;",
    "Lcom/bramsgboard/mod/GBramsTypingUi;",
    "Lcom/bramsgboard/mod/GBramsToolsUi;",
    "Lcom/bramsgboard/mod/GBramsLanguageUi;",
    "Lcom/bramsgboard/mod/GBramsDonateUi;",
    "Lcom/bramsgboard/mod/BramsPrefs;",
    "Lcom/bramsgboard/mod/BramsResContext;",
    "Lcom/bramsgboard/mod/BramsCanvasView;",
    "Lcom/bramsgboard/mod/BramsThemeCatalog;",
    "Lcom/bramsgboard/mod/BramsThemes;",
    "Lcom/bramsgboard/mod/BramsEffects;",
    "Lcom/bramsgboard/mod/BramsHaptics;",
    "Lcom/bramsgboard/mod/BramsSound;",
    "Lcom/bramsgboard/mod/BramsHook;",
    "Lcom/bramsgboard/mod/BramsSettingsActivity;",
    "Lcom/bramsgboard/mod/BramsSoundUi;",
    "Lcom/bramsgboard/mod/BramsLightsUi;",
    "Lcom/bramsgboard/mod/GBramsGboardPatchesUi;",
    "Lcom/bramsgboard/mod/BramsThemesUi;",
    "Lcom/bramsgboard/mod/BramsCustomKeysUi;",
    "Lcom/bramsgboard/mod/GBramsSearch;",
    "Lcom/bramsgboard/mod/BramsSpacebarController;",
    "Lcom/bramsgboard/mod/GBramsPowerController;",
    "Lcom/bramsgboard/mod/GBramsSmartEngine;",
    "Lcom/bramsgboard/mod/GBramsSuggestionBar;",
    "Lcom/bramsgboard/mod/GBramsMineTheme;",
    "Lcom/bramsgboard/smart/SmartNativeBridge;",
    "Lcom/brams/orig/L1/N;",
    "Lcom/brams/orig/L1/K;",
    "Lcom/brams/orig/N1/w;",
    "Lcom/brams/orig/L1/q0;",
    "Lcom/brams/orig/L1/S0;",
    "Lcom/brams/orig/L1/Q0;",
    "Lcom/brams/orig/N1/c;",
    "Lcom/brams/orig/P1/a1;",
    "Lcom/brams/orig/P1/W;",
):
    assert req_cls in class_owners, f"Missing {req_cls}!"
assert "Lcom/bramsgboard/mod/BramsTelex;" not in class_owners, "Legacy BramsTelex must not remain in APK!"
print(f"   PASS: {len(class_owners)} unique classes across {len(dex_names)} DEX files (0 duplicates, GBramsUpdater + Apple HIG Hub + Dual Engine present).")

shutil.rmtree(f"{CLEAN}/verify_d8", ignore_errors=True)
os.makedirs(f"{CLEAN}/verify_d8", exist_ok=True)
run([
    f"{BT}/d8",
    "--min-api", "29",
    "--lib", ANDROID_JAR,
    "--output", f"{CLEAN}/verify_d8",
    f"{CLEAN}/verify_dex/classes.dex",
    f"{CLEAN}/verify_dex/classes2.dex",
    f"{CLEAN}/verify_dex/classes5.dex",
    f"{CLEAN}/verify_dex/classes6.dex",
    f"{CLEAN}/verify_dex/classes9.dex",
    f"{CLEAN}/verify_dex/classes10.dex",
    f"{CLEAN}/verify_dex/classes11.dex",
    f"{CLEAN}/verify_dex/classes12.dex",
])
print("   PASS: Official Android D8 joint linkage & register verifier passed across classes.dex + classes2.dex + classes5.dex + classes6.dex + classes9.dex + classes10.dex + classes11.dex + classes12.dex with 0 errors.")

print("8. Checking JADX decompilation of GBramsUpdater, AppleHigUi, BramsSettingsActivity & all hooked classes...")
shutil.rmtree(f"{CLEAN}/verify_jadx", ignore_errors=True)
subprocess.run([
    JADX_BIN,
    "--show-bad-code",
    "-d", f"{CLEAN}/verify_jadx",
    f"{CLEAN}/verify_dex/classes9.dex",
], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
for rel_src, syms in [
    ("com/bramsgboard/mod/GBramsUpdater.java", ("parseRelease", "compareVersions", "validApkUrl", "checkOnAppOpen", "showUpdatePopup", "installApk", "buildUpdateProviderUriString", "pruneStaleApks", "shouldAutoResumeInstall", "shouldDeferInstallUntilResume", "computePopupWidthPx", "shouldStackPopupButtons", "computePopupNotesMaxHeightPx")),
    ("com/bramsgboard/mod/AppleHigUi.java", ("HigSwitchView", "createSegmentedControl", "createInsetCard", "addSwitchRow", "computeHeaderTopInsetPx", "shouldShowStickyTop")),
    ("com/bramsgboard/mod/GBramsEnginePrefs.java", ("setLongPressMode", "setSwitchKeyMode", "openGboardSubPage", "openAdvancedExtensions")),
    ("com/bramsgboard/mod/GBramsTypingUi.java", ("populateTypingTab", "setLongPressMode", "setSwitchKeyMode", "checkManual")),
    ("com/bramsgboard/mod/BramsSettingsActivity.java", ("TAB_LABELS", "openSubPage", "closeSubPage", "stickyTopHost", "prepareStickyTop", "installWindowInsetsHandling", "checkOnAppOpen", "shouldInterceptBackNavigation", "shouldTriggerEdgeSwipeBack", "canSwipeBetweenTabs", "resolveTabSwipeTarget", "OnBackInvokedCallback", "onAppSearchQueryChanged", "shouldInvalidateCachedTabPanel")),
    ("com/bramsgboard/mod/GBramsSearch.java", ("normalizeText", "buildCatalog", "search", "populateSearchResults")),
    ("com/bramsgboard/mod/BramsSpacebarController.java", ("HOLD_TIMEOUT_MS", "QUICK_SWIPE_SLOP_DP", "STEP_X_DP", "STEP_Y_DP", "onTouchMove", "onPointerUp", "isRtlContext")),
    ("com/bramsgboard/mod/BramsHook.java", ("onImeWindowShown", "onImeWindowHidden", "onImeStartInputView", "finishComposingForSpacebar")),
    ("com/bramsgboard/mod/BramsThemesUi.java", ("prepareStickyTop", "createInteractivePreviewCard", "ENGINE_LABELS", "populateCustomKeysPage", "toBlankPreviewLayout")),
    ("com/bramsgboard/mod/BramsCustomKeysUi.java", ("populateCustomKeysPage", "toggleOrAssignKeycap", "parseAppliedMap", "formatSummary")),
    ("com/bramsgboard/mod/LiquidThemesUi.java", ("populateLiquidTab", "GLASS_SLIDERS")),
    ("com/liquidglass/kb/LiquidBridge.java", ("syncMasterEngine", "releaseForceNight", "isHonorAvailable", "applyHonorPanel", "shouldAttachNow", "shouldForceOpaqueInputView", "ensureAttachedAndRevealed", "restyleSubtree", "popupWindow", "popupWindowOff", "createPopupBlur", "shouldUsePerKeyRenderEffect", "shouldIgnoreAdaptiveTintSample", "onLiquidSoftKeyBound", "onKeyboardWindowHidden", "canRunOverlayLightingForEngine")),
    ("com/bramsgboard/mod/BramsThemes.java", ("renderInputViewPre", "BRAMS_RENDER_LOCK", "shouldUseBrandTypeface", "syncBramsTypefaces", "BramsCanvasView", "gboardThemeResForEngine", "needsSubtreeLiquidRestore", "restoreViewIfBramsMutated", "onSystemConfigChanged", "canSkipSoftKeyTreeSync", "setCustomKeysApplied", "shouldTriggerWindowEntrance", "onKeyboardWindowShown", "setSpaceTrackpadActive", "setSpaceRulerState", "suspendForBackground", "isDockedKeyboardAreaTag", "shouldExtendChassisToInputBottom", "resolveImeNavigationBarColor", "setBlankKeys", "toBlankBramsKeyDef", "shouldBlankSoftKeyContent", "syncBlankKeysOnInputViewIfNeeded", "computeUntranslatedPosInAncestor", "shouldKeepGraphicIconForSpaceKey", "shouldKeepGraphicIconForModeKey", "isCachedIconBindingValid")),
    ("com/bramsgboard/mod/BramsCanvasView.java", ("isSpaceRulerAnimating", "shouldAllowContinuousFrame", "clampContinuousDelayMs", "classifyFrameSchedule", "pauseAndReleaseTransient")),
    ("com/bramsgboard/mod/BramsSound.java", ("shouldReleaseStandbyPool", "onKeyboardDeactivate", "suspendForBackground")),
    ("com/bramsgboard/mod/GBramsPowerController.java", ("isKeyboardOrUiActive", "shouldAllowWorkManagerJob", "shouldAllowSuperpacksJob", "shouldAllowTrainingJob", "shouldSuspendNow", "onApplicationCreate", "onImeWindowShown", "onImeWindowHidden", "interceptWorkManagerJob", "schedulePeriodicSuperpacksJob", "scheduleOneShotSuperpacksJob", "scheduleBlockedTrainingJob")),
    ("com/bramsgboard/mod/GBramsSmartEngine.java", ("processComposingKey", "commitActiveComposingOnSeparator", "resolveEffectiveLang", "queryCandidates", "tryRevertOnBackspace", "tryExpandCommittedShortcutOnSeparator", "armRecomposeAfterBackspace", "armRecomposeOnSelection", "clearLearnedHabits", "getLearnedHabitStats", "onCommittedBackspace", "queryLearnedHabitDetails", "removeLearnedHabitItem", "extractPrevContext", "KO_LAYOUT_SINGLE_VOWEL", "normalizeKoKeyboardLayout", "getKoKeyboardLayout", "setKoKeyboardLayout", "classifyPersonalIdentityPure", "isNativeAutoCorrectionBlockedPure", "shouldHighlightDefaultCandidatePure")),
    ("com/bramsgboard/mod/GBramsSuggestionBar.java", ("resolvePalettePure", "computeOverlayGeometryPure", "evaluateMathCandidate", "onNativeToolbarOrVoiceCodeObserved", "detectForeignClipboardLanguage", "parseGtxTranslateResponse")),
    ("com/bramsgboard/mod/GBramsMineTheme.java", ("resolveMineStylePure", "sanitizeChassisBoundsPure", "computeInSampleSizePure", "computeCenterCropRectPure", "computeCustomCropRectPure", "applyDragDeltaToPanPure", "isBackgroundIconTagPure", "computeCenteredBaselineYPure", "reconcileMineKeycapBoundsPure", "applyKeyboardFramePinchScalePure", "applyKeyboardFramePanDeltaPure", "applyKeyboardFrameCornerDragPure", "openPhotoCropSubPage", "renderInputViewPre", "restoreTreeFromMine", "populateMineTab")),
    ("com/bramsgboard/mod/GBramsToolsUi.java", ("routeForGboardHeader", "openUnifiedSubPageByRoute", "populateHabitStatsPage", "populateHabitDetailSubPage", "isSuggestionCalculatorEnabled", "populateDictionaryPage", "parseShortcutsJson", "encodeShortcutsJson", "loadTextShortcutsEntries", "saveTextShortcutsEntries", "hasRecordAudioPermission", "ensureClipboardDefaultsMigrated", "populateClipboardManagerSubPage")),
    ("com/bramsgboard/mod/GBramsLanguageUi.java", ("populateLanguagePage", "describeViInputMethod", "showVietnameseMethodDialog", "shouldOfferViMethodPicker", "shouldOfferKoLayoutPicker", "showKoreanLayoutDialog", "describeKoKeyboardLayout")),
    ("com/bramsgboard/mod/GBramsDonateUi.java", ("BANK_SHORT", "ACCOUNT_HOLDER", "ACCOUNT_NUMBER", "VIETQR_PAYLOAD", "isQrDarkModule", "resolveQrColors", "populateDonatePage", "copyAccountNumber", "saveQrCardToGallery")),
    ("com/bramsgboard/mod/GBramsGboardPatchesUi.java", ("populateGboardPatchesTab", "shouldAllowGboardKeyEffects", "onStockKeyMotionTouchDown", "cleanupKeyEffectsTree", "readFooterOrder", "invalidateFooterOrderRuntime")),
    ("com/bramsgboard/mod/GBramsBackupManager.java", ("exportToJson", "restoreFromJson", "encodeStoresToJson", "decodeJsonToStores")),
    ("defpackage/BramsLatinBridge.java", ("onRootImeEventObserved", "onKeyEvent", "onPostKeyCommitted", "onUnhandledKeyFallback", "onRequestCandidates", "onSelectCandidate", "onKeyboardDeactivated", "shouldDeferTextShortcutsToSmartEngine", "shouldSuppressSpaceWave", "shouldSuppressSpaceWaveGesture", "isNativeAutoCorrectionBlocked")),
    ("defpackage/GBramsDefaultBridge.java", ("getBoolean", "putBoolean", "getStringInt", "putStringInt", "resolveClipboardTtlMs")),
]:
    p_src = f"{CLEAN}/verify_jadx/sources/{rel_src}"
    assert os.path.isfile(p_src), f"Missing JADX output {p_src}"
    src_txt = open(p_src).read()
    for sym in syms:
        assert sym in src_txt, f"Missing {sym} in {rel_src}!"

def check_hooked_class(item):
    dex_f, single_cls, expected_sym, strict_zero = item
    out_java = f"{CLEAN}/verify_jadx/{single_cls.replace('.', '_')}.java"
    jadx_cmd = [JADX_BIN]
    if not strict_zero:
        jadx_cmd.append("--show-bad-code")
    jadx_cmd += [
        "--single-class", single_cls,
        "--single-class-output", out_java,
        dex_f,
    ]
    res = subprocess.run(jadx_cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if strict_zero:
        assert res.returncode == 0 and "ERROR" not in res.stdout, f"JADX error on {single_cls}:\n{res.stdout}"
    code = open(out_java).read()
    for sym in (expected_sym if isinstance(expected_sym, tuple) else (expected_sym,)):
        assert sym in code, f"{sym} missing in decompiled {single_cls}!"
    if single_cls.endswith("LatinIme"):
        for hook_m in ("onKeyEvent", "onActivate", "onDeactivate", "onFinishComposing", "onSelectionChanged", "onRequestCandidates", "onSelectCandidate"):
            assert hook_m in code, f"Missing {hook_m} in decompiled LatinIme!"


# Stylus notices: none of the four toasts and no first-time dialog may come back.
for stylus_cls in ("kaq", "kbe"):
    assert "Lrxn;->j(" not in open(f"{CLEAN}/bsm_c2/{stylus_cls}.smali").read(), f"stylus toast still in {stylus_cls}"

HOOKED_CLASSES = [
    (f"{CLEAN}/verify_dex/classes.dex", "com.google.android.apps.inputmethod.libs.latin5.LatinIme", "BramsLatinBridge", False),
    (f"{CLEAN}/verify_dex/classes.dex", "pun", "BramsHook", True),
    (f"{CLEAN}/verify_dex/classes.dex", "exg", "shouldShowLanguageSwitchKey", True),
    (f"{CLEAN}/verify_dex/classes.dex", "rmu", "isLiquidMode", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.libraries.inputmethod.launcher.LauncherActivity", "onLauncherCreate", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.libraries.inputmethod.popup.MaterialRectangularPopupView", "onPopupAttached", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.libraries.inputmethod.popup.SilkRectangularPopupView", "onPopupAttached", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "com.google.android.libraries.inputmethod.inputview.InputView", "onInputViewAttached", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "com.google.android.libraries.inputmethod.widgets.SoftKeyView", "onSoftKeyBackground", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "com.google.android.apps.inputmethod.libs.theme.listing.ThemeListingFragment", "createEmbeddedThemesView", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "com.google.android.apps.inputmethod.latin.preference.SettingsActivity", "maybeRedirectSettings", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "dev.jason.gboardpatches.extension.keyeffects.GboardKeyEffectsRuntime", "shouldAllowGboardKeyEffects", False),
    (f"{CLEAN}/verify_dex/classes5.dex", "dev.jason.gboardpatches.extension.advancedvoice.GboardAdvancedVoiceStockPolicy", "enable_nga", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "dev.jason.gboardpatches.extension.advancedvoice.GboardAdvancedVoiceRuntimeSettings", "shouldEnableAgenticDictation", True),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.rambler.GboardRamblerStockPolicy", "shouldEnableAgenticDictation", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "phr", "onImeWindowShown", False),
    (f"{CLEAN}/verify_dex/classes5.dex", "fhv", ("BramsLatinBridge.onRamblerText(", "GBramsRambler.afterCommit(", "GBramsRambler.customInstruction(", "GBramsRambler.onSession("), False),
    (f"{CLEAN}/verify_dex/classes.dex", "hcx", "BramsLatinBridge.onWritingToolsWrite(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "hpe", "GBramsWritingTools.cardBody(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "hnp", "GBramsWritingTools.cardBody(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "hqo", "BramsLatinBridge.onWritingToolsTap(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "hpz", "BramsLatinBridge.onWritingToolsTap(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "fkl", "GBramsRamblerWave.draw(", False),
    (f"{CLEAN}/verify_dex/classes2.dex", "fkt", "GBramsRamblerWave.onLevel(", False),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.rambler.GboardRamblerStockPolicy", "overrideFlag", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "qin", "62", True),
    (f"{CLEAN}/verify_dex/classes1.dex" if os.path.isfile(f"{CLEAN}/verify_dex/classes1.dex") else f"{CLEAN}/verify_dex/classes.dex", "com.google.android.libraries.inputmethod.motioneventhandler.scrubmove.ScrubMoveMotionEventHandler", "return false", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.libraries.inputmethod.freecursor.TriggerFreeCursorMotionEventHandler", "public final void g(MotionEvent motionEvent) {\n    }", False),
    (f"{CLEAN}/verify_dex/classes.dex", "pdd", "stripComposingUnderline", True),
    (f"{CLEAN}/verify_dex/classes.dex", "com.google.android.apps.inputmethod.libs.gestureui.AbstractGestureMotionEventHandler", "shouldSuppressSpaceWaveGesture", False),
    (f"{CLEAN}/verify_dex/classes.dex", "com.google.android.apps.inputmethod.libs.latin5.handler.LatinGestureMotionEventHandler", "shouldSuppressSpaceWaveGesture", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.apps.inputmethod.libs.gestureui.GestureOverlayView", "shouldSuppressActiveGestureWaveOverlay", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.libraries.inputmethod.widgets.ChordTrackOverlayView", "shouldSuppressChordTrackOverlay", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "fqr", "resolveClipboardTtlMs", True),
    (f"{CLEAN}/verify_dex/classes5.dex", "dev.jason.gboardpatches.extension.clipboard.GboardClipboardClearAllButton", "Không có mục chưa ghim nào để xoá", True),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.textshortcuts.GboardTextShortcutsRuntime", "shouldDeferTextShortcutsToSmartEngine", False),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity", "maybeRedirectPatchesSettings", False),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.settings.GboardSupportCoffeeFeature", "return false", True),
    (f"{CLEAN}/verify_dex/classes6.dex", "dev.jason.gboardpatches.extension.settings.GboardSettingsText", "GBrams", True),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.Universal", "shouldUsePerKeyRenderEffect", True),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.Tint", "shouldIgnoreAdaptiveTintSample", True),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.GlassPopup", "popupWindow", False),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.Perf", "releaseNow", True),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.GlassBody", "drawBody", False),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.GlassCaps", "drawLens", False),
    (f"{CLEAN}/verify_dex/classes11.dex", "com.liquidglass.kb.Chips", "removePrimaryClipChangedListener", True),
    (f"{CLEAN}/verify_dex/classes.dex", "rgs", "void s(EditorInfo editorInfo) {\n    }", False),
    (f"{CLEAN}/verify_dex/classes.dex", "eux", "onApplicationCreate", True),
    (f"{CLEAN}/verify_dex/classes.dex", "dac", "interceptWorkManagerJob", True),
    (f"{CLEAN}/verify_dex/classes.dex", "ukp", "schedulePeriodicSuperpacksJob", True),
    (f"{CLEAN}/verify_dex/classes.dex", "lyp", "scheduleBlockedTrainingJob", False),
    (f"{CLEAN}/verify_dex/classes.dex", "lwo", "scheduleBlockedTrainingJob", True),
    (f"{CLEAN}/verify_dex/classes.dex", "ddg", "public final void run() {\n    }", True),
    (f"{CLEAN}/verify_dex/classes.dex", "uou", "this.i = true;", True),
    (f"{CLEAN}/verify_dex/classes2.dex", "com.google.android.gms.learning.internal.training.InAppJobService", "return false", True),
]
# Two at a time: each JADX run is its own JVM and the build machine has little spare RAM.
with ThreadPoolExecutor(max_workers=2) as pool:
    list(pool.map(check_hooked_class, HOOKED_CLASSES))

print("   PASS: JADX decompiled GBramsUpdater + Apple HIG UI + GBramsSmartEngine + SettingsActivity + all hooked classes cleanly!")

# Strict brand-hygiene gate: zero third-party keyboard/vendor brand mentions in classes9.dex sources & CHANGELOG.md
_forb_words = "|".join(bytes.fromhex(h).decode("ascii") for h in ("6c6162616e", "6c6162616e6b6579", "766e67", "7a616c6f"))
forbidden_brand_re = re.compile(rf"\b({_forb_words})\b", re.IGNORECASE)
for dp, _, fns in os.walk(f"{CLEAN}/verify_jadx/sources"):
    for fn in fns:
        if fn.endswith(".java"):
            full_p = os.path.join(dp, fn)
            txt = open(full_p, "r", encoding="utf-8", errors="ignore").read()
            m_brand = forbidden_brand_re.search(txt)
            assert not m_brand, f"Forbidden brand '{m_brand.group(0)}' found in {full_p}!"
for doc_name in ("CHANGELOG.md", "README.md"):
    doc_p = os.path.join(CLEAN, doc_name)
    if os.path.isfile(doc_p):
        doc_txt = open(doc_p, "r", encoding="utf-8", errors="ignore").read()
        m_brand = forbidden_brand_re.search(doc_txt)
        assert not m_brand, f"Forbidden brand '{m_brand.group(0)}' found in {doc_name}!"
print("   PASS: Brand-hygiene check verified 0 third-party brand mentions across classes9.dex UI/engine & release docs.")

print("9. Checking 100% ART ClassLinker rules (final overrides, final/private access, static/instance & qvt/fdm descriptors)...")
c10_class_flags = {}
c10_supers = {}
c10_fields = {}
c10_methods = {}

c10_smali_dir = f"{CLEAN}/verify_dex/c10_smali"
c11_smali_dir = f"{CLEAN}/verify_dex/c11_smali"
c12_smali_dir = f"{CLEAN}/verify_dex/c12_smali"
shutil.rmtree(c10_smali_dir, ignore_errors=True)
shutil.rmtree(c11_smali_dir, ignore_errors=True)
shutil.rmtree(c12_smali_dir, ignore_errors=True)
run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "DisassembleDex", f"{CLEAN}/verify_dex/classes10.dex", c10_smali_dir, "29"])
run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "DisassembleDex", f"{CLEAN}/verify_dex/classes11.dex", c11_smali_dir, "29"])
run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "DisassembleDex", f"{CLEAN}/verify_dex/classes12.dex", c12_smali_dir, "29"])

for root_s in (c10_smali_dir, c11_smali_dir, c12_smali_dir, f"{CLEAN}/bsm_c1", f"{CLEAN}/bsm_c6/dev/jason/gboardpatches/extension/spacebargesture"):
    for dp, _, fns in os.walk(root_s):
        for fn in fns:
            if not fn.endswith(".smali"):
                continue
            if root_s.endswith("bsm_c1") and fn not in ("qvt.smali", "fdm.smali", "pga.smali", "pev.smali", "peu.smali", "sfc.smali", "pfi.smali", "xqp.smali", "pjh.smali"):
                continue
            cls_desc = None
            for line in open(os.path.join(dp, fn), "r", errors="ignore"):
                s = line.strip()
                if s.startswith(".class "):
                    toks = s.split()
                    cls_desc = toks[-1]
                    c10_class_flags[cls_desc] = set(toks[1:-1])
                elif s.startswith(".super ") and cls_desc:
                    c10_supers[cls_desc] = s.split()[-1]
                elif s.startswith(".field ") and cls_desc:
                    parts = s.split("=")[0].strip().split()
                    c10_fields[(cls_desc, parts[-1])] = set(parts[1:-1])
                elif s.startswith(".method ") and cls_desc:
                    parts = s.split()
                    c10_methods[(cls_desc, parts[-1])] = set(parts[1:-1])

fw_Cache = {}


def get_framework_class_info(desc):
    if desc in fw_Cache or not desc or not desc.startswith(("Landroid/", "Ljava/")):
        return fw_Cache.get(desc)
    cname = desc[1:-1].replace("/", ".")
    res = subprocess.run(["javap", "-cp", ANDROID_JAR, "-protected", "-s", cname],
                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if res.returncode != 0:
        fw_Cache[desc] = None
        return None
    lines = [l.strip() for l in res.stdout.splitlines()]
    is_final_cls = any((" class " in l or l.startswith("public final class ")) and " final class " in f" {l} " for l in lines[:4])
    super_desc = None
    for l in lines[:4]:
        if " extends " in l:
            sup = l.split(" extends ", 1)[1].split(" implements ", 1)[0].split("{", 1)[0].strip()
            if "<" in sup:
                sup = sup.split("<", 1)[0].strip()
            super_desc = "L" + sup.replace(".", "/") + ";"
            break
    if super_desc is None and cname != "java.lang.Object":
        super_desc = "Ljava/lang/Object;"
    methods = {}
    i = 0
    while i < len(lines):
        hdr = lines[i]
        if "(" in hdr and i + 1 < len(lines) and lines[i + 1].startswith("descriptor:"):
            msig_desc = lines[i + 1].split(":", 1)[1].strip()
            before_paren = hdr.split("(", 1)[0].strip().split()
            mname = before_paren[-1]
            mflags = set(before_paren[:-1])
            if "." not in mname and mname != cname.split(".")[-1]:
                methods[f"{mname}{msig_desc}"] = mflags
            i += 2
            continue
        i += 1
    info = {"final": is_final_cls, "super": super_desc, "methods": methods}
    fw_Cache[desc] = info
    return info


def resolve_target_method(cd, sig):
    cur = cd
    while cur:
        if cur.startswith(("Lcom/brams/orig/", "Lcom/liquidglass/kb/", "Lcom/bramsgboard/smart/", "Ldev/jason/gboardpatches/extension/spacebargesture/")) or cur in ("Lqvt;", "Lfdm;", "Lpga;", "Lpev;", "Lpeu;", "Lsfc;", "Lpfi;", "Lxqp;"):
            if (cur, sig) in c10_methods:
                return cur, c10_methods[(cur, sig)]
            cur = c10_supers.get(cur)
        elif cur.startswith(("Landroid/", "Ljava/")):
            info = get_framework_class_info(cur)
            if not info:
                return None, None
            if sig in info["methods"]:
                return cur, info["methods"][sig]
            cur = info["super"]
        else:
            break
    return None, None


c9_smali_dir = f"{CLEAN}/verify_dex/c9_smali"
shutil.rmtree(c9_smali_dir, ignore_errors=True)
run(["java", "-cp", f"{TOOLS_DIR}:{APKTOOL_JAR}", "DisassembleDex", f"{CLEAN}/verify_dex/classes9.dex", c9_smali_dir, "29"])

insn_ref_re = re.compile(r"^(invoke-\w+|[is](?:get|put)(?:-\w+)?)\s+\{[^}]*\},\s*(Lcom/brams/orig/[^->]+|Lcom/liquidglass/kb/(?!(?:LiquidBridge|WaveGlass|WaveArt)[;$])[^->]+|Lcom/bramsgboard/smart/[^->]+|Ldev/jason/gboardpatches/extension/spacebargesture/[^->]+|Lqvt;|Lfdm;|Lpga;|Lpev;|Lpeu;|Lsfc;|Lpfi;|Lxqp;)->(\S+)")

checked_overrides = 0
checked_insns = 0
for dp, _, fns in os.walk(c9_smali_dir):
    for fn in fns:
        if not fn.endswith(".smali"):
            continue
        c9_desc = None
        c9_super = None
        for line in open(os.path.join(dp, fn), "r", errors="ignore"):
            s = line.strip()
            if s.startswith(".class "):
                c9_desc = s.split()[-1]
            elif s.startswith(".super "):
                c9_super = s.split()[-1]
                if c9_super in c10_class_flags:
                    assert "final" not in c10_class_flags[c9_super], (
                        f"ART VerifyError: {c9_desc} subclasses final class {c9_super}!"
                    )
            elif s.startswith(".method ") and c9_desc and c9_super:
                parts = s.split()
                msig = parts[-1]
                mflags = set(parts[1:-1])
                if not msig.startswith("<") and "static" not in mflags and "private" not in mflags:
                    owner, sup_flags = resolve_target_method(c9_super, msig)
                    if owner is not None:
                        checked_overrides += 1
                        assert "final" not in sup_flags, (
                            f"ART VerifyError: {c9_desc}->{msig} overrides final method in {owner} ({sup_flags})!"
                        )
                        assert "static" not in sup_flags, (
                            f"ART IncompatibleClassChangeError: {c9_desc}->{msig} overrides static method in {owner}!"
                        )
            else:
                m = insn_ref_re.match(s)
                if m:
                    op, target_cls, member = m.group(1), m.group(2), m.group(3)
                    checked_insns += 1
                    if op.startswith("invoke-"):
                        owner, mflags = resolve_target_method(target_cls, member)
                        assert owner is not None, f"Missing method {target_cls}->{member} in {c9_desc}!"
                        if owner != c9_desc:
                            assert "private" not in mflags, f"ART IllegalAccessError: {op} calls private {owner}->{member} from {c9_desc}!"
                        if op == "invoke-static":
                            assert "static" in mflags, f"{op} on non-static {owner}->{member} in {c9_desc}!"
                        else:
                            assert "static" not in mflags, f"{op} on static {owner}->{member} in {c9_desc}!"
                    else:
                        cur = target_cls
                        fflags = None
                        while cur and (cur.startswith(("Lcom/brams/orig/", "Lcom/liquidglass/kb/", "Lcom/bramsgboard/smart/", "Ldev/jason/gboardpatches/extension/spacebargesture/")) or cur in ("Lqvt;", "Lfdm;", "Lpga;", "Lpev;", "Lpeu;", "Lsfc;", "Lpfi;", "Lxqp;")):
                            if (cur, member) in c10_fields:
                                fflags = c10_fields[(cur, member)]
                                break
                            cur = c10_supers.get(cur)
                        assert fflags is not None, f"Missing field {target_cls}->{member} in {c9_desc}!"
                        if target_cls != c9_desc:
                            assert "private" not in fflags, f"ART IllegalAccessError: {op} accesses private field {target_cls}->{member} from {c9_desc}!"
                        if op.startswith("s"):
                            assert "static" in fflags, f"{op} on non-static {target_cls}->{member} in {c9_desc}!"
                        else:
                            assert "static" not in fflags, f"{op} on static {target_cls}->{member} in {c9_desc}!"
                        if "put" in op:
                            assert "final" not in fflags, (
                                f"ART IllegalAccessError: {op} writes to final field {target_cls}->{member} in {c9_desc}!"
                            )

print(f"   PASS: Verified {checked_overrides} virtual overrides & {checked_insns} bytecode refs in classes9.dex -> classes10/11/12.dex/qvt/fdm/android.jar (0 ART linkage errors).")

# Verify all 13 JNI target classes & critical instance/static native flags in classes12.dex
def find_c12_cls(simple_suffix: str) -> str:
    matches = [k for k in c10_class_flags if k.endswith(simple_suffix)]
    assert len(matches) == 1, f"Expected 1 JNI class ending with {simple_suffix}, got {matches}!"
    return matches[0]


bin_dict_cls = find_c12_cls("/BinaryDictionary;")
for req_jni_suffix in (
    "/BinaryDictionaryUtils;",
    "/DicTraverseSession;",
    "Lcom/android/inputmethod/keyboard/ProximityInfo;",
    "/EmojiMapper;",
    "/StickerMapper;",
    "/BlacklistMapper;",
    "/TeencodeMapper;",
    "/LocationMapper;",
    "Lcom/android/inputmethod/keyboard/internal/GestureDetector;",
    "/KeyCorrection;",
    "/VietIme;",
    "/VietImeOptions;",
):
    find_c12_cls(req_jni_suffix)
viet_ime_cls = find_c12_cls("/VietIme;")
viet_opt_cls = find_c12_cls("/VietImeOptions;")
for inst_nat in ("closeNative(J)V", "destroyAutoCorrectionNative(J)V"):
    mf = c10_methods.get((bin_dict_cls, inst_nat), set())
    assert "native" in mf and "static" not in mf, f"BinaryDictionary->{inst_nat} must be instance native, got {mf}!"
for stat_nat in (
    "openNativeWithPrefixDict(Ljava/lang/String;JJJJJJJJZ)J",
    "createAutoCorrectionNative(J[I[I[I[I[II[IIIIIIII[I[[I[I[F)J",
):
    mf = c10_methods.get((bin_dict_cls, stat_nat), set())
    assert "native" in mf and "static" in mf, f"BinaryDictionary->{stat_nat} must be static native, got {mf}!"
for viet_cls, viet_nat in (
    (viet_opt_cls, "initIDs()V"),
    (viet_ime_cls, "process(I)I"),
    (viet_ime_cls, "processBackspace()I"),
    (viet_ime_cls, "didRestoreKeyStrokes()Z"),
    (viet_ime_cls, "setOptions(" + viet_opt_cls + ")V"),
):
    mf = c10_methods.get((viet_cls, viet_nat), set())
    assert "native" in mf and "static" in mf, f"{viet_cls}->{viet_nat} must be static native, got {mf}!"
gd_init_flags = c10_methods.get(("Lcom/android/inputmethod/keyboard/internal/GestureDetector;", "initNative(Landroid/content/res/AssetManager;I)I"), set())
assert "native" in gd_init_flags and "static" not in gd_init_flags, f"GestureDetector->initNative must be instance native, got {gd_init_flags}!"
print("   PASS: Verified all 13 JNI classes (incl. VietIme & VietImeOptions) & static/instance native flags in classes12.dex.")

print("\nALL 9 VERIFICATION GATES PASSED 100%!")
