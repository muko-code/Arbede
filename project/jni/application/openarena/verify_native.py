"""Check the signed Arbede APK before uploading it from the Linux runner."""

import json
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import tempfile
from zipfile import ZipFile


# ELF class, e_machine. Android requires 16 KB support on 64-bit targets.
ABIS = {
    "armeabi-v7a": (1, 40),
    "arm64-v8a": (2, 183),
    "x86": (1, 3),
    "x86_64": (2, 62),
}

# Includes the libraries explicitly loaded by Java, even without a DT_NEEDED
# reference. The SDL port renames curl and OpenSSL in Globals.LibraryNamesMap.
REQUIRED = {
    "libapplication.so", "libopenal.so",
    "libsdl-1.2.so", "libsdl_native_helpers.so", "libsdl_main.so",
    "libsdl_image.so", "libsdl_mixer.so", "libcurl-sdl.so",
    "libcrypto.so.sdl.1.so", "libssl.so.sdl.1.so",
}


def check_elf(data, name, abi, available, scratch):
    if len(data) < 20 or data[:4] != b"\x7fELF" or data[5] != 1:
        raise ValueError(f"{name}: expected a little-endian ELF file")
    kind, machine = struct.unpack_from("<HH", data, 16)
    if kind != 3 or (data[4], machine) != ABIS[abi]:
        raise ValueError(f"{name}: expected ET_DYN for {abi}, got type={kind}, "
                         f"class={data[4]}, machine={machine}")

    scratch.write_bytes(data)
    info = subprocess.check_output(
        ["readelf", "-Wld", scratch], text=True, env={**os.environ, "LC_ALL": "C"}
    )
    loads = [line.split() for line in info.splitlines() if line.strip().startswith("LOAD ")]
    if not loads or " DYNAMIC " not in info:
        raise ValueError(f"{name}: missing loadable or dynamic segment")
    if data[4] == 2:
        for load in loads:
            offset, address = int(load[1], 16), int(load[2], 16)
            if int(load[-1], 16) < 16384 or (address - offset) % 16384:
                raise ValueError(f"{name}: PT_LOAD at {load[1]} is not 16 KB compatible")

    needed = set(re.findall(r"\(NEEDED\).*?\[(.*?)\]", info))
    missing = needed - available
    if missing:
        raise ValueError(f"{name}: unresolved DT_NEEDED: {sorted(missing)}")


def verify(apk, ndk):
    system_libs = json.loads((ndk / "meta/system_libs.json").read_text())
    # Match minSdk 24. A runtime such as libc++_shared.so must be packaged
    # whenever any native object references it through DT_NEEDED.
    platform = {lib for lib, since in system_libs.items() if int(since) <= 24}
    with ZipFile(apk) as archive, tempfile.TemporaryDirectory() as temp:
        libraries = {abi: set() for abi in ABIS}
        for name in archive.namelist():
            if not name.startswith("lib/") or not name.endswith(".so"):
                continue
            _, abi, lib = name.split("/", 2)
            if abi not in ABIS or "/" in lib or lib in libraries[abi]:
                raise ValueError(f"Unexpected or duplicate library: {name}")
            libraries[abi].add(lib)

        for abi, libs in libraries.items():
            missing = REQUIRED - libs
            if ABIS[abi][0] == 1 and "libupnpc.so" not in libs:
                missing.add("libupnpc.so")
            if missing:
                raise ValueError(f"{abi}: missing libraries: {sorted(missing)}")
            for lib in sorted(libs):
                name = f"lib/{abi}/{lib}"
                check_elf(archive.read(name), name, abi, libs | platform, Path(temp) / "lib.so")
            print(f"{abi}: verified {len(libs)} native files")


if __name__ == "__main__":
    try:
        verify(sys.argv[1], Path(os.environ["ANDROID_NDK_HOME"]))
    except ValueError as error:
        sys.exit(f"::error::{error}")
