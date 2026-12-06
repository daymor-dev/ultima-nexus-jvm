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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MigrationDirective} covering defaults, provider
 * resolution, and the defensive table-options copy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationDirectiveTest {

    /** A table option used in defensive-copy assertions. */
    private static final String TABLE_OPTION = "WITH (fillfactor=70)";

    @Test
    void shouldProvideInheritEverythingDefaults() {

        final MigrationDirective directive = MigrationDirective.defaults();

        assertThat(directive.enabled()).isTrue();
        assertThat(directive.provider()).isNull();
        assertThat(directive.version()).isEmpty();
        assertThat(directive.schema()).isEmpty();
        assertThat(directive.tableOptions()).isEmpty();
    }

    @Test
    void shouldInheritBuildProviderWhenNoOverride() {

        final MigrationDirective directive = MigrationDirective.defaults();

        assertThat(directive.resolveProvider(MigrationProvider.LIQUIBASE)).isEqualTo(MigrationProvider.LIQUIBASE);
    }

    @Test
    void shouldUseOverrideProviderWhenPresent() {

        final MigrationDirective directive
            = new MigrationDirective(true, MigrationProvider.FLYWAY, "", "", List.of(), List.of());

        assertThat(directive.resolveProvider(MigrationProvider.LIQUIBASE)).isEqualTo(MigrationProvider.FLYWAY);
    }

    @Test
    void shouldDefensivelyCopyTableOptions() {

        final List<String> source = new ArrayList<>(List.of(TABLE_OPTION));
        final MigrationDirective directive = new MigrationDirective(true, null, "", "", source, List.of());
        source.add("mutated");

        assertThat(directive.tableOptions()).containsExactly(TABLE_OPTION);
    }

    @Test
    void shouldReturnUnmodifiableTableOptions() {

        final MigrationDirective directive = new MigrationDirective(true, null, "", "", List.of("a"), List.of());

        assertThatThrownBy(() -> directive.tableOptions().add("b")).isInstanceOf(UnsupportedOperationException.class);
    }
}
