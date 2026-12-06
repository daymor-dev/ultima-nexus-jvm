/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.starter.spring.testbase;

import java.util.Map;
import java.util.TreeMap;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the number of run-time skips in the generated suites at the documented number.
 *
 * <p>
 * A generated test is skipped at run time only for a fact the running application alone can answer. Every
 * such assumption is listed here with the class that makes it, and the same list is in the test-generation
 * guide under "What stays a run-time condition". A new {@code Assumptions} call, a {@code @Disabled}, or a
 * condition annotation in any suite of the test-base layer fails this test, so no unexplained skip can return:
 * a fact the generator can know belongs in the selection of the suites (a suite mixed in only when the fact
 * holds), and one that is added here needs its reason documented first.
 * </p>
 *
 * {@snippet :
 *
 * // A hand-authored skip in a framework suite fails the build:
 * //     Assumptions.assumeTrue(entityHasStore(), "no store");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RuntimeAssumptionGuardTest {

    /** The root of every framework functional, integration and performance suite. */
    private static final String TEST_BASE_PACKAGE = "dev.daymor.ultimanexus.jvm.test";

    /** JUnit's assumptions: a failed one reports the test as skipped. */
    private static final String ASSUMPTIONS = "org.junit.jupiter.api.Assumptions";

    /** The package of JUnit's declarative conditions. */
    private static final String CONDITION_PACKAGE = "org.junit.jupiter.api.condition";

    /** JUnit's unconditional skip. */
    private static final String DISABLED = "org.junit.jupiter.api.Disabled";

    /** The exception an assumption throws, which a suite must not throw by hand. */
    private static final String TEST_ABORTED = "org.opentest4j.TestAbortedException";

    /**
     * The run-time probes of the actuator endpoints: whether {@code /actuator/health}, {@code /actuator/info} and
     * {@code /actuator/cachestats} are exposed is the application's {@code management.endpoints.web.exposure}
     * configuration, which the generator cannot read, and a cache-statistics response that is not JSON means the
     * request fell through to a front-end catch-all. The value is the number of assumption calls in the class.
     */
    private static final Map<String, Integer> DOCUMENTED = Map.of("FTActuatorHealthTest", 1, "FTActuatorInfoTest", 1,
        "FTCacheStatisticsActuatorTest", 2);

    private static JavaClasses testBase() {

        return new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(TEST_BASE_PACKAGE);
    }

    @Test
    @DisplayName("Should assume only the documented run-time probes, the documented number of times")
    void shouldAssumeOnlyTheDocumentedRuntimeProbes() {

        final Map<String, Integer> assumed = new TreeMap<>();

        for (final JavaClass javaClass: testBase()) {

            final long calls = javaClass.getMethodCallsFromSelf()
                .stream()
                .filter(call -> ASSUMPTIONS.equals(call.getTargetOwner().getName()))
                .count();

            if (calls > 0) {

                assumed.put(javaClass.getSimpleName(), Math.toIntExact(calls));
            }
        }
        assertThat(assumed).containsExactlyInAnyOrderEntriesOf(DOCUMENTED);
    }

    @Test
    @DisplayName("Should declare no unconditional skip or declarative condition on any suite")
    void shouldDeclareNoConditionalExecution() {

        final JavaClasses suites = testBase();

        assertThat(suites).isNotEmpty();
        assertThat(suites).noneSatisfy(javaClass -> assertThat(javaClass.getAnnotations()).extracting(
            annotation -> annotation.getRawType().getName()).anyMatch(DISABLED::equals));
        assertThat(suites).noneSatisfy(javaClass -> assertThat(javaClass.getAnnotations()).extracting(
            annotation -> annotation.getRawType().getPackageName()).anyMatch(CONDITION_PACKAGE::equals));
        assertThat(suites).noneSatisfy(javaClass -> assertThat(javaClass.getMethods()
            .stream()
            .flatMap(method -> method.getAnnotations().stream())
            .map(annotation -> annotation.getRawType().getName())
            .toList()).anyMatch(DISABLED::equals));
    }

    @Test
    @DisplayName("Should throw the abort exception of no suite by hand")
    void shouldThrowNoAbortExceptionByHand() {

        final JavaClasses suites = testBase();

        assertThat(suites).noneSatisfy(javaClass -> assertThat(javaClass.getDirectDependenciesFromSelf()).extracting(
            dependency -> dependency.getTargetClass().getName()).anyMatch(TEST_ABORTED::equals));
    }
}
