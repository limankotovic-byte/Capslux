#!/usr/bin/env python3
"""Inventory-based license review; not a substitute for upstream artifact review."""
import argparse
import re
from pathlib import Path
from zipfile import ZipFile

EXACT = {
    "com.google.guava:listenablefuture": "https://github.com/google/guava",
    "com.squareup.okio:okio": "https://github.com/square/okio",
    "com.squareup.okio:okio-jvm": "https://github.com/square/okio",
    "org.jetbrains:annotations": "https://github.com/JetBrains/java-annotations",
    "org.jspecify:jspecify": "https://github.com/jspecify/jspecify",
    "org.jetbrains.kotlinx:atomicfu": "https://github.com/Kotlin/kotlinx-atomicfu",
    "org.jetbrains.kotlinx:atomicfu-jvm": "https://github.com/Kotlin/kotlinx-atomicfu",
}
PROTOBUF = "androidx.datastore:datastore-preferences-external-protobuf"
FONTS = ("comfortaa", "exo2", "jetbrainsmono", "unbounded")


def upstream(group, module):
    exact = EXACT.get(f"{group}:{module}")
    if exact:
        return exact
    if group.startswith("androidx."):
        return "https://github.com/androidx/androidx"
    if group == "org.jetbrains.kotlin" and module.startswith("kotlin-stdlib"):
        return "https://github.com/JetBrains/kotlin"
    if group == "org.jetbrains.kotlinx":
        if module.startswith("kotlinx-coroutines-"):
            return "https://github.com/Kotlin/kotlinx.coroutines"
        if module.startswith("kotlinx-serialization-"):
            return "https://github.com/Kotlin/kotlinx.serialization"
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    args = parser.parse_args()
    errors = []
    with ZipFile(args.apk) as archive:
        inventory = archive.read("assets/open-source/runtime-libraries.txt").decode("utf-8")
        coordinates = sorted(set(inventory.splitlines()) - {""})
        if not coordinates:
            errors.append("Empty runtime inventory")
        print("Coordinate | Candidate SPDX | Upstream project | Version review")
        for coordinate in coordinates:
            parts = coordinate.split(":")
            if len(parts) != 3 or not all(parts):
                errors.append(f"Invalid coordinate: {coordinate}")
                continue
            group, module, version = parts
            source = upstream(group, module)
            if source is None:
                errors.append(f"Unmapped dependency: {coordinate}")
            spdx = 'BSD-3-Clause' if f'{group}:{module}' == PROTOBUF else ('Apache-2.0' if source else 'UNKNOWN')
            print(f"{coordinate} | {spdx} | {source or '-'} | REQUIRED")
        notice = archive.read("assets/open-source/NOTICE.txt").decode("utf-8")
        if "Capslux" not in notice or "Copyright" not in notice:
            errors.append("Missing project attribution notice")
        bsd = archive.read("assets/open-source/Protobuf-BSD-3-Clause.txt").decode("utf-8")
        if "Copyright 2008 Google Inc." not in bsd or "Redistributions in binary form" not in bsd:
            errors.append("Missing Protobuf copyright or BSD terms")
        apache = archive.read("assets/open-source/Apache-2.0.txt").decode("utf-8")
        if "Version 2.0, January 2004" not in apache or "END OF TERMS AND CONDITIONS" not in apache:
            errors.append("Apache license text is missing or incomplete")
        for font in FONTS:
            name = f"assets/kapslux-fonts/licenses/{font}-OFL.txt"
            text = archive.read(name).decode("utf-8")
            if "SIL OPEN FONT LICENSE" not in text.upper() or not re.search(r"copyright", text, re.I):
                errors.append(f"Missing original font notice: {font}")
        print(f"\nRuntime coordinates: {len(coordinates)}")
        print("Exact versions, original notices and artwork still require review before release.")
        for error in errors:
            print(f"ERROR: {error}")
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
