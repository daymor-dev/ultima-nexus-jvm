#!/usr/bin/env python3
"""Finds this repository's Gradle worker JVMs and explains what a stuck one is waiting on.

Usage:
  scripts/gradle-workers.py list                 # one line per live worker: PID, project directory, name
  scripts/gradle-workers.py dump <pid> <file>    # thread dump to <file>; prints the threads that keep it alive
  scripts/gradle-workers.py clients              # one line per running Gradle client (`./gradlew`), any repository
  scripts/gradle-workers.py in <directory>       # PIDs of the JVMs running in <directory> (a bootRun application)

A worker is recognised by its own argument vector, read from /proc/<pid>/cmdline: a java executable
whose arguments include Gradle's worker main class, running in a directory of this repository. Matching
whole arguments of java processes never matches the shell that runs this script, as a `pgrep -f` or
`ps | grep` pattern can, and never matches another repository's build.

A JVM stays alive while any non-daemon thread runs, and it cannot finish exiting while a shutdown hook
blocks, so the dump summary lists exactly those threads: the test thread's top frames, every non-daemon
thread, and every shutdown-hook thread.
"""
import os
import re
import subprocess
import sys

WORKER_MAIN = "worker.org.gradle.process.internal.worker.GradleWorkerMain"
REPOSITORY = os.path.realpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
THREAD_HEADER = re.compile(r'^"(?P<name>[^"]*)" (?P<attributes>.*)$')
TOP_FRAMES = 12
TEST_THREADS = ("Test worker", "main")


def arguments_of(pid):
    try:
        with open(f"/proc/{pid}/cmdline", "rb") as source:
            return [argument.decode(errors="replace") for argument in source.read().split(b"\0") if argument]
    except OSError:
        return []


def names_worker_main(arguments):
    for argument in arguments[1:]:
        if argument == WORKER_MAIN:
            return True
        if argument.startswith("@"):
            try:
                with open(argument[1:], encoding="utf-8", errors="replace") as options:
                    if WORKER_MAIN in options.read():
                        return True
            except OSError:
                continue
    return False


def directory_of(pid):
    try:
        return os.path.realpath(os.readlink(f"/proc/{pid}/cwd"))
    except OSError:
        return ""


def workers():
    found = []
    for entry in os.listdir("/proc"):
        if not entry.isdigit():
            continue
        arguments = arguments_of(entry)
        if not arguments or os.path.basename(arguments[0]) != "java" or not names_worker_main(arguments):
            continue
        directory = directory_of(entry)
        if directory == REPOSITORY or directory.startswith(REPOSITORY + os.sep):
            name = arguments[-1] if not arguments[-1].startswith(("@", "-", WORKER_MAIN)) else "Gradle worker"
            found.append((int(entry), os.path.relpath(directory, REPOSITORY), name))
    return sorted(found)


def java_processes():
    for entry in os.listdir("/proc"):
        if entry.isdigit():
            arguments = arguments_of(entry)
            if arguments and os.path.basename(arguments[0]) == "java":
                yield int(entry), arguments


def clients():
    return sorted((pid, " ".join(arguments)[:160]) for pid, arguments in java_processes()
                  if any(argument.endswith("gradle-wrapper.jar") for argument in arguments))


def running_in(directory):
    target = os.path.realpath(directory)
    return sorted(pid for pid, _ in java_processes() if directory_of(pid) == target)


def java_tool(pid, tool):
    executable = arguments_of(pid)[0] if arguments_of(pid) else "java"
    candidate = os.path.join(os.path.dirname(executable), tool)
    return candidate if os.path.exists(candidate) else tool


def threads(dump):
    blocks, current = [], None
    for line in dump.splitlines():
        header = THREAD_HEADER.match(line)
        if header:
            current = {"name": header["name"], "daemon": " daemon " in f" {header['attributes']} ", "frames": []}
            blocks.append(current)
        elif current is not None and line.strip().startswith("at "):
            current["frames"].append(line.strip())
        elif not line.strip():
            current = None
    return blocks


def dump(pid, target):
    result = subprocess.run([java_tool(pid, "jstack"), "-l", str(pid)], capture_output=True, text=True,
                            timeout=60, check=False)
    with open(target, "w", encoding="utf-8") as output:
        output.write(result.stdout or result.stderr)
    if result.returncode != 0:
        print(f"    jstack failed ({result.returncode}): {result.stderr.strip()[:200]}")
        return
    for thread in threads(result.stdout):
        interesting = (thread["name"] in TEST_THREADS or not thread["daemon"]
                       or "ShutdownHook" in thread["name"] or thread["name"].startswith("Thread-"))
        if not interesting or not thread["frames"]:
            continue
        kind = "daemon" if thread["daemon"] else "NON-DAEMON"
        print(f"    [{kind}] {thread['name']}")
        for frame in thread["frames"][:TOP_FRAMES]:
            print(f"        {frame}")
    print(f"    full dump: {target}")


def main(arguments):
    if arguments[:1] == ["list"]:
        for pid, directory, name in workers():
            print(f"{pid}\t{directory}\t{name}")
        return 0
    if arguments[:1] == ["clients"]:
        for pid, command in clients():
            print(f"{pid}\t{command}")
        return 0
    if len(arguments) == 2 and arguments[0] == "in":
        for pid in running_in(arguments[1]):
            print(pid)
        return 0
    if len(arguments) == 3 and arguments[0] == "dump":
        dump(int(arguments[1]), arguments[2])
        return 0
    print(__doc__.strip().split("\n\n")[1], file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
