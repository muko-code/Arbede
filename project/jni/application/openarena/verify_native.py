"""Check the signed Arbede APK before uploading it from the Linux runner."""

import json
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import tempfile
from zipfile import ZIP_STORED, ZipFile


# ELF e_machine values for the two supported 64-bit targets.
ABIS = {"arm64-v8a": 183, "x86_64": 62}
PAGE = 16384

# Includes the libraries explicitly loaded by Java, even without a DT_NEEDED
# reference. The SDL port renames curl and OpenSSL in Globals.LibraryNamesMap.
REQUIRED = {
    "libapplication.so", "libopenal.so", "libc++_shared.so",
    "libsdl-1.2.so", "libsdl_native_helpers.so", "libsdl_main.so",
    "libsdl_image.so", "libsdl_mixer.so", "libcurl-sdl.so",
    "libcrypto.so.sdl.1.so", "libssl.so.sdl.1.so",
}


def check_elf(data, name, abi, available, scratch):
    if len(data) < 20 or data[:4] != b"\x7fELF" or data[5] != 1:
        raise ValueError(f"{name}: expected a little-endian ELF file")
    kind, machine = struct.unpack_from("<HH", data, 16)
    if kind != 3 or data[4] != 2 or machine != ABIS[abi]:
        raise ValueError(f"{name}: expected ELF64 ET_DYN for {abi}, got type={kind}, "
                         f"class={data[4]}, machine={machine}")

    scratch.write_bytes(data)
    info = subprocess.check_output(
        ["readelf", "-h", "-lW", "-d", scratch], text=True, env={**os.environ, "LC_ALL": "C"}
    )
    loads = [line.split() for line in info.splitlines() if line.strip().startswith("LOAD ")]
    if not loads or " DYNAMIC " not in info:
        raise ValueError(f"{name}: missing loadable or dynamic segment")
    alignments = set()
    for load in loads:
        offset, address, align = (int(load[i], 16) for i in (1, 2, -1))
        alignments.add(align)
        if (align < PAGE or align % PAGE or align & (align - 1)
                or (address - offset) % align):
            raise ValueError(f"{name}: invalid PT_LOAD offset={offset:#x}, "
                             f"address={address:#x}, alignment={align:#x}")

    needed = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", info))
    missing = needed - available
    if missing:
        raise ValueError(f"{name}: unresolved DT_NEEDED: {sorted(missing)}")
    return alignments


def verify(apk, ndk):
    system_libs = json.loads((ndk / "meta/system_libs.json").read_text())
    # Match minSdk 24. A runtime such as libc++_shared.so must be packaged
    # whenever any native object references it through DT_NEEDED.
    platform = {lib for lib, since in system_libs.items() if int(since) <= 24}
    with ZipFile(apk) as archive, tempfile.TemporaryDirectory() as temp:
        libraries = {abi: set() for abi in ABIS}
        for entry in archive.infolist():
            name = entry.filename
            if not name.startswith("lib/"):
                if name.endswith(".so"):
                    raise ValueError(f"Native library outside lib/: {name}")
                continue
            if entry.is_dir() and (name == "lib/" or name in {f"lib/{abi}/" for abi in ABIS}):
                continue
            _, abi, lib = name.split("/", 2)
            if abi not in ABIS or lib not in REQUIRED or lib in libraries[abi]:
                raise ValueError(f"Unexpected or duplicate library: {name}")
            if entry.compress_type != ZIP_STORED:
                raise ValueError(f"{name}: native libraries must be stored uncompressed")
            libraries[abi].add(lib)

        for abi, libs in libraries.items():
            missing = REQUIRED - libs
            if missing:
                raise ValueError(f"{abi}: missing libraries: {sorted(missing)}")
            alignments = set()
            for lib in sorted(libs):
                name = f"lib/{abi}/{lib}"
                alignments.update(check_elf(archive.read(name), name, abi, libs | platform,
                                            Path(temp) / "lib.so"))
            values = ", ".join(hex(size) for size in sorted(alignments))
            print(f"::notice::{abi}: {len(libs)} ELF64 libraries, ZIP_STORED, PT_LOAD {values}")


if __name__ == "__main__":
    try:
        verify(sys.argv[1], Path(os.environ["ANDROID_NDK_HOME"]))
    except ValueError as error:
        sys.exit(f"::error::{error}")
