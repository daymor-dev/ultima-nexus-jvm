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

package dev.daymor.ultimanexus.jvm.processor.common.featureflag;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FeatureFlagValidator} and {@link DeclaredFlags}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagValidatorTest {

    /** A declared flag fixture. */
    private static final String KNOWN = "new-checkout";

    /** An undeclared flag fixture. */
    private static final String TYPO = "new-chekcout";

    /** The declared-names compiler argument fixture. */
    private static final String DECLARED_OPTION = "new-checkout,beta-search";

    private static SourceType subject() {

        return FakeSourceType.of("com.example.Subject", SourceShape.RECORD, List.of(), List.of());
    }

    @Test
    void shouldReportErrorWhenFlagIsNotDeclared() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        FeatureFlagValidator.validate(new FeatureFlagConfig(true, TYPO, false, true), declared(), subject(),
            environment);

        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains(TYPO)
            .contains(KNOWN)
            .contains(DeclaredFlags.OPTION);
    }

    @Test
    void shouldStaySilentWhenFlagIsDeclared() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        FeatureFlagValidator.validate(new FeatureFlagConfig(true, KNOWN, false, true), declared(), subject(),
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldStaySilentWhenBuildDeclaredNoFlags() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        FeatureFlagValidator.validate(new FeatureFlagConfig(true, TYPO, false, true),
            DeclaredFlags.forOptions(Map.of()), subject(), environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldStaySilentWhenCapabilityIsUngated() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        FeatureFlagValidator.validate(FeatureFlagConfig.absent(), declared(), subject(), environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldBeInactiveWhenOptionIsAbsent() {

        assertThat(DeclaredFlags.forOptions(Map.of()).isActive()).isFalse();
    }

    @Test
    void shouldBeInactiveWhenOptionIsBlank() {

        assertThat(DeclaredFlags.forOptions(Map.of(DeclaredFlags.OPTION, "   ")).isActive()).isFalse();
    }

    @Test
    void shouldParseDeclaredNamesInDeclarationOrder() {

        final DeclaredFlags flags = declared();

        assertThat(flags.isActive()).isTrue();
        assertThat(flags.names()).containsExactly(KNOWN, "beta-search");
        assertThat(flags.contains(KNOWN)).isTrue();
        assertThat(flags.contains(TYPO)).isFalse();
    }

    @Test
    void shouldIgnoreBlankEntriesBetweenSeparators() {

        final DeclaredFlags flags = DeclaredFlags.forOptions(Map.of(DeclaredFlags.OPTION, KNOWN + ", ,  "));

        assertThat(flags.names()).containsExactly(KNOWN);
    }

    private static DeclaredFlags declared() {

        return DeclaredFlags.forOptions(Map.of(DeclaredFlags.OPTION, DECLARED_OPTION));
    }
}
