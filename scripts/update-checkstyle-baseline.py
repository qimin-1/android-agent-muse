#!/usr/bin/env python3
"""Regenerate the frozen Checkstyle baseline from the latest report.

Usage:
    ./gradlew :app:checkstyleMain --console=plain
    python scripts/update-checkstyle-baseline.py

The gate (``:app:checkstyleGate``) fails only when a file's violation count
exceeds the frozen count.  Regenerate this file only when the team explicitly
accepts a new set of legacy findings; keep the diff reviewable.
"""
from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    report = root / "app" / "build" / "reports" / "checkstyle" / "main.xml"
    if not report.is_file():
        print(f"missing report: {report}", file=sys.stderr)
        print("run: ./gradlew :app:checkstyleMain", file=sys.stderr)
        return 1

    app_dir = (root / "app").resolve()
    rows: list[tuple[str, int]] = []
    for file_node in ET.parse(report).getroot().findall("file"):
        errors = file_node.findall("error")
        if not errors:
            continue
        path = Path(file_node.get("name", "")).resolve()
        try:
            rel = path.relative_to(app_dir).as_posix()
        except ValueError:
            print(f"report path outside app/: {path}", file=sys.stderr)
            return 1
        rows.append((rel, len(errors)))

    rows.sort()
    out = root / "config" / "checkstyle" / "baseline.txt"
    with out.open("w", encoding="utf-8", newline="\n") as fh:
        fh.write("# Frozen Checkstyle violation counts for the public tree.\n")
        fh.write("# Format: <path relative to app/>=<count>\n")
        fh.write("# Regenerate deliberately with: python scripts/update-checkstyle-baseline.py\n")
        for rel, count in rows:
            fh.write(f"{rel}={count}\n")

    print(f"wrote {out} ({len(rows)} files, {sum(n for _, n in rows)} violations)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())