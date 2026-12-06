#!/usr/bin/env python3
"""Counts test cases in JUnit XML reports and writes a shields.io endpoint badge.

Usage: test-badge.py LABEL OUTPUT.json REPORT_FILE_OR_DIR [...]

Counts <testcase> elements (not the suite attributes, which nested JUnit classes split
across files) and the ones with a <failure>, <error> or <skipped> child. Used by the CI
workflows on pushes to main; the JSON is published to the `badges` branch and shown in
the README via https://img.shields.io/endpoint?url=...
"""
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def report_files(paths):
    for raw in paths:
        path = Path(raw)
        if path.is_dir():
            yield from sorted(path.glob("*.xml"))
        elif path.is_file():
            yield path


def main():
    label, output, *paths = sys.argv[1:]
    total = failed = skipped = 0
    for report in report_files(paths):
        for case in ET.parse(report).getroot().iter("testcase"):
            total += 1
            if case.find("failure") is not None or case.find("error") is not None:
                failed += 1
            elif case.find("skipped") is not None:
                skipped += 1
    passed = total - failed - skipped

    if total == 0:
        message, color = "no results", "lightgrey"
    elif failed:
        message, color = f"{failed} failed, {passed} passed", "red"
    else:
        message, color = f"{passed} passed", "brightgreen"

    Path(output).write_text(json.dumps(
        {"schemaVersion": 1, "label": label, "message": message, "color": color}) + "\n")
    print(f"{label}: {message} ({total} test cases)")


if __name__ == "__main__":
    main()
