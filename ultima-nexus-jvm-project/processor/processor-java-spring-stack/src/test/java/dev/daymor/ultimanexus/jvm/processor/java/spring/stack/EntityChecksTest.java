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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityChecks}, the one pipeline every front end runs: every registered check is either run
 * by a front end or excluded with a stated reason, the front ends that generate a stack exclude nothing, and every
 * check runs before the verdict.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityChecksTest {

    /** The store-only annotation, by simple name. */
    private static final String PERSIST_ONLY = "PersistOnly";

    /** The front ends that generate a server stack, which must run every check. */
    private static final Set<StackFrontEnd> STACK_FRONT_ENDS
        = EnumSet.of(StackFrontEnd.JAVA_STACK, StackFrontEnd.KOTLIN_STACK, StackFrontEnd.APPLICATION);

    @ParameterizedTest
    @EnumSource(StackFrontEnd.class)
    @DisplayName("Should run every registered check or name why not, on every front end")
    void shouldRunEveryCheckOrNameTheReasonWhenFrontEndIsAny(final StackFrontEnd frontEnd) {

        // Arrange
        final List<EntityCheck> run = EntityChecks.runBy(frontEnd);

        // Act and Assert
        for (final EntityCheck check: EntityCheck.values()) {

            if (run.contains(check)) {

                assertThat(frontEnd.exclusions()).as("%s runs %s", frontEnd, check).doesNotContainKey(check.scope());
            } else {

                assertThat(frontEnd.exclusions().get(check.scope())).as("why %s skips %s", frontEnd, check)
                    .isNotBlank();
            }
        }
    }

    @Test
    @DisplayName("Should run every registered check on every front end generating a stack")
    void shouldRunEveryCheckWhenFrontEndGeneratesTheStack() {

        // Arrange
        final List<EntityCheck> registered = Arrays.asList(EntityCheck.values());

        // Act and Assert
        for (final StackFrontEnd frontEnd: STACK_FRONT_ENDS) {

            assertThat(EntityChecks.runBy(frontEnd)).as(frontEnd.name()).containsExactlyElementsOf(registered);
            assertThat(frontEnd.exclusions()).as(frontEnd.name()).isEmpty();
        }
    }

    @Test
    @DisplayName("Should run only the declaration checks on the paths that generate no store and no stack")
    void shouldRunOnlyDeclarationChecksWhenFrontEndGeneratesNoStore() {

        // Act and Assert
        for (final StackFrontEnd frontEnd: EnumSet.of(StackFrontEnd.FRONTEND_ONLY, StackFrontEnd.ENTITY_SCHEMA)) {

            assertThat(EntityChecks.runBy(frontEnd)).as(frontEnd.name())
                .isNotEmpty()
                .allSatisfy(check -> assertThat(check.scope()).isEqualTo(CheckScope.DECLARATION));
        }
    }

    @Test
    @DisplayName("Should skip only the stack checks in the migrations-only compile")
    void shouldSkipOnlyStackChecksWhenFrontEndIsTheSchemaPass() {

        // Act
        final List<EntityCheck> run = EntityChecks.runBy(StackFrontEnd.STACK_SCHEMA_PASS);

        // Assert
        assertThat(StackFrontEnd.STACK_SCHEMA_PASS.exclusions()).containsOnlyKeys(CheckScope.STACK);
        assertThat(run).noneSatisfy(check -> assertThat(check.scope()).isEqualTo(CheckScope.STACK))
            .anySatisfy(check -> assertThat(check.scope()).isEqualTo(CheckScope.STORE));
    }

    @Test
    @DisplayName("Should report every refusal of one declaration before taking the verdict")
    void shouldReportEveryRefusalWhenSeveralChecksFail() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher()
            .withAnnotation(CheckFixtures.annotation(PERSIST_ONLY))
            .withAnnotation(CheckFixtures.annotation("Queryable").with("pagination", "PAGED"));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean passed = EntityChecks.passed(
            CheckFixtures.checked(StackFrontEnd.APPLICATION, type, CheckFixtures.metadataOn(OutputAdapterKind.JPA)),
            environment);

        // Assert
        assertThat(passed).isFalse();
        assertThat(environment.recorded().errors()).anySatisfy(error -> assertThat(error).contains("@PersistOnly"))
            .anySatisfy(error -> assertThat(error).contains("unknown pagination mode"));
    }

    @Test
    @DisplayName("Should pass a plain declaration and report nothing")
    void shouldPassWhenDeclarationIsPlain() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean passed = EntityChecks.passed(CheckFixtures.checked(StackFrontEnd.JAVA_STACK,
            CheckFixtures.voucher(), CheckFixtures.metadataOn(OutputAdapterKind.JPA)), environment);

        // Assert
        assertThat(passed).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should not judge the store of a frontend-only entity, which has none")
    void shouldSkipStoreChecksWhenFrontEndIsFrontendOnly() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(CheckFixtures.annotation(PERSIST_ONLY));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean passed = EntityChecks.passed(
            CheckFixtures.checked(StackFrontEnd.FRONTEND_ONLY, type, CheckFixtures.metadataOn(OutputAdapterKind.JPA)),
            environment);

        // Assert
        assertThat(passed).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should refuse restricted fields on a streamed entity on every front end generating a stack")
    void shouldRefuseRestrictedFieldsOnStreamWhenFrontEndGeneratesTheStack() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher()
            .withAnnotation(CheckFixtures.annotation("Secured").with("fieldAccess", true))
            .withAnnotation(CheckFixtures.annotation("ExposeStream"));

        // Act and Assert
        for (final StackFrontEnd frontEnd: STACK_FRONT_ENDS) {

            assertThat(refusals(streamed(frontEnd, type))).as(frontEnd.name())
                .anySatisfy(error -> assertThat(error).contains("cannot apply @Secured(fieldAccess = true)"));
        }
    }

    private static CheckedEntity streamed(final StackFrontEnd frontEnd, final FakeSourceType type) {

        return new CheckedEntity(frontEnd, type, CheckFixtures.streamed(type), List.of(), CheckFixtures.noBusinessKey(),
            CheckFixtures.noSurfaces());
    }

    private static List<String> refusals(final CheckedEntity entity) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        assertThat(EntityChecks.passed(entity, environment)).as(entity.frontEnd().name()).isFalse();
        return environment.recorded().errors();
    }
}
