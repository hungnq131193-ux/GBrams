#!/usr/bin/env python3
"""
Deterministic binary AXML patcher (supporting both UTF-8 and UTF-16LE string pools)
for GBrams v1.0.2 (Apple HIG Unified Settings & Zero Duplicate Features):
  - AndroidManifest.xml:
      * versionName -> "1.0.2"
      * clones SettingsActivity -> com.bramsgboard.mod.BramsSettingsActivity (exported=true, shared taskAffinity)
      * disables 9 overlapping GboardPatches meta-data flags
  - res/aYz.xml (method.xml): points android:settingsActivity directly to BramsSettingsActivity
  - res/B_o.xml & res/IeH.xml: replaces stock Theme with unified GBrams entry, strips Share/Rate/Footer clutter
  - res/0CM.xml (setting_preferences.xml): strips dead/duplicate Keys, Font, Theme, Sound, Haptics & Launcher rows
  - res/a0i.xml, res/8Cq.xml, res/aa5.xml, res/nBM.xml: Standard Vietnamese Telex layout
"""
import os
import struct
import zipfile

RES_XML_TYPE = 0x0003
RES_STRING_POOL_TYPE = 0x0001
RES_XML_RESOURCE_MAP_TYPE = 0x0180
RES_XML_START_ELEMENT_TYPE = 0x0102
RES_XML_END_ELEMENT_TYPE = 0x0103

TYPE_REFERENCE = 0x01
TYPE_ATTRIBUTE = 0x02
TYPE_STRING = 0x03
TYPE_INT_BOOLEAN = 0x12

PKG_NAME = "gboardsamsung.com.google.android.inputmethod.latin"
ACT_CLASS = "com.bramsgboard.mod.BramsSettingsActivity"
GBOARD_SETTINGS_CLASS = "com.google.android.apps.inputmethod.latin.preference.SettingsActivity"

DISABLED_PATCH_FEATURES = {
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
}

DISABLED_BACKGROUND_COMPONENTS = {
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
}


def encode_utf8_entry(s: str) -> bytes:
    u16_len = len(s.encode("utf-16-le")) // 2
    u8 = s.encode("utf-8")
    u8_len = len(u8)

    def enc_len(n: int) -> bytes:
        if n < 0x80:
            return bytes([n])
        return bytes([0x80 | (n >> 8), n & 0xFF])

    return enc_len(u16_len) + enc_len(u8_len) + u8 + b"\x00"


def encode_utf16_entry(s: str) -> bytes:
    u16 = s.encode("utf-16-le")
    u16_len = len(u16) // 2
    if u16_len < 0x8000:
        hdr = struct.pack("<H", u16_len)
    else:
        hdr = struct.pack("<HH", 0x8000 | (u16_len >> 16), u16_len & 0xFFFF)
    return hdr + u16 + b"\x00\x00"


def parse_axml(data: bytes):
    t, hs, total_sz = struct.unpack_from("<HHI", data, 0)
    assert t == RES_XML_TYPE
    st_t, st_hs, st_sz, sc, stc, flags, s_start, st_start = struct.unpack_from("<HHIIIIII", data, 8)
    assert st_t == RES_STRING_POOL_TYPE and stc == 0
    is_utf8 = (flags & 0x100) != 0

    offsets = list(struct.unpack_from(f"<{sc}I", data, 8 + 28))
    pool_data_abs = 8 + s_start
    strings = []
    for off in offsets:
        p = pool_data_abs + off
        if is_utf8:
            b0 = data[p]; p += 1
            if b0 & 0x80:
                p += 1
            b1 = data[p]; p += 1
            if b1 & 0x80:
                u8_len = ((b1 & 0x7F) << 8) | data[p]; p += 1
            else:
                u8_len = b1
            strings.append(data[p:p + u8_len].decode("utf-8"))
        else:
            u16_len = struct.unpack_from("<H", data, p)[0]; p += 2
            if u16_len & 0x8000:
                lo = struct.unpack_from("<H", data, p)[0]; p += 2
                u16_len = ((u16_len & 0x7FFF) << 16) | lo
            strings.append(data[p:p + u16_len * 2].decode("utf-16-le"))

    rm_off = 8 + st_sz
    rm_t, rm_hs, rm_sz = struct.unpack_from("<HHI", data, rm_off)
    if rm_t == RES_XML_RESOURCE_MAP_TYPE:
        res_ids = list(struct.unpack_from(f"<{(rm_sz - 8) // 4}I", data, rm_off + 8))
        chunks_off = rm_off + rm_sz
    else:
        res_ids = []
        chunks_off = rm_off

    chunks = []
    pos = chunks_off
    while pos < len(data):
        ct, chs, csz = struct.unpack_from("<HHI", data, pos)
        chunks.append((ct, bytearray(data[pos:pos + csz])))
        pos += csz
    return strings, res_ids, flags, chunks


def build_axml(strings, res_ids, flags, chunks) -> bytes:
    is_utf8 = (flags & 0x100) != 0
    flags = flags & ~0x01
    sc = len(strings)
    encoded = [encode_utf8_entry(s) if is_utf8 else encode_utf16_entry(s) for s in strings]
    offsets = []
    cur = 0
    for e in encoded:
        offsets.append(cur)
        cur += len(e)
    s_start = 28 + sc * 4
    raw_pool = b"".join(encoded)
    st_sz_unaligned = s_start + len(raw_pool)
    pad = (4 - (st_sz_unaligned % 4)) % 4
    st_sz = st_sz_unaligned + pad
    str_pool = struct.pack("<HHIIIIII", RES_STRING_POOL_TYPE, 28, st_sz, sc, 0, flags, s_start, 0)
    str_pool += struct.pack(f"<{sc}I", *offsets) + raw_pool + (b"\x00" * pad)

    rm_sz = 8 + len(res_ids) * 4
    res_map = struct.pack("<HHI", RES_XML_RESOURCE_MAP_TYPE, 8, rm_sz)
    if res_ids:
        res_map += struct.pack(f"<{len(res_ids)}I", *res_ids)

    body = b"".join(bytes(c[1]) for c in chunks)
    total_sz = 8 + len(str_pool) + len(res_map) + len(body)
    return struct.pack("<HHI", RES_XML_TYPE, 8, total_sz) + str_pool + res_map + body


def shift_chunk_str_indices(chunks, min_idx: int, delta: int):
    def fix(idx: int) -> int:
        if idx == 0xFFFFFFFF:
            return idx
        return idx + delta if idx >= min_idx else idx

    for ct, buf in chunks:
        if ct in (0x0100, 0x0101):
            p, u = struct.unpack_from("<II", buf, 16)
            struct.pack_into("<II", buf, 16, fix(p), fix(u))
        elif ct == RES_XML_START_ELEMENT_TYPE:
            ns, name = struct.unpack_from("<II", buf, 16)
            struct.pack_into("<II", buf, 16, fix(ns), fix(name))
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            for i in range(attr_count):
                ao = base + i * attr_size
                ans, aname, raw_v, tv_sz, tv_z, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, ao)
                ans = fix(ans)
                aname = fix(aname)
                raw_v = fix(raw_v)
                if tv_type == TYPE_STRING:
                    tv_data = fix(tv_data)
                struct.pack_into("<IIIHBBI", buf, ao, ans, aname, raw_v, tv_sz, tv_z, tv_type, tv_data)
        elif ct == RES_XML_END_ELEMENT_TYPE:
            ns, name = struct.unpack_from("<II", buf, 16)
            struct.pack_into("<II", buf, 16, fix(ns), fix(name))


def make_start_element(ns_idx: int, name_idx: int, attrs) -> tuple:
    attrs_sorted = sorted(attrs, key=lambda x: x[5])
    attr_count = len(attrs_sorted)
    buf = bytearray(36 + attr_count * 20)
    struct.pack_into("<HHI", buf, 0, RES_XML_START_ELEMENT_TYPE, 16, len(buf))
    struct.pack_into("<II", buf, 8, 1, 0xFFFFFFFF)
    struct.pack_into("<II", buf, 16, ns_idx, name_idx)
    struct.pack_into("<HHHHHH", buf, 24, 20, 20, attr_count, 0, 0, 0)
    for i, (ans, aname, raw_v, vtype, vdata, _) in enumerate(attrs_sorted):
        struct.pack_into("<IIIHBBI", buf, 36 + i * 20, ans, aname, raw_v, 8, 0, vtype, vdata)
    return (RES_XML_START_ELEMENT_TYPE, buf)


def make_end_element(ns_idx: int, name_idx: int) -> tuple:
    buf = bytearray(24)
    struct.pack_into("<HHI", buf, 0, RES_XML_END_ELEMENT_TYPE, 16, 24)
    struct.pack_into("<II", buf, 8, 1, 0xFFFFFFFF)
    struct.pack_into("<II", buf, 16, ns_idx, name_idx)
    return (RES_XML_END_ELEMENT_TYPE, buf)


def make_attr_helper(strings, res_ids, chunks):
    def ensure_attr(attr_name: str, res_id: int) -> int:
        for i, rid in enumerate(res_ids):
            if rid == res_id:
                return i
        ins_pos = len(res_ids)
        strings.insert(ins_pos, attr_name)
        res_ids.append(res_id)
        shift_chunk_str_indices(chunks, ins_pos, 1)
        return ins_pos

    def add_str(s: str) -> int:
        for idx in range(len(res_ids), len(strings)):
            if strings[idx] == s:
                return idx
        strings.append(s)
        return len(strings) - 1

    return ensure_attr, add_str


def find_element_end(chunks, start_idx: int) -> int:
    depth = 0
    for idx in range(start_idx, len(chunks)):
        ct = chunks[idx][0]
        if ct == RES_XML_START_ELEMENT_TYPE:
            depth += 1
        elif ct == RES_XML_END_ELEMENT_TYPE:
            depth -= 1
            if depth == 0:
                return idx
    raise AssertionError(f"Unclosed element starting at chunk {start_idx}")


def remove_elements_by_key_refs(chunks, res_ids, target_key_refs: set):
    out = []
    removed = set()
    idx = 0
    while idx < len(chunks):
        ct, buf = chunks[idx]
        if ct == RES_XML_START_ELEMENT_TYPE:
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            matched_ref = None
            for i in range(attr_count):
                _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, base + i * attr_size)
                if aname < len(res_ids) and res_ids[aname] == 0x010101E8 and tv_type == TYPE_REFERENCE and tv_data in target_key_refs:
                    matched_ref = tv_data
                    break
            if matched_ref is not None:
                removed.add(matched_ref)
                end_idx = find_element_end(chunks, idx)
                idx = end_idx + 1
                continue
        out.append((ct, buf))
        idx += 1
    return out, removed


def read_target_version(base_dir: str) -> str:
    env_v = os.environ.get("GBRAMS_VERSION", "").strip()
    if env_v:
        return env_v.lstrip("vV")
    vf = os.path.join(base_dir, "VERSION")
    if os.path.isfile(vf):
        return open(vf, "r", encoding="utf-8").read().strip().lstrip("vV")
    return "1.0.3"


def patch_manifest(data: bytes, target_version: str = "1.0.3") -> bytes:
    strings, res_ids, flags, chunks = parse_axml(data)
    ensure_attr, add_str = make_attr_helper(strings, res_ids, chunks)

    old_ver = "18.5.4.993608717-release-arm64-v8a"
    assert old_ver in strings, "Expected base versionName in AndroidManifest.xml"
    strings[strings.index(old_ver)] = target_version

    # 0. Inject android.permission.REQUEST_INSTALL_PACKAGES for seamless in-app OTA update installation
    # ... and POST_NOTIFICATIONS for the new-version notice on Android 13+.
    for req_inst_perm in ("android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.POST_NOTIFICATIONS"):
        if req_inst_perm in strings:
            continue
        perm_idx_str = add_str(req_inst_perm)
        perm_tpl_pos = None
        for idx, (ct, buf) in enumerate(chunks):
            if ct == RES_XML_START_ELEMENT_TYPE:
                _, nm = struct.unpack_from("<II", buf, 16)
                if strings[nm] == "uses-permission":
                    perm_tpl_pos = idx
                    break
        assert perm_tpl_pos is not None, "No uses-permission template found in AndroidManifest.xml"
        perm_end_pos = find_element_end(chunks, perm_tpl_pos)
        nb = bytearray(chunks[perm_tpl_pos][1])
        attr_start, attr_size, attr_count = struct.unpack_from("<HHH", nb, 24)
        base_ao = 16 + attr_start
        for i in range(attr_count):
            ao = base_ao + i * attr_size
            ans, aname, raw_v, tv_sz, tv_z, tv_type, tv_data = struct.unpack_from("<IIIHBBI", nb, ao)
            rid = res_ids[aname] if aname < len(res_ids) else 0
            if rid == 0x01010003:
                struct.pack_into("<IIIHBBI", nb, ao, ans, aname, perm_idx_str, tv_sz, tv_z, TYPE_STRING, perm_idx_str)
        perm_pair = [(RES_XML_START_ELEMENT_TYPE, nb), (RES_XML_END_ELEMENT_TYPE, bytearray(chunks[perm_end_pos][1]))]
        chunks = chunks[:perm_end_pos + 1] + perm_pair + chunks[perm_end_pos + 1:]

    # 1. Disable overlapping GboardPatches <meta-data> features so only non-overlapping tools remain active
    disabled_found = set()
    for ct, buf in chunks:
        if ct == RES_XML_START_ELEMENT_TYPE:
            _, name_idx = struct.unpack_from("<II", buf, 16)
            if strings[name_idx] != "meta-data":
                continue
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            meta_name = None
            val_off = None
            for i in range(attr_count):
                ao = base + i * attr_size
                _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, ao)
                rid = res_ids[aname] if aname < len(res_ids) else 0
                if rid == 0x01010003 and tv_type == TYPE_STRING:
                    meta_name = strings[tv_data]
                elif rid == 0x01010024 and tv_type == TYPE_INT_BOOLEAN:
                    val_off = ao
            if meta_name in DISABLED_PATCH_FEATURES and val_off is not None:
                ans, aname, raw_v, tv_sz, tv_z, tv_type, _ = struct.unpack_from("<IIIHBBI", buf, val_off)
                struct.pack_into("<IIIHBBI", buf, val_off, ans, aname, 0xFFFFFFFF, tv_sz, tv_z, TYPE_INT_BOOLEAN, 0)
                disabled_found.add(meta_name)
    assert disabled_found == DISABLED_PATCH_FEATURES, (
        f"Missing GboardPatches meta-data flags: {DISABLED_PATCH_FEATURES - disabled_found}"
    )

    # 1b. Disable background ML training (:train), Primes (:primes_lifeboat), Phenotype & GMS broadcast wakeups
    a_name = ensure_attr("name", 0x01010003)
    a_enabled = ensure_attr("enabled", 0x0101000E)
    ns_android = strings.index("http://schemas.android.com/apk/res/android")
    disabled_bg_found = set()
    for c_idx, (ct, buf) in enumerate(chunks):
        if ct != RES_XML_START_ELEMENT_TYPE:
            continue
        _, name_idx = struct.unpack_from("<II", buf, 16)
        if strings[name_idx] not in ("service", "receiver"):
            continue
        attr_start, attr_size, attr_count, id_idx, cls_idx, sty_idx = struct.unpack_from("<HHHHHH", buf, 24)
        base = 16 + attr_start
        comp_name = None
        enabled_off = None
        insert_pos = attr_count
        for i in range(attr_count):
            ao = base + i * attr_size
            _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, ao)
            rid = res_ids[aname] if aname < len(res_ids) else 0x7FFFFFFF
            if rid == 0x01010003 and tv_type == TYPE_STRING:
                comp_name = strings[tv_data]
            elif rid == 0x0101000E:
                enabled_off = ao
            elif rid > 0x0101000E and insert_pos == attr_count:
                insert_pos = i
        if comp_name not in DISABLED_BACKGROUND_COMPONENTS:
            continue
        disabled_bg_found.add(comp_name)
        if enabled_off is not None:
            struct.pack_into("<IIIHBBI", buf, enabled_off, ns_android, a_enabled, 0xFFFFFFFF, 8, 0, TYPE_INT_BOOLEAN, 0)
        else:
            ins_byte_off = base + insert_pos * attr_size
            new_attr = struct.pack("<IIIHBBI", ns_android, a_enabled, 0xFFFFFFFF, 8, 0, TYPE_INT_BOOLEAN, 0)
            nb = bytearray(buf[:ins_byte_off]) + new_attr + bytearray(buf[ins_byte_off:])
            if id_idx > insert_pos:
                id_idx += 1
            if cls_idx > insert_pos:
                cls_idx += 1
            if sty_idx > insert_pos:
                sty_idx += 1
            struct.pack_into("<I", nb, 4, len(nb))
            struct.pack_into("<HHHHHH", nb, 24, attr_start, attr_size, attr_count + 1, id_idx, cls_idx, sty_idx)
            chunks[c_idx] = (ct, nb)
    assert disabled_bg_found == DISABLED_BACKGROUND_COMPONENTS, (
        f"Missing background components in AndroidManifest.xml: {DISABLED_BACKGROUND_COMPONENTS - disabled_bg_found}"
    )

    # 2. Clone com.google.android.apps.inputmethod.latin.preference.SettingsActivity -> BramsSettingsActivity
    #    keeping exported=true, singleTop launchMode, label=@0x7f140c9c, theme=@0x7f150433, configChanges=0x30, and shared taskAffinity!
    a_launch_mode = ensure_attr("launchMode", 0x0101001D)
    old_cls = strings.index(GBOARD_SETTINGS_CLASS)
    new_cls = add_str(ACT_CLASS)
    liq_cls = add_str("com.liquidglass.kb.SettingsActivity")

    act_start = None
    for idx, (ct, buf) in enumerate(chunks):
        if ct == RES_XML_START_ELEMENT_TYPE:
            _, name_idx = struct.unpack_from("<II", buf, 16)
            if strings[name_idx] != "activity":
                continue
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            for i in range(attr_count):
                _, aname, raw_v, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, base + i * attr_size)
                rid = res_ids[aname] if aname < len(res_ids) else 0
                if rid == 0x01010003 and (raw_v == old_cls or (tv_type == TYPE_STRING and tv_data == old_cls)):
                    act_start = idx
                    break
        if act_start is not None:
            break
    assert act_start is not None, "SettingsActivity not found in AndroidManifest.xml"
    act_end = find_element_end(chunks, act_start)
    assert act_end == act_start + 1, "Expected SettingsActivity to have no child intent-filters"

    def clone_activity(target_cls_idx: int, exported_bool: bool, single_top: bool = False):
        out = []
        for ct, buf in chunks[act_start:act_end + 1]:
            nb = bytearray(buf)
            if ct == RES_XML_START_ELEMENT_TYPE:
                attr_start, attr_size, attr_count, id_idx, cls_idx, sty_idx = struct.unpack_from("<HHHHHH", nb, 24)
                base = 16 + attr_start
                launch_off = None
                insert_pos = attr_count
                for i in range(attr_count):
                    ao = base + i * attr_size
                    ans, aname, raw_v, tv_sz, tv_z, tv_type, tv_data = struct.unpack_from("<IIIHBBI", nb, ao)
                    rid = res_ids[aname] if aname < len(res_ids) else 0x7FFFFFFF
                    if rid == 0x01010003:
                        if raw_v == old_cls:
                            raw_v = target_cls_idx
                        if tv_type == TYPE_STRING and tv_data == old_cls:
                            tv_data = target_cls_idx
                        struct.pack_into("<IIIHBBI", nb, ao, ans, aname, raw_v, tv_sz, tv_z, tv_type, tv_data)
                    elif rid == 0x01010010 and tv_type == TYPE_INT_BOOLEAN:
                        struct.pack_into("<IIIHBBI", nb, ao, ans, aname, 0xFFFFFFFF, tv_sz, tv_z, TYPE_INT_BOOLEAN,
                                         0xFFFFFFFF if exported_bool else 0)
                    elif rid == 0x0101001D:
                        launch_off = ao
                    elif rid > 0x0101001D and insert_pos == attr_count:
                        insert_pos = i
                if single_top:
                    if launch_off is not None:
                        struct.pack_into("<IIIHBBI", nb, launch_off, ns_android, a_launch_mode, 0xFFFFFFFF, 8, 0, 0x10, 1)
                    else:
                        ins_byte_off = base + insert_pos * attr_size
                        new_attr = struct.pack("<IIIHBBI", ns_android, a_launch_mode, 0xFFFFFFFF, 8, 0, 0x10, 1)
                        nb = bytearray(nb[:ins_byte_off]) + new_attr + bytearray(nb[ins_byte_off:])
                        if id_idx > insert_pos:
                            id_idx += 1
                        if cls_idx > insert_pos:
                            cls_idx += 1
                        if sty_idx > insert_pos:
                            sty_idx += 1
                        struct.pack_into("<I", nb, 4, len(nb))
                        struct.pack_into("<HHHHHH", nb, 24, attr_start, attr_size, attr_count + 1, id_idx, cls_idx, sty_idx)
            out.append((ct, nb))
        return out

    cloned = clone_activity(new_cls, True, True) + clone_activity(liq_cls, False, False)
    new_chunks = chunks[:act_end + 1] + cloned + chunks[act_end + 1:]

    # 3. Allow PackageManager.getApplicationIcon(pkg) for active-app press color ("Ứng dụng") on Android 11+
    queries_start = None
    for idx, (ct, buf) in enumerate(new_chunks):
        if ct == RES_XML_START_ELEMENT_TYPE:
            _, nm = struct.unpack_from("<II", buf, 16)
            if strings[nm] == "queries":
                queries_start = idx
                break
    assert queries_start is not None, "<queries> block not found in AndroidManifest.xml"
    queries_end = find_element_end(new_chunks, queries_start)
    NO_NS = 0xFFFFFFFF
    s_q_intent = add_str("intent")
    s_q_action = add_str("action")
    s_q_category = add_str("category")
    s_q_main = add_str("android.intent.action.MAIN")
    s_q_launcher = add_str("android.intent.category.LAUNCHER")
    s_q_speech_svc = add_str("android.speech.RecognitionService")
    s_q_recog_speech = add_str("android.speech.action.RECOGNIZE_SPEECH")
    launcher_query = [
        make_start_element(NO_NS, s_q_intent, []),
        make_start_element(NO_NS, s_q_action, [
            (ns_android, a_name, s_q_main, TYPE_STRING, s_q_main, 0x01010003),
        ]),
        make_end_element(NO_NS, s_q_action),
        make_start_element(NO_NS, s_q_category, [
            (ns_android, a_name, s_q_launcher, TYPE_STRING, s_q_launcher, 0x01010003),
        ]),
        make_end_element(NO_NS, s_q_category),
        make_end_element(NO_NS, s_q_intent),
        make_start_element(NO_NS, s_q_intent, []),
        make_start_element(NO_NS, s_q_action, [
            (ns_android, a_name, s_q_speech_svc, TYPE_STRING, s_q_speech_svc, 0x01010003),
        ]),
        make_end_element(NO_NS, s_q_action),
        make_end_element(NO_NS, s_q_intent),
        make_start_element(NO_NS, s_q_intent, []),
        make_start_element(NO_NS, s_q_action, [
            (ns_android, a_name, s_q_recog_speech, TYPE_STRING, s_q_recog_speech, 0x01010003),
        ]),
        make_end_element(NO_NS, s_q_action),
        make_end_element(NO_NS, s_q_intent),
    ]
    new_chunks = new_chunks[:queries_end] + launcher_query + new_chunks[queries_end:]
    return build_axml(strings, res_ids, flags, new_chunks)


def patch_input_method_xml(data: bytes) -> bytes:
    """Point <input-method android:settingsActivity='...'/> in res/aYz.xml directly to BramsSettingsActivity."""
    strings, res_ids, flags, chunks = parse_axml(data)
    replaced = 0
    for idx in range(len(res_ids), len(strings)):
        if strings[idx] == GBOARD_SETTINGS_CLASS:
            strings[idx] = ACT_CLASS
            replaced += 1
    assert replaced == 1, f"Expected 1 settingsActivity string in res/aYz.xml, found {replaced}"
    return build_axml(strings, res_ids, flags, chunks)


def build_unified_hub_header(strings, res_ids, chunks):
    ensure_attr, add_str = make_attr_helper(strings, res_ids, chunks)
    a_icon = ensure_attr("icon", 0x01010002)
    a_persistent = ensure_attr("persistent", 0x0101000D)
    a_target_pkg = ensure_attr("targetPackage", 0x01010021)
    a_action = ensure_attr("action", 0x0101002D)
    a_target_cls = ensure_attr("targetClass", 0x0101002F)
    a_title = ensure_attr("title", 0x010101E1)
    a_selectable = ensure_attr("selectable", 0x010101E6)
    a_key = ensure_attr("key", 0x010101E8)
    a_summary = ensure_attr("summary", 0x010101E9)

    ns_android = strings.index("http://schemas.android.com/apk/res/android")
    s_pref = add_str("com.google.android.libraries.inputmethod.settings.widget.HeaderPreference")
    s_intent = add_str("intent")
    s_pkg = add_str(PKG_NAME)
    s_act = add_str("android.intent.action.MAIN")
    s_cls = add_str(ACT_CLASS)
    k_i = add_str("gbrams_hub_entry")
    t_i = add_str("Giao diện, Phím cơ & Ánh sáng")
    m_i = add_str("236 chủ đề Brams, 18 dáng phím, 14 switch cơ học & 13 chế độ RGB")

    NO_NS = 0xFFFFFFFF
    NO_RAW = 0xFFFFFFFF
    return [
        make_start_element(NO_NS, s_pref, [
            (ns_android, a_icon, NO_RAW, TYPE_REFERENCE, 0x7F0804AE, 0x01010002),
            (ns_android, a_persistent, NO_RAW, TYPE_INT_BOOLEAN, 0, 0x0101000D),
            (ns_android, a_title, t_i, TYPE_STRING, t_i, 0x010101E1),
            (ns_android, a_selectable, NO_RAW, TYPE_INT_BOOLEAN, 0xFFFFFFFF, 0x010101E6),
            (ns_android, a_key, k_i, TYPE_STRING, k_i, 0x010101E8),
            (ns_android, a_summary, m_i, TYPE_STRING, m_i, 0x010101E9),
        ]),
        make_start_element(NO_NS, s_intent, [
            (ns_android, a_target_pkg, s_pkg, TYPE_STRING, s_pkg, 0x01010021),
            (ns_android, a_action, s_act, TYPE_STRING, s_act, 0x0101002D),
            (ns_android, a_target_cls, s_cls, TYPE_STRING, s_cls, 0x0101002F),
        ]),
        make_end_element(NO_NS, s_intent),
        make_end_element(NO_NS, s_pref),
    ]


def patch_main_or_legacy_settings(data: bytes) -> bytes:
    strings, res_ids, flags, chunks = parse_axml(data)
    injected = build_unified_hub_header(strings, res_ids, chunks)
    _, add_str = make_attr_helper(strings, res_ids, chunks)

    # 1. Replace stock ThemeListingFragment HeaderPreference (key=@0x7f140a7e) with unified GBrams entry
    theme_start = None
    for idx, (ct, buf) in enumerate(chunks):
        if ct == RES_XML_START_ELEMENT_TYPE:
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            for i in range(attr_count):
                _, _, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, base + i * attr_size)
                if tv_type == TYPE_REFERENCE and tv_data == 0x7F140A7E:
                    theme_start = idx
                    break
        if theme_start is not None:
            break
    assert theme_start is not None, "Could not find Theme HeaderPreference (0x7f140a7e)"
    theme_end = find_element_end(chunks, theme_start)
    chunks = chunks[:theme_start] + injected + chunks[theme_end + 1:]

    # 2. Remove Share Gboard (0x7f140a7c), Rate Gboard (0x7f140a7b), and Gboard work-profile footer (0x7f140a82)
    chunks, removed = remove_elements_by_key_refs(chunks, res_ids, {0x7F140A7C, 0x7F140A7B, 0x7F140A82})
    assert removed == {0x7F140A7C, 0x7F140A7B, 0x7F140A82}, f"Expected Share/Rate/Footer removed, got {removed}"

    # 3. Rename gboard_patches_entry title from 'Patches' (@0x7f1416fe) to 'Tiện ích mở rộng nâng cao'
    ext_title_idx = add_str("Tiện ích mở rộng nâng cao")
    renamed_patches = False
    for ct, buf in chunks:
        if ct == RES_XML_START_ELEMENT_TYPE:
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            is_patches = False
            title_off = None
            for i in range(attr_count):
                ao = base + i * attr_size
                _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, ao)
                rid = res_ids[aname] if aname < len(res_ids) else 0
                if rid == 0x010101E8 and tv_type == TYPE_STRING and strings[tv_data] == "gboard_patches_entry":
                    is_patches = True
                elif rid == 0x010101E1:
                    title_off = ao
            if is_patches and title_off is not None:
                ans, aname, _, tv_sz, tv_z, _, _ = struct.unpack_from("<IIIHBBI", buf, title_off)
                struct.pack_into("<IIIHBBI", buf, title_off, ans, aname, ext_title_idx, tv_sz, tv_z, TYPE_STRING, ext_title_idx)
                renamed_patches = True
    assert renamed_patches, "Expected to rename gboard_patches_entry in settings XML"
    return build_axml(strings, res_ids, flags, chunks)


def patch_preferences_xml(data: bytes) -> bytes:
    """Deduplicate res/0CM.xml so only unique Layout/Shortcuts/Emoji-Zoom/Accessibility preferences remain."""
    strings, res_ids, flags, chunks = parse_axml(data)

    redundant_keys = {
        0x7F140C02,  # Keys category (Number row, Globe, Emoji switch, Comma, Period -> all in GBrams Tab 4)
        0x7F140AB1,  # use_system_font (dead in Gboard; unified in GBrams Khung & Ký tự)
        0x7F1409D4,  # keyboard_font_size_setting (overridden by Brams P1.a1 renderer)
        0x7F140932,  # enable_battery_saver_theme (overridden by Brams Dark/OLED mode)
        0x7F140A8F,  # show_suggestion_strip (duplicate of GBrams Tab 4 Thanh gợi ý & Công cụ)
        0x7F14094B,  # enable_free_cursor_by_long_press_space (dead: TriggerFreeCursorMotionEventHandler is NOP'd; Brams 350ms 2D trackpad owns hold)
        0x7F14093E,  # enable_double_space_period (duplicate of GBrams Tab 4 Nhấn đúp cách)
        0x7F14096C,  # enable_secondary_digits (duplicate of GBrams Tab 4 Nhấn giữ phím để nhập số)
        0x7F14096D,  # enable_secondary_symbols (duplicate of GBrams Tab 4 Nhấn giữ phím để nhập ký hiệu)
        0x7F14094A,  # pref_enable_flick_symbols (moved into GBrams Tab 4 Vuốt phím để nhập ký hiệu nhanh)
        0x7F1409FF,  # keyboard_slide_sensitivity_ratio (dead: ScrubMoveMotionEventHandler is disabled; Brams ruler owns scrub)
        0x7F140975,  # enable_sound_on_keypress (conflicts with Brams 0ms SoundPool)
        0x7F140A95,  # sound_volume (depends on 0x7f140975; replaced by Brams Sound tab)
        0x7F140AA5,  # system_haptic_settings (redundant system link; Haptics unified in GBrams Tab 2)
        0x7F140978,  # enable_vibrate_on_keypress (unified in GBrams Tab 2)
        0x7F140AB4,  # vibration_duration (depends on 0x7f140978; unified in GBrams Tab 2)
        0x7F140961,  # enable_popup_on_keypress (unified in GBrams Tab 2)
        0x7F1409B7,  # key_long_press_delay (unified in GBrams Tab 2)
        0x7F140A8B,  # show_launcher_icon (unified in GBrams Tab 4)
    }
    chunks, removed = remove_elements_by_key_refs(chunks, res_ids, redundant_keys)
    assert removed == redundant_keys, f"Missing expected redundant keys in res/0CM.xml: {redundant_keys - removed}"

    # Verify zero broken android:dependency (0x010101ec) references remain
    present_keys = set()
    required_deps = set()
    for ct, buf in chunks:
        if ct == RES_XML_START_ELEMENT_TYPE:
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
            base = 16 + attr_start
            for i in range(attr_count):
                _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, base + i * attr_size)
                rid = res_ids[aname] if aname < len(res_ids) else 0
                if rid == 0x010101E8 and tv_type == TYPE_REFERENCE:
                    present_keys.add(tv_data)
                elif rid == 0x010101EC and tv_type == TYPE_REFERENCE:
                    required_deps.add(tv_data)
    missing_deps = required_deps - present_keys
    assert not missing_deps, f"Dangling android:dependency refs in res/0CM.xml: {[hex(x) for x in missing_deps]}"
    return build_axml(strings, res_ids, flags, chunks)


def patch_vietnamese_ime_xml(data: bytes) -> bytes:
    """Insert <include href='@0x7f1706bd' lang_def='@0x7f17068c' main_def='@0x7f1707eb' support_a11y_keyboard='true' variant='telex'/> as first layout in res/a0i.xml."""
    strings, res_ids, flags, chunks = parse_axml(data)
    assert len(res_ids) == 0, "Expected 0 res_ids in res/a0i.xml"
    _, add_str = make_attr_helper(strings, res_ids, chunks)

    NO_NS = 0xFFFFFFFF
    NO_RAW = 0xFFFFFFFF
    s_include = add_str("include")
    s_href = add_str("href")
    s_lang_def = add_str("lang_def")
    s_main_def = add_str("main_def")
    s_a11y = add_str("support_a11y_keyboard")
    s_variant = add_str("variant")
    s_telex = add_str("telex")

    telex_inc = [
        make_start_element(NO_NS, s_include, [
            (NO_NS, s_href, NO_RAW, TYPE_REFERENCE, 0x7F1706BD, 1),
            (NO_NS, s_lang_def, NO_RAW, TYPE_REFERENCE, 0x7F17068C, 2),
            (NO_NS, s_main_def, NO_RAW, TYPE_REFERENCE, 0x7F1707EB, 3),
            (NO_NS, s_a11y, NO_RAW, TYPE_INT_BOOLEAN, 0xFFFFFFFF, 4),
            (NO_NS, s_variant, s_telex, TYPE_STRING, s_telex, 5),
        ]),
        make_end_element(NO_NS, s_include),
    ]

    ime_idx = None
    for idx, (ct, buf) in enumerate(chunks):
        if ct == RES_XML_START_ELEMENT_TYPE:
            _, name = struct.unpack_from("<II", buf, 16)
            if strings[name] == "ime":
                ime_idx = idx
                break
    assert ime_idx is not None, "Could not find <ime> in res/a0i.xml"
    new_chunks = chunks[:ime_idx + 1] + telex_inc + chunks[ime_idx + 1:]
    return build_axml(strings, res_ids, flags, new_chunks)


def patch_vietnamese_cond_xml(data: bytes) -> bytes:
    """Clone <cond language='vi-VN' variant='qwerty'/> with variant='telex' inside <any_of> blocks."""
    strings, res_ids, flags, chunks = parse_axml(data)
    _, add_str = make_attr_helper(strings, res_ids, chunks)
    s_telex = add_str("telex")
    s_cond = strings.index("cond")
    s_lang = strings.index("language")
    s_var = strings.index("variant")
    s_vi = strings.index("vi-VN")
    s_qwerty = strings.index("qwerty")

    out_chunks = []
    cloned_count = 0
    idx = 0
    while idx < len(chunks):
        ct, buf = chunks[idx]
        out_chunks.append((ct, buf))
        if ct == RES_XML_START_ELEMENT_TYPE:
            _, name = struct.unpack_from("<II", buf, 16)
            if name == s_cond:
                attr_start, attr_size, attr_count = struct.unpack_from("<HHH", buf, 24)
                base = 16 + attr_start
                has_vi = False
                var_attr_off = None
                for i in range(attr_count):
                    ao = base + i * attr_size
                    _, aname, _, _, _, tv_type, tv_data = struct.unpack_from("<IIIHBBI", buf, ao)
                    if aname == s_lang and tv_type == TYPE_STRING and tv_data == s_vi:
                        has_vi = True
                    elif aname == s_var and tv_type == TYPE_STRING and tv_data == s_qwerty:
                        var_attr_off = ao
                if has_vi and var_attr_off is not None:
                    assert idx + 1 < len(chunks) and chunks[idx + 1][0] == RES_XML_END_ELEMENT_TYPE
                    out_chunks.append(chunks[idx + 1])
                    nb = bytearray(buf)
                    ans, aname, _, tv_sz, tv_z, tv_type, _ = struct.unpack_from("<IIIHBBI", nb, var_attr_off)
                    struct.pack_into("<IIIHBBI", nb, var_attr_off, ans, aname, s_telex, tv_sz, tv_z, tv_type, s_telex)
                    out_chunks.append((RES_XML_START_ELEMENT_TYPE, nb))
                    out_chunks.append((RES_XML_END_ELEMENT_TYPE, bytearray(chunks[idx + 1][1])))
                    cloned_count += 1
                    idx += 2
                    continue
        idx += 1
    assert cloned_count >= 1, "Expected at least one <cond language='vi-VN' variant='qwerty'/>"
    return build_axml(strings, res_ids, flags, out_chunks)


def patch_file_provider_paths_xml(data: bytes) -> bytes:
    """Add <cache-path name='gbrams_updates' path='updates/'/> to res/7Yf1.xml for OTA APK installation."""
    strings, res_ids, flags, chunks = parse_axml(data)
    assert len(res_ids) == 0, "Expected 0 res_ids in res/7Yf1.xml"
    _, add_str = make_attr_helper(strings, res_ids, chunks)
    NO_NS = 0xFFFFFFFF
    s_cache_path = add_str("cache-path")
    s_name = add_str("name")
    s_path = add_str("path")
    s_upd_name = add_str("gbrams_updates")
    s_upd_path = add_str("updates/")

    upd_elem = [
        make_start_element(NO_NS, s_cache_path, [
            (NO_NS, s_name, s_upd_name, TYPE_STRING, s_upd_name, 1),
            (NO_NS, s_path, s_upd_path, TYPE_STRING, s_upd_path, 2),
        ]),
        make_end_element(NO_NS, s_cache_path),
    ]
    paths_end = find_element_end(chunks, 0)
    new_chunks = chunks[:paths_end] + upd_elem + chunks[paths_end:]
    return build_axml(strings, res_ids, flags, new_chunks)


def main():
    base_dir = os.path.dirname(os.path.abspath(__file__))
    target_ver = read_target_version(base_dir)
    src_apk = os.path.join(base_dir, "input", "199580_GboardSamsung_v18_5_4_993608717_release_arm64_v8a_GboardSamsung.apk")
    out_dir = os.path.join(base_dir, "patched_xml")
    os.makedirs(out_dir, exist_ok=True)

    with zipfile.ZipFile(src_apk, "r") as zf:
        manifest = patch_manifest(zf.read("AndroidManifest.xml"), target_ver)
        ayz = patch_input_method_xml(zf.read("res/aYz.xml"))
        bo = patch_main_or_legacy_settings(zf.read("res/B_o.xml"))
        ieh = patch_main_or_legacy_settings(zf.read("res/IeH.xml"))
        cm = patch_preferences_xml(zf.read("res/0CM.xml"))
        a0i = patch_vietnamese_ime_xml(zf.read("res/a0i.xml"))
        c8q = patch_vietnamese_cond_xml(zf.read("res/8Cq.xml"))
        aa5 = patch_vietnamese_cond_xml(zf.read("res/aa5.xml"))
        nbm = patch_vietnamese_cond_xml(zf.read("res/nBM.xml"))
        fp_paths = patch_file_provider_paths_xml(zf.read("res/7Yf1.xml"))
        adaptive_icon_xml = zf.read("res/mipmap-anydpi-v26/ic_gboardsamsung_app.xml")

    os.makedirs(os.path.join(out_dir, "res"), exist_ok=True)
    for rel, content in (
        ("AndroidManifest.xml", manifest),
        ("res/aYz.xml", ayz),
        ("res/B_o.xml", bo),
        ("res/IeH.xml", ieh),
        ("res/0CM.xml", cm),
        ("res/a0i.xml", a0i),
        ("res/8Cq.xml", c8q),
        ("res/aa5.xml", aa5),
        ("res/nBM.xml", nbm),
        ("res/7Yf1.xml", fp_paths),
        ("res/Ki_.xml", adaptive_icon_xml),
        ("res/31D.xml", adaptive_icon_xml),
    ):
        with open(os.path.join(out_dir, rel), "wb") as f:
            f.write(content)
    print(f"Successfully patched AndroidManifest.xml (v{target_ver} + REQUEST_INSTALL_PACKAGES), res/aYz.xml, deduplicated settings XMLs, GBrams icons, and Vietnamese TELEX XMLs!")


if __name__ == "__main__":
    main()
