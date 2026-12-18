#!/usr/bin/env python3
"""Fail CI when Minecraft/DataGen logs contain asset or recipe loading errors."""
from __future__ import annotations

import re
import sys
from pathlib import Path

PATTERNS = [
    re.compile(r"Missing texture", re.IGNORECASE),
    re.compile(r"Unable to load model", re.IGNORECASE),
    re.compile(r"Missing model", re.IGNORECASE),
    re.compile(r"Invalid recipe", re.IGNORECASE),
    re.compile(r"Error parsing recipe", re.IGNORECASE),
    re.compile(r"Unknown recipe", re.IGNORECASE),
    re.compile(r"Failed to load recipe", re.IGNORECASE),
    re.compile(r"NoSuchFileException", re.IGNORECASE),
    re.compile(r"ERROR.*(?:recipe|model|texture)", re.IGNORECASE),
]


def main() -> int:
    files: list[Path] = []
    for argument in sys.argv[1:]:
        path = Path(argument)
        if path.is_dir():
            files.extend(path.rglob("latest.log"))
        elif path.is_file():
            files.append(path)
    if not files:
        print("No game logs were supplied; refusing to skip log verification", file=sys.stderr)
        return 1
    failures: list[str] = []
    for path in sorted(set(files)):
        try:
            lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
        except OSError as error:
            failures.append(f"{path}: {error}")
            continue
        for number, line in enumerate(lines, 1):
            if any(pattern.search(line) for pattern in PATTERNS):
                failures.append(f"{path}:{number}: {line.strip()}")
    if failures:
        print("Asset/recipe log verification failed:", file=sys.stderr)
        for failure in failures[:100]:
            print(failure, file=sys.stderr)
        return 1
    print(f"Checked {len(set(files))} game log(s): no missing asset/model or broken recipe errors")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
