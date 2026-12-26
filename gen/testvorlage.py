"""Schreibt die leere GameTest-Vorlage data/kataklysmen/structure/leer.nbt (5x3x5 Luft, gzip-NBT).

    python gen/testvorlage.py
"""
import gzip
import os
import struct

OUT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "gametest", "resources", "data", "kataklysmen", "structure", "leer.nbt")
DATA_VERSION = 3955  # 1.21.1


def s(text):
    b = text.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def tag_int(name, v):
    return b"\x03" + s(name) + struct.pack(">i", v)


def tag_list_int(name, values):
    return b"\x09" + s(name) + b"\x03" + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values)


def tag_list_empty(name):
    return b"\x09" + s(name) + b"\x00" + struct.pack(">i", 0)


def tag_list_compound(name, compounds):
    return b"\x09" + s(name) + b"\x0a" + struct.pack(">i", len(compounds)) + b"".join(c + b"\x00" for c in compounds)


def tag_string(name, v):
    return b"\x08" + s(name) + s(v)


def main():
    body = (tag_list_int("size", [5, 3, 5])
            + tag_list_empty("entities")
            + tag_list_empty("blocks")
            + tag_list_compound("palette", [tag_string("Name", "minecraft:air")])
            + tag_int("DataVersion", DATA_VERSION))
    root = b"\x0a" + s("") + body + b"\x00"
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with gzip.open(OUT, "wb") as f:
        f.write(root)
    print("geschrieben:", os.path.abspath(OUT))


if __name__ == "__main__":
    main()
