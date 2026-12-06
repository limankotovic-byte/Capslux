#!/usr/bin/env python3
"""Review exact runtime POMs and retain original legal texts from cached artifacts."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import urllib.request
import xml.etree.ElementTree as ET
from zipfile import ZipFile

PROTOBUF = "androidx.datastore:datastore-preferences-external-protobuf"
LEGAL = re.compile(r"^(license|licence|notice|copying|copyright|third[-_ ]party)(?:$|[._ -])", re.I)
LIMIT = 2_000_000


def parse_pom(data):
    root = ET.fromstring(data)
    for node in root.iter():
        node.tag = node.tag.split("}")[-1]
    return root


def load_pom(coordinate, cache):
    group, module, version = coordinate.split(":")
    folder = cache / group / module / version
    poms = sorted(folder.glob(f"*/{module}-{version}.pom"))
    base = "https://dl.google.com/dl/android/maven2" if group.startswith("androidx.") else "https://repo.maven.apache.org/maven2"
    url = f"{base}/{group.replace('.', '/')}/{module}/{version}/{module}-{version}.pom"
    if poms:
        data = poms[0].read_bytes()
    else:
        request = urllib.request.Request(url, headers={"User-Agent": "Capslux-release-audit/1"})
        with urllib.request.urlopen(request, timeout=15) as response:
            data = response.read(LIMIT)
    return data, url


def resolve_pom_licenses(coordinate, cache, seen=()):
    if coordinate in seen or len(seen) >= 8:
        raise ValueError("Maven parent cycle or excessive depth")
    data, url = load_pom(coordinate, cache)
    root = parse_pom(data)
    evidence = [{"coordinate": coordinate, "pom": url, "sha256": hashlib.sha256(data).hexdigest()}]
    licenses = [(x.findtext("name", ""), x.findtext("url", "")) for x in root.findall("./licenses/license")]
    if licenses:
        return licenses, evidence
    parent = root.find("parent")
    if parent is None:
        return [], evidence
    parts = [parent.findtext(key, "") for key in ("groupId", "artifactId", "version")]
    if not all(re.fullmatch(r"[A-Za-z0-9_.+-]+", part) for part in parts):
        raise ValueError("Invalid or unresolved parent coordinates")
    inherited, chain = resolve_pom_licenses(":".join(parts), cache, seen + (coordinate,))
    return inherited, evidence + chain


def expected_license(coordinate):
    return "BSD-3-Clause" if coordinate.rsplit(":", 1)[0] == PROTOBUF else "Apache-2.0"


def classify(name, url):
    value = (name + " " + url).lower()
    if "apache" in value and ("2.0" in value or "2_0" in value):
        return "Apache-2.0"
    if "bsd" in value and ("3-clause" in value or "3 clause" in value or "three" in value):
        return "BSD-3-Clause"
    return "UNKNOWN"


def scan_zip(archive, prefix, entries, depth=0):
    for member in archive.infolist():
        if member.is_dir() or member.file_size > LIMIT:
            continue
        basename = PurePosixPath(member.filename).name
        if LEGAL.match(basename):
            data = archive.read(member)
            if data:
                entries.append((prefix + "!" + member.filename, data))
        elif depth == 0 and basename.endswith(".jar"):
            with ZipFile(io.BytesIO(archive.read(member))) as nested:
                scan_zip(nested, prefix + "!" + member.filename, entries, depth + 1)


def inspect(coordinate, cache):
    group, module, version = coordinate.split(":")
    folder = cache / group / module / version
    files = sorted(folder.glob("*/*"))
    base = "https://dl.google.com/dl/android/maven2" if group.startswith("androidx.") else "https://repo.maven.apache.org/maven2"
    url = f"{base}/{group.replace('.', '/')}/{module}/{version}/{module}-{version}.pom"
    result = {"coordinate": coordinate, "expected": expected_license(coordinate), "pom": url}
    errors = []
    entries = []
    try:
        licenses, evidence = resolve_pom_licenses(coordinate, cache)
        result["declared_licenses"] = licenses
        result["pom_sha256"] = evidence[0]["sha256"]
        result["pom_license_chain"] = evidence
        if result["expected"] not in {classify(*item) for item in licenses}:
            errors.append(f"{coordinate}: missing or unexpected POM license {licenses}")
        if any(classify(*item) == "UNKNOWN" for item in licenses):
            errors.append(f"{coordinate}: additional license requires review")
    except Exception as exc:
        errors.append(f"{coordinate}: metadata review failed ({type(exc).__name__})")
    binaries = [p for p in files if p.suffix in {".aar", ".jar", ".klib"} and not p.name.endswith(("-sources.jar", "-javadoc.jar"))]
    result["cached_archives"] = [p.name for p in binaries]
    for binary in binaries:
        try:
            with ZipFile(binary) as archive:
                scan_zip(archive, binary.name, entries)
        except Exception as exc:
            errors.append(f"{coordinate}: cannot inspect {binary.name} ({type(exc).__name__})")
    result["notice_paths"] = [name for name, _ in entries]
    return result, errors, entries


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inventory", type=Path)
    parser.add_argument("--cache", type=Path, default=Path(os.environ.get("GRADLE_USER_HOME", str(Path.home() / ".gradle"))) / "caches/modules-2/files-2.1")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    coordinates = sorted(set(args.inventory.read_text().splitlines()) - {""})
    if not coordinates:
        raise SystemExit("Empty inventory")
    args.output.mkdir(parents=True, exist_ok=True)
    errors, records, notices = [], [], {}
    with ThreadPoolExecutor(max_workers=8) as executor:
        for result, issues, entries in executor.map(lambda c: inspect(c, args.cache), coordinates):
            records.append(result)
            errors.extend(issues)
            for name, data in entries:
                digest = hashlib.sha256(data).hexdigest()
                notices.setdefault(digest, {"data": data, "sources": []})["sources"].append(result["coordinate"] + "!" + name)
    index = []
    for digest, item in sorted(notices.items()):
        filename = digest + ".txt"
        (args.output / filename).write_bytes(item["data"])
        index.append({"file": filename, "sources": sorted(set(item["sources"]))})
    (args.output / "index.json").write_text(json.dumps(index, indent=2) + "\n")
    (args.output / "metadata.json").write_text(json.dumps(records, indent=2) + "\n")
    inspected = sum(len(record["cached_archives"]) for record in records)
    print(f"Inspected {inspected} cached binary archives.")
    if inspected == 0:
        errors.append("No binary artifacts found in the Gradle cache")
    print(f"Reviewed {len(records)} coordinates; collected {len(notices)} distinct original legal texts.")
    (args.output / "review-errors.txt").write_text("\n".join(errors) + ("\n" if errors else ""))
    for error in errors:
        print("ERROR:", error)
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
