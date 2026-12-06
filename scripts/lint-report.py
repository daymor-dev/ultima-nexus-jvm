#!/usr/bin/env python3
"""Prints the violations inside PMD and SpotBugs HTML reports, one line each.

Usage: scripts/lint-report.py <report.html>…    (gradle-run.sh passes the reports a failed run names)

Both tools fail a build naming only an HTML report; reading the violation there is the next step every
time, so this does it: `File.java:line  message` for PMD, `BUG_TYPE  class.method  file:line` for SpotBugs.
"""
import html
import re
import sys

TAG = re.compile(r"<[^>]+>")


def text(fragment):
    return html.unescape(TAG.sub(" ", fragment)).split()


def pmd(page):
    for row in re.findall(r"<tr[^>]*>(.*?)</tr>", page, re.S):
        cells = [" ".join(text(cell)) for cell in re.findall(r"<td[^>]*>(.*?)</td>", row, re.S)]
        if len(cells) >= 4 and cells[1].endswith(".java"):
            print(f"  PMD {cells[1].rsplit('/', 1)[-1]}:{cells[2]}  {cells[3][:200]}")


def spotbugs(page):
    flat = " ".join(text(page))
    for bug, where in re.findall(r"Bug type ([A-Z0-9_]+) .*? In class (.*?)(?= Bug type |$)", flat):
        location = re.search(r"At (\w+\.java):\[line (\d+)\]", where)
        at = f"{location.group(1)}:{location.group(2)}" if location else ""
        print(f"  SPOTBUGS {bug}  {where.split(' In method ')[-1].split(' ')[0]}  {at}")


for path in sys.argv[1:]:
    try:
        with open(path, encoding="utf-8", errors="replace") as report:
            page = report.read()
    except OSError:
        continue
    (spotbugs if "/spotbugs/" in path else pmd)(page)
