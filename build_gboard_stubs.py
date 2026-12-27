#!/usr/bin/env python3
"""Generates minimal compile-time bytecode stubs for AbstractIme & LatinIme (referencing default-package Loxk;, Lgao;, Lgae;, Lpdx;)."""
import os
import struct


def build_class(this_name, super_name, access_flags, fields, methods) -> bytes:
    cp = [None]
    utf8_map = {}
    cls_map = {}

    def add_utf8(s):
        if s in utf8_map:
            return utf8_map[s]
        b = s.encode("utf-8")
        cp.append(b"\x01" + struct.pack(">H", len(b)) + b)
        idx = len(cp) - 1
        utf8_map[s] = idx
        return idx

    def add_class(name):
        if name in cls_map:
            return cls_map[name]
        u = add_utf8(name)
        cp.append(b"\x07" + struct.pack(">H", u))
        idx = len(cp) - 1
        cls_map[name] = idx
        return idx

    def add_methodref(cls_name, m_name, m_desc):
        c_idx = add_class(cls_name)
        n_idx = add_utf8(m_name)
        d_idx = add_utf8(m_desc)
        cp.append(b"\x0c" + struct.pack(">HH", n_idx, d_idx))
        nt_idx = len(cp) - 1
        cp.append(b"\x0a" + struct.pack(">HH", c_idx, nt_idx))
        return len(cp) - 1

    this_idx = add_class(this_name)
    super_idx = add_class(super_name)
    code_attr_name = add_utf8("Code")

    f_bytes = bytearray()
    for acc, fn, fd in fields:
        f_bytes += struct.pack(">HHHH", acc, add_utf8(fn), add_utf8(fd), 0)

    m_bytes = bytearray()
    for acc, mn, md, ret_op, max_locals in methods:
        if mn == "<init>" and md == "()V":
            sup_init = add_methodref(super_name, "<init>", "()V")
            code = bytes([0x2A, 0xB7]) + struct.pack(">H", sup_init) + bytes([0xB1])
        else:
            code = bytes([0x01, 0xB0]) if ret_op == 0xB0 else bytes([ret_op])
        code_attr = struct.pack(">HHI", 1, max_locals, len(code)) + code + struct.pack(">HH", 0, 0)
        attr = struct.pack(">HI", code_attr_name, len(code_attr)) + code_attr
        m_bytes += struct.pack(">HHHH", acc, add_utf8(mn), add_utf8(md), 1) + attr

    out = bytearray()
    out += struct.pack(">IHH", 0xCAFEBABE, 0, 52)
    out += struct.pack(">H", len(cp))
    for entry in cp[1:]:
        out += entry
    out += struct.pack(">HHHH", access_flags, this_idx, super_idx, 0)
    out += struct.pack(">H", len(fields)) + f_bytes
    out += struct.pack(">H", len(methods)) + m_bytes
    out += struct.pack(">H", 0)
    return bytes(out)


def generate(out_dir: str):
    abs_dir = os.path.join(out_dir, "com/google/android/libraries/inputmethod/ime")
    lat_dir = os.path.join(out_dir, "com/google/android/apps/inputmethod/libs/latin5")
    os.makedirs(abs_dir, exist_ok=True)
    os.makedirs(lat_dir, exist_ok=True)

    abs_cls = build_class(
        "com/google/android/libraries/inputmethod/ime/AbstractIme",
        "java/lang/Object",
        0x0421,
        [
            (0x0001, "C", "Landroid/content/Context;"),
            (0x0001, "E", "Loxk;"),
            (0x0001, "F", "Lcom/google/android/libraries/inputmethod/metadata/ImeDef;"),
            (0x0001, "H", "Landroid/view/inputmethod/EditorInfo;"),
            (0x0001, "I", "Z"),
        ],
        [(0x0001, "<init>", "()V", 0xB1, 1)],
    )
    with open(os.path.join(abs_dir, "AbstractIme.class"), "wb") as f:
        f.write(abs_cls)

    lat_cls = build_class(
        "com/google/android/apps/inputmethod/libs/latin5/LatinIme",
        "com/google/android/libraries/inputmethod/ime/AbstractIme",
        0x0021,
        [
            (0x0001, "f", "Z"),
            (0x0001, "y", "Lgao;"),
        ],
        [
            (0x0001, "<init>", "()V", 0xB1, 1),
            (0x0011, "C", "(ZLgae;I)Lpdx;", 0xB0, 4),
            (0x0011, "b", "(Lohe;)V", 0xB1, 2),
        ],
    )
    with open(os.path.join(lat_dir, "LatinIme.class"), "wb") as f:
        f.write(lat_cls)

    meta_dir = os.path.join(out_dir, "com/google/android/libraries/inputmethod/metadata")
    wid_dir = os.path.join(out_dir, "com/google/android/libraries/inputmethod/widgets")
    os.makedirs(meta_dir, exist_ok=True)
    os.makedirs(wid_dir, exist_ok=True)

    act_cls = build_class(
        "com/google/android/libraries/inputmethod/metadata/ActionDef",
        "java/lang/Object",
        0x0031,
        [(0x0011, "f", "Lwns;")],
        [(0x0001, "<init>", "()V", 0xB1, 1)],
    )
    with open(os.path.join(meta_dir, "ActionDef.class"), "wb") as f:
        f.write(act_cls)

    skd_cls = build_class(
        "com/google/android/libraries/inputmethod/metadata/SoftKeyDef",
        "java/lang/Object",
        0x0031,
        [
            (0x0011, "k", "Lwns;"),
            (0x0011, "l", "[I"),
        ],
        [
            (0x0001, "<init>", "()V", 0xB1, 1),
            (0x0011, "g", "(Lqae;)Lcom/google/android/libraries/inputmethod/metadata/ActionDef;", 0xB0, 2),
        ],
    )
    with open(os.path.join(meta_dir, "SoftKeyDef.class"), "wb") as f:
        f.write(skd_cls)

    skv_cls = build_class(
        "com/google/android/libraries/inputmethod/widgets/SoftKeyView",
        "android/widget/FrameLayout",
        0x0021,
        [(0x0001, "e", "Lcom/google/android/libraries/inputmethod/metadata/SoftKeyDef;")],
        [],
    )
    with open(os.path.join(wid_dir, "SoftKeyView.class"), "wb") as f:
        f.write(skv_cls)


if __name__ == "__main__":
    base = os.path.dirname(os.path.abspath(__file__))
    generate(os.path.join(base, "stub_cls"))
