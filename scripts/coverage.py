#!/usr/bin/env python3
"""Summarize one project's coverage report and enforce its threshold.

Adapted from PhoneBox's tests/coverage.py. Reads the native report each toolchain
already writes and prints one line of line coverage; exits 1 when below threshold.

Supported inputs:
  cobertura  Cobertura XML (Vitest/pytest-cov/Coverlet)
  jacoco     JaCoCo XML (Gradle Android unit tests)
  lcov       LCOV info (Vitest / Node built-in --experimental-test-coverage)
  python     coverage.py JSON output
"""
import argparse
import json
import sys
import xml.etree.ElementTree as ET


def _ratio(covered, total):
    return 1.0 if total == 0 else covered / total


def cobertura(path):
    root = ET.parse(path).getroot()
    covered = total = 0
    per_file = {}
    for cls in root.iter("class"):
        lines = cls.findall("lines/line")
        if not lines:
            continue
        hit = sum(1 for line in lines if int(line.get("hits", "0")) > 0)
        name = cls.get("filename") or cls.get("name") or "?"
        entry = per_file.setdefault(name, [0, 0])
        entry[0] += hit
        entry[1] += len(lines)
        covered += hit
        total += len(lines)
    return covered, total, per_file


def _line_counts(cls):
    counters = [c for c in cls.findall("counter") if c.get("type") == "LINE"]
    if not counters:
        return None
    hit = sum(int(c.get("covered", "0")) for c in counters)
    miss = sum(int(c.get("missed", "0")) for c in counters)
    return hit, miss


def _class_name(pkg_name, raw_name):
    if "/" not in raw_name and pkg_name:
        return pkg_name + "/" + raw_name
    return raw_name


def _jacoco_classes(root):
    for pkg in root.findall("package"):
        pkg_name = pkg.get("name") or ""
        for cls in pkg.findall("class"):
            counts = _line_counts(cls)
            if counts is not None:
                yield _class_name(pkg_name, cls.get("name") or "?"), counts[0], counts[1]


def _root_line_counts(root):
    covered = total = 0
    for counter in root.findall("counter"):
        if counter.get("type") == "LINE":
            hit = int(counter.get("covered", "0"))
            covered += hit
            total += hit + int(counter.get("missed", "0"))
    return covered, total


def jacoco(path, exclude_prefixes=()):
    root = ET.parse(path).getroot()
    per_file = {}
    filtered_covered = filtered_total = 0
    for name, hit, miss in _jacoco_classes(root):
        per_file[name] = [hit, hit + miss]
        if exclude_prefixes and any(name.startswith(prefix) for prefix in exclude_prefixes):
            continue
        filtered_covered += hit
        filtered_total += hit + miss
    if exclude_prefixes:
        return filtered_covered, filtered_total, per_file
    covered, total = _root_line_counts(root)
    return covered, total, per_file


def lcov(path):
    covered = total = 0
    per_file = {}
    current = None
    with open(path, encoding="utf-8") as fh:
        for raw in fh:
            line = raw.strip()
            if line.startswith("SF:"):
                current = line[3:]
                per_file.setdefault(current, [0, 0])
            elif line.startswith("DA:") and current is not None:
                parts = line[3:].split(",")
                if len(parts) >= 2:
                    hits = int(parts[1])
                    per_file[current][1] += 1
                    total += 1
                    if hits > 0:
                        per_file[current][0] += 1
                        covered += 1
    return covered, total, per_file


def python_json(path):
    with open(path, encoding="utf-8") as fh:
        data = json.load(fh)
    covered = total = 0
    per_file = {}
    for name, files in data.get("files", {}).items():
        summary = files.get("summary", {})
        hit = int(summary.get("covered_lines", 0))
        all_lines = int(summary.get("num_statements", 0))
        per_file[name] = [hit, all_lines]
        covered += hit
        total += all_lines
    return covered, total, per_file


KINDS = {"cobertura": cobertura, "jacoco": jacoco, "lcov": lcov, "python": python_json}


def read_report(kind, path, exclude_prefixes):
    if kind == "jacoco":
        return jacoco(path, exclude_prefixes)
    if exclude_prefixes:
        raise ValueError("--exclude-class-prefix requires --kind jacoco")
    return KINDS[kind](path)


def _build_parser():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--kind", required=True, choices=sorted(KINDS))
    ap.add_argument("--file", required=True, help="native coverage report path")
    ap.add_argument("--threshold", type=float, required=True, help="minimum line coverage percent")
    ap.add_argument("--name", default="coverage", help="label in summary line")
    ap.add_argument("--worst", type=int, default=10, help="max uncovered files to print")
    ap.add_argument(
        "--exclude-class-prefix",
        action="append",
        default=[],
        metavar="PREFIX",
        help="JaCoCo only: exclude classes whose slash-separated name starts with PREFIX "
        "(repeatable; totals come from the remaining per-class counters)",
    )
    return ap


def _print_worst(per_file, worst):
    uncovered = [
        (name, hit, all_lines)
        for name, (hit, all_lines) in per_file.items()
        if all_lines > hit
    ]
    uncovered.sort(key=lambda row: row[2] - row[1], reverse=True)
    for name, hit, all_lines in uncovered[:worst]:
        print(f"    {name}: {all_lines - hit} uncovered lines ({hit}/{all_lines})")


def main(argv=None):
    args = _build_parser().parse_args(argv)

    try:
        covered, total, per_file = read_report(args.kind, args.file, args.exclude_class_prefix)
    except (OSError, ET.ParseError, ValueError, KeyError) as exc:
        print(f"FAIL {args.name}: cannot read {args.file}: {exc}")
        return 1
    if total == 0:
        print(f"FAIL {args.name}: {args.file} has no lines to measure (nothing ran?)")
        return 1

    pct = 100.0 * _ratio(covered, total)
    ok = pct + 1e-9 >= args.threshold
    print(f"{'PASS' if ok else 'FAIL'} {args.name}: {pct:.2f}% line coverage "
          f"({covered}/{total}) against {args.threshold:g}%")
    if not ok:
        _print_worst(per_file, args.worst)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
