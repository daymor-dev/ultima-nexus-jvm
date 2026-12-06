#!/usr/bin/env bash
# Gradle Isolated Projects check of this build (docs: "Isolated Projects" page).
#
#   scripts/isolated-projects.sh scoped   help, exportQualityTools and a qualityGate of one library module and
#                                         one example, with the flag, on the projects that no upstream defect blocks
#   scripts/isolated-projects.sh guard    the two upstream defects that block the other projects must still
#                                         reproduce; fails the day one is fixed, which is the signal to drop its exclusion
#
# Two third-party defects keep the whole build from configuring under the flag:
#   - Spring Boot's BootJar reads Project.group of every project (spring-boot#43755, gradle#31973); the Vaadin
#     Gradle plugin creates the task eagerly, so every example that applies Vaadin fails at configuration.
#   - the Kotlin Gradle plugin applies its Wasm Node.js root plugin through rootProject (KT-80311, KT-89478,
#     KT-89517), so every kmp module fails at configuration.
# Run it as the only Gradle build on the host.
set -u
cd "$(dirname "$0")/.."

FLAG="-Dorg.gradle.unsafe.isolated-projects=true"
BASE_EXCLUSIONS="*-gradle-plugins,build,spotless-clean"
KEPT_EXAMPLE="example-spring-kotlin"
EXAMPLES="$(find example-project -name build.gradle.kts -printf '%h\n' | xargs -n1 basename | grep -vx "$KEPT_EXAMPLE" | paste -sd,)"

run() { ./gradlew --max-workers=1 "$@" $FLAG; }

case "${1:-}" in
  scoped)
    exclusions="$BASE_EXCLUSIONS,kmp,$EXAMPLES"
    # exportQualityTools and the compile tasks of a gate share outputs, so they run as separate invocations.
    run :help :exportQualityTools "-PprojectStructureExclusions=$exclusions" || exit 1
    run :annotation-jvm:qualityGate ":$KEPT_EXAMPLE:qualityGate" "-PprojectStructureExclusions=$exclusions" || exit 1
    ;;
  guard)
    fixed=0
    if run :help "-PprojectStructureExclusions=$BASE_EXCLUSIONS,kmp" > /tmp/isolated-projects-boot.log 2>&1; then
      echo "Upstream fixed: the Vaadin/BootJar projects configure under Isolated Projects. Stop excluding the examples."; fixed=1
    elif ! grep -q "Could not create task of type 'BootJar'" /tmp/isolated-projects-boot.log; then
      echo "Unexpected failure, not the known BootJar defect; see /tmp/isolated-projects-boot.log"; fixed=1
    fi
    if run :help "-PprojectStructureExclusions=$BASE_EXCLUSIONS,$EXAMPLES,$KEPT_EXAMPLE" > /tmp/isolated-projects-wasm.log 2>&1; then
      echo "Upstream fixed: the Kotlin multiplatform projects configure under Isolated Projects. Stop excluding kmp."; fixed=1
    elif ! grep -q "WasmNpmResolverPlugin" /tmp/isolated-projects-wasm.log; then
      echo "Unexpected failure, not the known Kotlin Wasm defect; see /tmp/isolated-projects-wasm.log"; fixed=1
    fi
    exit $fixed
    ;;
  *)
    sed -n '2,16p' "$0"; exit 2 ;;
esac
