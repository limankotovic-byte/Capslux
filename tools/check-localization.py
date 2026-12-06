#!/usr/bin/env python3
"""Check Android localization coverage and format arguments, without dependencies.

Run from any directory: python3 tools/check-localization.py
Use --strict when the translations are ready for release.
"""
from pathlib import Path
from collections import Counter
import argparse
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LOCALES = ("ru", "zh-rCN", "es", "pt-rBR", "in", "de", "ja", "ko", "fr", "tr", "uk", "pl", "it", "hi")
TYPES = {"string", "plurals", "string-array"}
PLACEHOLDER = re.compile(r"%(?:\d+\$[-#+ 0,(<]*\d*(?:\.\d+)?[a-zA-Z]|[-#+0,(<]*\d*(?:\.\d+)?[a-zA-Z]|%)")


def read(folder):
    result = {}
    for file in sorted(folder.glob("*.xml")):
        for entry in ET.parse(file).getroot():
            if entry.tag not in TYPES or "name" not in entry.attrib:
                continue
            key = (entry.tag, entry.attrib["name"])
            if key in result:
                raise ValueError(f"{file}: duplicate resource {key}")
            result[key] = entry
    return result


def args(entry):
    return Counter(PLACEHOLDER.findall("".join(entry.itertext())))


def validate(source, target, label):
    errors = []
    if source.tag == "string":
        if args(source) != args(target):
            errors.append(f"{label}: format arguments differ")
    elif source.tag == "plurals":
        items = {item.get("quantity"): item for item in source}
        translated = {item.get("quantity"): item for item in target}
        if "other" not in translated:
            errors.append(f"{label}: missing 'other' plural form")
        for quantity, item in translated.items():
            expected = items.get(quantity, items.get("other"))
            if expected is None or args(expected) != args(item):
                errors.append(f"{label}/{quantity}: format arguments differ")
    elif source.tag == "string-array":
        if len(source) != len(target):
            errors.append(f"{label}: array length differs")
        for index, (old, new) in enumerate(zip(source, target)):
            if args(old) != args(new):
                errors.append(f"{label}/{index}: format arguments differ")
    return errors


# These are review candidates, not errors: product names, symbols and animation
# labels can legitimately be invariant. This intentionally does not pretend to
# parse all Kotlin expressions or infer whether a string reaches the UI.
UI_LITERAL = re.compile(
    r'\b(?:Text|SectionHint)\s*\(\s*"([^"\n]+)"'
    r'|\b(?:text|title|subtitle|contentDescription|hint|message)\s*=\s*"([^"\n]+)"'
)


def report_kotlin_candidates():
    files = 0
    candidates = 0
    for path in sorted(ROOT.glob("**/src/main/**/*.kt")):
        files += 1
        for index, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith(("//", "*")):
                continue
            for match in UI_LITERAL.finditer(line):
                value = next(group for group in match.groups() if group is not None)
                if not any(ch.isalpha() for ch in value):
                    continue
                candidates += 1
                print(f"KOTLIN REVIEW {path.relative_to(ROOT)}:{index}: {value}")
    print(f"Kotlin literal review: {candidates} candidates across {files} files (manual review required).")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict", action="store_true", help="Fail on missing translations")
    parser.add_argument("--missing", action="store_true", help="Print missing resource keys")
    parser.add_argument("--kotlin-candidates", action="store_true", help="Report possible user-facing Kotlin literals for review")
    options = parser.parse_args()
    errors = []
    counts = {locale: [0, 0] for locale in LOCALES}
    folders = sorted(ROOT.glob("**/src/main/res/values"))
    for folder in folders:
        source = read(folder)
        expected = {k: v for k, v in source.items() if v.get("translatable") != "false"}
        for locale in LOCALES:
            translated = read(folder.with_name("values-" + locale))
            label = f"{folder.relative_to(ROOT)} [{locale}]"
            counts[locale][0] += len(expected.keys() & translated.keys())
            counts[locale][1] += len(expected)
            for key, entry in translated.items():
                if key not in expected:
                    errors.append(f"{label}: unexpected or nontranslatable resource {key}")
                    continue
                errors.extend(validate(expected[key], entry, f"{label}/{key[1]}"))
            for key in sorted(expected.keys() - translated.keys()):
                if options.missing:
                    print(f"MISSING {label}/{key[1]}")
    for locale, (done, total) in counts.items():
        print(f"{locale:8} {done:4}/{total:<4} ({100 * done / max(total, 1):5.1f}%)")
    for error in errors:
        print(f"ERROR {error}", file=sys.stderr)
    if options.kotlin_candidates:
        report_kotlin_candidates()
    missing = any(done != total for done, total in counts.values())
    return int(bool(errors) or (options.strict and missing))


if __name__ == "__main__":
    sys.exit(main())
