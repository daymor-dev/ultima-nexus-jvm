#!/usr/bin/env python3
"""Lists the Gradle projects a change affects, so a verification runs those and nothing else.

Usage:
  scripts/affected.py                      # changes since the latest verified/* tag (else HEAD), incl. uncommitted
  scripts/affected.py --base main          # changes since a ref
  scripts/affected.py --staged             # staged changes only (the pre-commit gate)
  scripts/affected.py --task test          # print ':p:test …' for the affected projects, ready for gradle-run.sh
  scripts/affected.py --task qualityCheck --direct   # only the changed projects, not their dependents

How "affected" is decided:
  - A file belongs to the nearest directory holding a build.gradle.kts; that directory's name is the project.
  - A framework project affects every project that references it through `projects.<name>` (transitively).
  - Examples consume the framework from ~/.m2 through bundle plugins that inject modules by rule, so an
    exact per-example closure is not knowable from the build scripts. A change reaching a processor,
    starter, bundle or configuration module changes generated code or wiring for every example, so it
    affects all of them; otherwise an example is affected by its own files and by the modules it names.
    Framework code reaches the examples only after `publishToMavenLocal`, which the output reminds of.
  - Documentation and .claude/ changes affect no project.
  - A Kotlin Multiplatform, Android or java-platform (BOM) project has none of the Java lifecycle tasks (qualityCheck, test, …): --task skips it
    and says so on stderr, rather than printing a task Gradle would refuse to select.
  - The format and lint tasks exist only for a project with main sources (src/main, or src/commonMain and the like): --task skips the others. spotless
    is skipped for an Android application; checkstyle, pmd and spotbugs for every Kotlin Multiplatform, Android and BOM project.
"""
import argparse
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IGNORED_PREFIXES = ("docs/", ".claude/", ".github/", ".idea/", ".vscode/")
PROJECT_REFERENCE = re.compile(r"projects\.([A-Za-z0-9]+)")
COORDINATE = re.compile(r"\"dev\.daymor\.ultimanexus\.jvm:([a-z0-9-]+)")
REACHES_EVERY_EXAMPLE = ("processor-", "starter-", "bundle-", "configuration-")
# Kotlin Multiplatform and Android projects and the java-platform BOM: none applies the Java lifecycle (qualityCheck, test, …).
NON_JAVA_PLUGINS = ("feature.kotlin-multiplatform", "bundle.ultima-nexus-multiplatform", "feature.android-", "`java-platform`")
JAVA_LIFECYCLE_TASKS = ("qualityCheck", "qualityGate", "test", "integrationTest", "functionalTest")
FORMAT_TASKS = ("spotlessCheck", "spotlessApply")
JAVA_LINT_TASKS = ("checkstyleMain", "checkstyleTest", "pmdMain", "pmdTest", "spotbugsMain")
KOTLIN_MULTIPLATFORM_PLUGINS = ("feature.kotlin-multiplatform", "bundle.ultima-nexus-multiplatform")


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, check=False).stdout


def changed_files(options):
    if options.staged:
        return git("diff", "--cached", "--name-only").split()
    base = options.base
    if base is None:
        tags = git("tag", "--list", "verified/*", "--sort=-creatordate").split()
        base = tags[0] if tags else "HEAD"
    files = set(git("diff", "--name-only", base).split())
    files.update(git("ls-files", "--others", "--exclude-standard").split())
    return sorted(files)


def projects():
    """Maps every project name to its directory."""
    found = {}
    for directory, subdirs, files in os.walk(ROOT):
        subdirs[:] = [d for d in subdirs if d not in ("build", ".gradle", ".git", "node_modules", ".kotlin", ".claude")]
        if "build.gradle.kts" in files and directory != ROOT:
            found[os.path.basename(directory)] = os.path.relpath(directory, ROOT)
    return found


def kebab(camel):
    return re.sub(r"(?<!^)(?=[A-Z])", "-", camel).lower()


def owner_of(path, directories):
    best = None
    for name, directory in directories.items():
        if path.startswith(directory + "/") and (best is None or len(directory) > len(directories[best])):
            best = name
    return best


def has_main_sources(directory):
    source_root = os.path.join(ROOT, directory, "src")
    return os.path.isdir(source_root) and any(
        name == "main" or name.endswith("Main") for name in os.listdir(source_root))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base")
    parser.add_argument("--staged", action="store_true")
    parser.add_argument("--direct", action="store_true", help="changed projects only, no dependents")
    parser.add_argument("--task", help="print ':<project>:<task>' for each affected project")
    options = parser.parse_args()

    directories = projects()
    changed = set()
    for path in changed_files(options):
        if path.startswith(IGNORED_PREFIXES) or path.endswith((".md", ".adoc")):
            continue
        owner = owner_of(path, directories)
        if owner:
            changed.add(owner)

    dependents = {name: set() for name in directories}
    names_in_example = {}
    multiplatform = set()
    android_application = set()
    for name, directory in directories.items():
        with open(os.path.join(ROOT, directory, "build.gradle.kts"), encoding="utf-8") as script:
            text = script.read()
        if any(plugin in text for plugin in NON_JAVA_PLUGINS):
            multiplatform.add(name)
            if "feature.android-" in text and not any(plugin in text for plugin in KOTLIN_MULTIPLATFORM_PLUGINS):
                android_application.add(name)
        for reference in PROJECT_REFERENCE.findall(text):
            if kebab(reference) in dependents:
                dependents[kebab(reference)].add(name)
        if directory.startswith("example-project/"):
            names_in_example[name] = set(COORDINATE.findall(text))

    affected = set(changed)
    if not options.direct:
        pending = list(changed)
        while pending:
            for dependent in dependents.get(pending.pop(), ()):
                if dependent not in affected:
                    affected.add(dependent)
                    pending.append(dependent)
        framework = {p for p in affected if p not in names_in_example}
        every_example = any(p.startswith(REACHES_EVERY_EXAMPLE) for p in framework)
        for example, named in names_in_example.items():
            if every_example or named & framework:
                affected.add(example)

    ordered = sorted(affected, key=lambda p: (p in names_in_example, p))
    if options.task:
        lacking = set()
        if options.task in JAVA_LIFECYCLE_TASKS:
            lacking = {p for p in ordered if p in multiplatform}
        sourceless = set()
        if options.task in FORMAT_TASKS:
            sourceless = {p for p in ordered if p in android_application or not has_main_sources(directories[p])}
        elif options.task in JAVA_LINT_TASKS:
            sourceless = {p for p in ordered if p in multiplatform or not has_main_sources(directories[p])}
        if lacking:
            print(f"note: no {options.task} in the multiplatform and Android projects " + ", ".join(sorted(lacking)),
                  file=sys.stderr)
        if sourceless:
            print(f"note: no {options.task} in the Android application, BOM, Kotlin Multiplatform or sourceless projects " + ", ".join(sorted(sourceless)),
                  file=sys.stderr)
        lacking |= sourceless
        print(" ".join(f":{p}:{options.task}" for p in ordered if p not in lacking))
    else:
        for project in ordered:
            print(project)
    framework_changed = any(p not in names_in_example for p in changed)
    if framework_changed and any(p in names_in_example for p in affected):
        print("note: examples read the framework from ~/.m2 — publishToMavenLocal before testing them",
              file=sys.stderr)


if __name__ == "__main__":
    main()
