#!/usr/bin/env bash
# Fast commit gate: formatting, Checkstyle and PMD on the main and test sources of the Gradle projects owning
# the staged files, in one invocation per group. The slow analyses (SpotBugs, Javadoc, dependency advice, the
# integration/functional/performance source sets) are what `./gradlew :<module>:qualityGate` runs while
# working and what a full verification run executes: they cost tens of seconds per project, so on every commit
# they only delay the work. A commit that touches no project (docs, .claude) returns immediately.
# The framework projects go in one build: the lint tasks do not use the dependency analysis that exhausted
# a single daemon's heap on the WSL host (measured 2026-09-29, ~50 projects). Examples, whose classpaths
# are far larger, go two projects at a time.
set -u
cd "$(git rev-parse --show-toplevel)" || exit 1
lint_tasks=(spotlessCheck checkstyleMain checkstyleTest pmdMain pmdTest)

framework=()
examples=()
for lint in "${lint_tasks[@]}"; do
    for task in $(python3 scripts/affected.py --staged --direct --task "$lint"); do
        case "$task" in
            :example-*) examples+=("$task") ;;
            *) framework+=("$task") ;;
        esac
    done
done
if [ "${#framework[@]}" -gt 0 ]; then
    scripts/gradle-run.sh "${framework[@]}" || exit 1
fi

gate_examples() {
    local batch=()
    for project in "$@"; do
        for lint in "${lint_tasks[@]}"; do batch+=(":$project:$lint"); done
    done
    scripts/gradle-run.sh "${batch[@]}" || exit 1
}

mapfile -t example_projects < <(printf '%s\n' "${examples[@]}" | cut -d: -f2 | sort -u | sed '/^$/d')
for ((i = 0; i < ${#example_projects[@]}; i += 2)); do
    gate_examples "${example_projects[@]:i:2}"
done
exit 0
