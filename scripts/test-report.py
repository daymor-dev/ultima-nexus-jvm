#!/usr/bin/env python3
"""Summarises JUnit XML results: totals, then failures grouped by their first message line.

Usage:
  scripts/test-report.py                          # every build/test-results/** under the repository
  scripts/test-report.py <module-or-results-dir>  # one module (its build/test-results) or one results dir
  scripts/test-report.py --newer-than <file>      # only results written after <file> (one run's output)

Grouping by message is the point: a context that fails to start fails every test in its class the same
way, and one group with its first Caused-by line names the defect where a flat list of hundreds does not.
"""
import argparse
import collections
import glob
import os
import re
import xml.etree.ElementTree as ElementTree

CAUSE = re.compile(r"Caused by: ([\w.$]+(?:Exception|Error)[^\n]{0,180})")


# A context-cache failure repeats one root cause per class with a different object hash and test class
# in its message; without collapsing those, one broken context reads as dozens of distinct failures.
VOLATILE = re.compile(r"@[0-9a-f]{6,}|\[(?:Web)?MergedContextConfiguration.*|testClass = [\w.$]+")


def normalized(message):
    return VOLATILE.sub("", message).strip()[:200]


def result_files(roots, newer_than):
    files = []
    for root in roots:
        pattern = os.path.join(root, "**", "build", "test-results", "**", "*.xml")
        if "test-results" in os.path.normpath(root).split(os.sep) or root.endswith(".xml"):
            pattern = os.path.join(root, "**", "*.xml")
        files.extend(glob.glob(pattern, recursive=True))
    if newer_than:
        threshold = os.path.getmtime(newer_than)
        files = [f for f in files if os.path.getmtime(f) >= threshold]
    return sorted(set(files))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("roots", nargs="*", default=["."])
    parser.add_argument("--newer-than")
    parser.add_argument("--limit", type=int, default=12)
    options = parser.parse_args()

    totals = collections.Counter()
    groups = collections.OrderedDict()
    for path in result_files(options.roots, options.newer_than):
        try:
            suite = ElementTree.parse(path).getroot()
        except ElementTree.ParseError:
            continue
        module = path.split("/build/test-results/")[0].rsplit("/", 1)[-1]
        totals["tests"] += int(suite.get("tests", 0))
        totals["skipped"] += int(suite.get("skipped", 0))
        for case in suite.iter("testcase"):
            for failure in case.findall("failure") + case.findall("error"):
                totals["failed"] += 1
                message = (failure.get("message") or failure.get("type") or "").strip().splitlines()
                cause = CAUSE.findall(failure.text or "")
                key = normalized(cause[-1] if cause else message[0] if message else "(no message)")
                group = groups.setdefault(key, {"count": 0, "first": None, "cause": ""})
                group["count"] += 1
                group["first"] = group["first"] or f"{module} {case.get('classname', '').rsplit('.', 1)[-1]}" \
                                                   f" > {case.get('name')}"

    print(f"tests {totals['tests']}  failed {totals['failed']}  skipped {totals['skipped']}")
    for key, group in list(groups.items())[:options.limit]:
        print(f"  {group['count']:>4} × {key}")
        print(f"         e.g. {group['first']}")
    if len(groups) > options.limit:
        print(f"  … {len(groups) - options.limit} more distinct failures")


if __name__ == "__main__":
    main()
