"""Economy parity: every number in the iOS game tables must appear, in the same order, in the Kotlin port.

iOS (Swift) is the source of truth for Cosmica's economy and stays untouched; the Android twin keeps its
content files line-for-line equivalent. This script strips comments and string literals from each Swift file
and its Kotlin counterpart, pulls out the numeric literals in order, and diffs the two sequences.
Run in CI (android.yml) and before shipping a balance change on either platform:

    python scripts/economy_parity.py            # exit 1 on any drift
    python scripts/economy_parity.py --verbose  # also print the matched counts

A Swift balance change therefore fails Android CI until the Kotlin table gets the same change.
Known, intentional differences go in ALLOW (file -> list of (swift_value, kotlin_value) pairs, None = missing).
"""
import argparse
import difflib
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SWIFT = os.path.join(ROOT, "Cosmica")
KOTLIN = os.path.join(ROOT, "android", "app", "src", "main", "java", "com", "compofelice", "cosmica")

# Swift files that hold economy numbers (relative to Cosmica/). The Kotlin twin has the same base name.
FILES = [
    "Game/Content/GameContent.swift",
    "Game/Content/CosmicTree.swift",
    "Game/Model/Tier.swift",
    "Game/Model/Achievement.swift",
    "Game/Model/CosmicWonder.swift",
    "Game/Model/VoidWonder.swift",
    "Game/Model/GeneratorSpecialization.swift",
    "Game/Model/CosmicEvent.swift",
    "Game/Model/DailyReward.swift",
    "Game/Model/WeeklyChallenge.swift",
    "Game/Model/SeasonalTrail.swift",
    "Game/Engine/CostCurve.swift",
    "Game/Engine/PrestigeCalculator.swift",
    "Game/Engine/CosmosCalculator.swift",
    "Game/Engine/MultiverseCalculator.swift",
    "Game/Engine/Omniverse.swift",
    "Game/Engine/Rifts.swift",
    "Game/Engine/OfflineAccrual.swift",
]

ALLOW: dict = {}

NUM = re.compile(r"(?<![\w.$])(\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?)(?:[fFL]|UL)?(?![\w])")


def strip(src: str) -> str:
    src = re.sub(r"/\*.*?\*/", " ", src, flags=re.S)          # block comments
    src = re.sub(r'"""(.*?)"""', '""', src, flags=re.S)        # raw/multiline strings
    src = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', src)            # string literals (drops \(…) interpolation too)
    src = re.sub(r"//[^\n]*", " ", src)                         # line comments
    return src


def numbers(path: str) -> list:
    out = []
    for m in NUM.finditer(strip(open(path, encoding="utf-8").read())):
        try:
            out.append(float(m.group(1).replace("_", "")))
        except ValueError:
            pass
    return out


def find_kotlin(base: str) -> str | None:
    for dirpath, _, names in os.walk(KOTLIN):
        if base + ".kt" in names:
            return os.path.join(dirpath, base + ".kt")
    return None


def same(a: float, b: float) -> bool:
    return a == b or (a != 0 and abs(a - b) / abs(a) < 1e-12)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--verbose", action="store_true")
    args = ap.parse_args()
    failures = 0
    for rel in FILES:
        swift = os.path.join(SWIFT, rel)
        base = os.path.splitext(os.path.basename(rel))[0]
        kt = find_kotlin(base)
        if kt is None:
            print(f"FAIL {base}: no {base}.kt in the Android sources")
            failures += 1
            continue
        s, k = numbers(swift), numbers(kt)
        # Compare as rounded strings so 1.0 == 1 and 1e9 == 1000000000.
        sk = [repr(round(x, 12)) for x in s]
        kk = [repr(round(x, 12)) for x in k]
        allowed = {(a, b) for a, b in ALLOW.get(base, [])}
        diffs = []
        for op, i1, i2, j1, j2 in difflib.SequenceMatcher(a=sk, b=kk, autojunk=False).get_opcodes():
            if op == "equal":
                continue
            sv, kv = s[i1:i2], k[j1:j2]
            pairs = list(zip(sv, kv)) + [(x, None) for x in sv[len(kv):]] + [(None, y) for y in kv[len(sv):]]
            for a, b in pairs:
                if a is not None and b is not None and same(a, b):
                    continue
                if (a, b) in allowed:
                    continue
                diffs.append((op, a, b))
        if diffs:
            failures += 1
            print(f"FAIL {base}: {len(diffs)} difference(s) (swift {len(s)} numbers, kotlin {len(k)})")
            for op, a, b in diffs[:25]:
                print(f"   {op:8} swift={a!s:>24}  kotlin={b!s:>24}")
        elif args.verbose:
            print(f"ok   {base}: {len(s)} numbers match")
    if failures:
        print(f"\n{failures} file(s) drifted. Port the Swift change to Kotlin (or list an intentional one in ALLOW).")
        return 1
    print(f"economy parity ok ({len(FILES)} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
