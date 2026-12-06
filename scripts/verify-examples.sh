#!/usr/bin/env bash
# Runs one test task of many example projects in ONE Gradle invocation and prints a line per example.
#
# Usage:
#   scripts/verify-examples.sh [--from-source] [--task <task>] (--all | <example>…)
#
#   scripts/verify-examples.sh --all                              # every example's functionalTest
#   scripts/verify-examples.sh reactive http-client-reactive      # short names work (example-spring- is implied)
#   scripts/verify-examples.sh --task qualityGate customized      # any task, not only test tiers
#   scripts/verify-examples.sh --from-source --all                # against the framework on disk, no publish
#
# Why one invocation: the configuration cache is keyed by the requested tasks, so running the examples one
# invocation each re-configures all ~180 projects (~40 s) per example. Here the build is configured once, each
# test task still stops at its own first failure (gradle-run.sh --each), and the build-wide
# test.contextBootingConcurrency property keeps at most that many test JVMs alive at once.
#
# --from-source adds -Pexamples.frameworkFromSource=true: examples resolve the framework's coordinates to this
# build's projects, so a framework change needs no publishToMavenLocal while iterating. Run once WITHOUT it
# (after publishToMavenLocal) before committing: only the published artifacts prove the POMs.
set -uo pipefail

cd "$(dirname "$0")/.." || exit 1

task="functionalTest"
from_source=0
all=0
names=()
while [ "$#" -gt 0 ]; do
    case "$1" in
        --task) task="$2"; shift ;;
        --from-source) from_source=1 ;;
        --all) all=1 ;;
        *) names+=("$1") ;;
    esac
    shift
done

# --all keeps only the examples that have the tier the task belongs to (functionalTest, compileFunctionalTestJava…).
has_suite() {
    local dir="$1" suite
    case "$task" in
        *[Ff]unctionalTest*) suite="functionalTest" ;;
        *[Ii]ntegrationTest*) suite="integrationTest" ;;
        *) return 0 ;;
    esac
    [ -d "$dir/src/$suite" ] || grep -q 'generated.tests' "$dir/build.gradle.kts"
}

declare -A dir_of=()
while IFS= read -r dir; do
    dir_of["$(basename "$dir")"]="$dir"
done < <(find example-project -name build.gradle.kts -not -path '*/build/*' -printf '%h\n' | sort)

if [ "$all" -eq 1 ]; then
    names=()
    for name in $(printf '%s\n' "${!dir_of[@]}" | sort); do
        has_suite "${dir_of[$name]}" && names+=("$name")
    done
fi
[ "${#names[@]}" -gt 0 ] || { echo "usage: $0 [--from-source] [--task <task>] (--all | <example>…)" >&2; exit 2; }

projects=()
tasks=()
for name in "${names[@]}"; do
    [[ "$name" == example-* ]] || name="example-spring-$name"
    [ -n "${dir_of[$name]:-}" ] || { echo "unknown example: $name" >&2; exit 2; }
    projects+=("$name")
    tasks+=(":$name:$task")
done
[ "$from_source" -eq 1 ] && tasks+=("-Pexamples.frameworkFromSource=true")

marker="$(mktemp)"
start=$SECONDS
scripts/gradle-run.sh --each "${tasks[@]}" | tee "$marker.out"
status=${PIPESTATUS[0]}
if [ "$status" -eq 3 ]; then
    rm -f "$marker" "$marker.out"
    exit 3
fi
log="$(grep -oE 'log: [^)]+' "$marker.out" | head -1 | cut -c6-)"

summary="build/run-logs/examples-$(date +%Y%m%d-%H%M%S).txt"
{
    echo "examples: ${#projects[@]}  task: $task  from-source: $from_source  wall: $((SECONDS - start))s"
    for name in "${projects[@]}"; do
        results="${dir_of[$name]}/build/test-results/$task"
        counts="$(python3 - "$results" "$marker" <<'PY'
import glob, os, sys, xml.etree.ElementTree as ET
results, marker = sys.argv[1], os.path.getmtime(sys.argv[2])
tests = failed = skipped = 0
seconds = 0.0
for path in glob.glob(os.path.join(results, "*.xml")):
    if os.path.getmtime(path) < marker:
        continue
    suite = ET.parse(path).getroot()
    tests += int(suite.get("tests", 0))
    failed += int(suite.get("failures", 0)) + int(suite.get("errors", 0))
    skipped += int(suite.get("skipped", 0))
    seconds += float(suite.get("time", 0))
print(f"{tests} tests, {failed} failed, {skipped} skipped, {seconds:.0f}s in tests" if tests else "")
PY
)"
        if grep -q "^> Task :$name:$task FAILED" "$log"; then
            echo "FAILED   $name  $counts"
        elif grep -qE "^> Task :$name:$task( (UP-TO-DATE|FROM-CACHE|SKIPPED|NO-SOURCE))?$" "$log"; then
            outcome="$(grep -oE "^> Task :$name:$task( (UP-TO-DATE|FROM-CACHE|SKIPPED|NO-SOURCE))?$" "$log" | tail -1)"
            case "$outcome" in
                *FROM-CACHE|*UP-TO-DATE) echo "CACHED   $name" ;;
                *SKIPPED|*NO-SOURCE) echo "NO TESTS $name" ;;
                *) echo "OK       $name  $counts" ;;
            esac
        else
            echo "NOT RUN  $name  (an upstream task failed)"
        fi
    done
} | tee "$summary"
rm -f "$marker" "$marker.out"
echo "summary: $summary"
exit "$status"
