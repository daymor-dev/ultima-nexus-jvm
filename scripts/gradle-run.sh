#!/usr/bin/env bash
# Runs one Gradle invocation the fast way on this host and prints only what a person acts on.
#
# Usage:
#   scripts/gradle-run.sh [--keep-going | --each] [--max-workers N] [--idle-minutes N] <gradle tasks and options…>
#
#   scripts/gradle-run.sh :processor-java-spring:test
#   scripts/gradle-run.sh :example-spring-reactive:functionalTest --tests '*VoucherFT'
#   scripts/gradle-run.sh --keep-going :a:test :b:test      # collect every failure instead
#   scripts/gradle-run.sh --each :a:functionalTest :b:functionalTest   # every task, each failing fast
#
# What it does, and why:
#   - Refuses to start while another Gradle build of this repository runs: two builds on this WSL host
#     starve each other, and a second one corrupts the first one's outputs. With DW_BUILDQ=1 (set by a build queue)
#     the check is skipped: the queue already decides which jobs may run together and never admits two in
#     the same directory.
#   - Fails fast by default: every test task gets --fail-fast and no --continue, so the first failing test
#     ends the run in seconds instead of after the whole suite. --keep-going restores --continue and full
#     suites, for a run whose purpose is the complete failure list. --each keeps --fail-fast inside every
#     test task but adds --continue, so one invocation runs many projects' suites to their first failure
#     each: the build is configured once (the configuration cache is keyed by the requested tasks, so
#     a separate invocation per project re-configures all ~180 projects, about 40 s each time).
#   - Streams a filtered event per line (task failures, the first lines of each failed test, compile and
#     lint errors, the verdict), so a caller watching stdout — a terminal or an agent's monitor — learns
#     about a failure the moment Gradle reports it. The full log is kept under build/run-logs/.
#   - Ends a build that printed its verdict but never exited (gradle/gradle#25538: after a worker OOM,
#     Gradle can wait for workers that are gone); remove when that issue is fixed.
#   - Stops a test worker that holds a build hostage: when the log has been silent for --idle-minutes
#     (default 15, or GRADLE_RUN_IDLE_MINUTES), it names every live worker JVM of this repository, writes
#     its thread dump next to the log and prints the threads keeping it alive (scripts/gradle-workers.py),
#     then stops that worker by its PID — TERM, then KILL when a shutdown hook blocks. Gradle then fails
#     the test task that owned it, instead of the build waiting for ever on a request nobody answers or a
#     JVM that cannot exit.
#   - Summarises the failed tests from the JUnit XML at the end (scripts/test-report.py).
set -uo pipefail

cd "$(dirname "$0")/.." || exit 1

keep_going=0
each=0
max_workers="${GRADLE_RUN_MAX_WORKERS:-}"
idle_minutes="${GRADLE_RUN_IDLE_MINUTES:-15}"
args=()
while [ "$#" -gt 0 ]; do
    case "$1" in
        --keep-going) keep_going=1 ;;
        --each) each=1 ;;
        --max-workers) max_workers="$2"; shift ;;
        --idle-minutes) idle_minutes="$2"; shift ;;
        *) args+=("$1") ;;
    esac
    shift
done
[ "${#args[@]}" -gt 0 ] || {
    echo "usage: $0 [--keep-going | --each] [--max-workers N] [--idle-minutes N] <tasks…>" >&2
    exit 2
}
[[ "$idle_minutes" =~ ^[1-9][0-9]*$ ]] || { echo "--idle-minutes needs a whole number of minutes" >&2; exit 2; }

export JAVA_HOME="${JAVA_HOME:-$HOME/.jdks/graalvm-current}"

busy=""
if [ "${DW_BUILDQ:-}" != "1" ]; then
    busy="$(python3 scripts/gradle-workers.py clients)"
fi
if [ -n "$busy" ]; then
    echo "BUSY: another Gradle build is running — wait for it or stop it first:"
    echo "$busy" | cut -c1-160
    exit 3
fi

available_kb="$(awk '/MemAvailable/ {print $2}' /proc/meminfo)"
if [ "$available_kb" -lt 2500000 ]; then
    echo "LOW MEMORY: $((available_kb / 1024)) MB available — stopping idle daemons first"
    ./gradlew --stop -q >/dev/null 2>&1
fi

gradle_args=()
for arg in "${args[@]}"; do
    gradle_args+=("$arg")
    if [ "$keep_going" -eq 0 ] && [[ "$arg" =~ ^(:.*:)?(test|integrationTest|functionalTest)$ ]]; then
        gradle_args+=("--fail-fast")
    fi
done
{ [ "$keep_going" -eq 1 ] || [ "$each" -eq 1 ]; } && gradle_args+=("--continue")

# Gradle writes a configuration-cache report (~44 MB here: it lists every project's inputs) for each new
# cache entry and never deletes one — 740 of them had filled 32 GB. Only the latest few are ever read.
ls -1dt build/reports/configuration-cache/*/ 2>/dev/null | tail -n +4 | xargs -r rm -rf
ls -1t build/run-logs/*.log 2>/dev/null | tail -n +51 | xargs -r rm -f

log_dir="build/run-logs"
mkdir -p "$log_dir"
log="$log_dir/$(date +%Y%m%d-%H%M%S).log"
marker="$(mktemp)"
# Without --max-workers the build keeps org.gradle.workers.max from gradle.properties, the one value sized
# from this host's memory; a default here would silently override it.
[ -n "$max_workers" ] && gradle_args+=("--max-workers=$max_workers")
echo "RUN: ./gradlew ${gradle_args[*]}  (log: $log)"

./gradlew "${gradle_args[@]}" --console=plain >"$log" 2>&1 &
gradle_pid=$!

# One event per actionable line; the two lines after a failed test carry its exception.
tail -n +1 -F --pid="$gradle_pid" "$log" 2>/dev/null | awk '
    / FAILED$/ && !/^> Task/ { print "TEST FAILED: " $0; after = 2; fflush(); next }
    after > 0 { print "    " $0; after--; fflush(); next }
    /^> Task .* FAILED$/ { print $0; fflush(); next }
    /^e: |: error: |\[ant:checkstyle\] \[(WARN|ERROR)\]/ { print $0; fflush(); next }
    /^[0-9]+ tests completed/ { print $0; fflush(); next }
    /^BUILD (SUCCESSFUL|FAILED) in/ { print $0; fflush(); next }
' &
filter_pid=$!

# Stops each live worker JVM of this repository by PID, after saving what it was doing.
stop_idle_workers() {
    local found=0 pid directory name dump
    while IFS=$'\t' read -r pid directory name; do
        [ -n "$pid" ] || continue
        found=1
        dump="${log%.log}-worker-$pid.jstack.txt"
        echo "IDLE WORKER: PID $pid ($name) in $directory"
        python3 scripts/gradle-workers.py dump "$pid" "$dump"
        kill -TERM "$pid" 2>/dev/null
        for _ in 1 2 3 4 5 6 7 8 9 10; do
            kill -0 "$pid" 2>/dev/null || break
            sleep 1
        done
        if kill -0 "$pid" 2>/dev/null; then
            echo "    still alive 10 s after TERM (a shutdown hook blocks) — KILL"
            kill -KILL "$pid" 2>/dev/null
        fi
    done < <(python3 scripts/gradle-workers.py list)
    [ "$found" -eq 1 ] || echo "    no test worker of this repository is alive — the silent step is Gradle's own"
}

idle_limit=$((idle_minutes * 60))
verdict_seen_at=0
while kill -0 "$gradle_pid" 2>/dev/null; do
    if [ "$verdict_seen_at" -eq 0 ] && [ $(($(date +%s) - $(stat -c %Y "$log"))) -gt "$idle_limit" ]; then
        echo "IDLE: no output for $idle_minutes min — looking for a stuck test worker"
        stop_idle_workers
        touch "$log"
    fi
    if [ "$verdict_seen_at" -eq 0 ] && grep -qE '^BUILD (SUCCESSFUL|FAILED) in' "$log"; then
        verdict_seen_at=$SECONDS
    fi
    if [ "$verdict_seen_at" -gt 0 ] && [ $((SECONDS - verdict_seen_at)) -gt 60 ]; then
        echo "HUNG after its verdict (gradle#25538) — stopping the daemon"
        ./gradlew --stop -q >/dev/null 2>&1
        kill "$gradle_pid" 2>/dev/null
        break
    fi
    sleep 1
done
wait "$gradle_pid" 2>/dev/null
status=$?
sleep 1
kill "$filter_pid" 2>/dev/null
wait "$filter_pid" 2>/dev/null

if ! grep -q '^BUILD SUCCESSFUL in' "$log"; then
    grep -A4 'What went wrong' "$log" | grep -v '^--$' | head -20
    python3 scripts/lint-report.py $(grep -oE 'file://[^ ]+/(pmd|spotbugs)/[a-zA-Z]+\.html' "$log" | sed 's#^file://##' | sort -u)
    python3 scripts/test-report.py --newer-than "$marker" 2>/dev/null
    status=1
fi
rm -f "$marker"
exit "$status"
