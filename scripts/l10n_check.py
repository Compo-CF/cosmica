#!/usr/bin/env python3
"""Every string Xcode exports must have a German and French translation with the same placeholders.
Usage: l10n_check.py en.xliff   (run by .github/workflows/l10n-export.yml)"""
import re, sys, xml.etree.ElementTree as ET
NS = {"x": "urn:oasis:names:tc:xliff:document:1.2"}
SPEC = re.compile(r"%(?:\d+\$)?(@|lld|lf|d)")
# Developer-only screens, legal page dates, brand names and comments the exporter picks up.
IGNORE = {"0", "%llds", "After Hours Dev Studio", "COSMICA", "Cosmica", "Generator name", "Global upgrade name", "Test Ad 320×50",
          "Last updated: June 25, 2026", "Last updated: November 8, 2026"}
dev = open("Cosmica/UI/DeveloperRestoreView.swift", encoding="utf-8").read()
keys = {u.get("id") for f in ET.parse(sys.argv[1]).getroot().findall("x:file", NS) if "InfoPlist" not in f.get("original")
        for u in f.findall(".//x:trans-unit", NS)}
bad = 0
for lang in ("de", "fr"):
    text = open(f"Cosmica/Resources/{lang}.lproj/Localizable.strings", encoding="utf-8").read()
    rows = {a.replace('\\"', '"'): b for a, b in re.findall(r'^"((?:[^"\\]|\\.)*)" = "((?:[^"\\]|\\.)*)";$', text, re.M)}
    for k in sorted(keys - IGNORE):
        if not re.search(r"[A-Za-z]{1,}", SPEC.sub("", k)): continue
        if k not in rows:
            if f'"{k}"' in dev or k.startswith(("Unlocked: ", "%@: %lld/%lld")): continue
            print(f"{lang}: missing {k!r}"); bad += 1
        elif sorted(SPEC.findall(k.replace("%%", ""))) != sorted(SPEC.findall(rows[k].replace("%%", ""))):
            print(f"{lang}: placeholders differ {k!r}"); bad += 1
    print(f"{lang}: {len(rows)} strings")
sys.exit(1 if bad else 0)
