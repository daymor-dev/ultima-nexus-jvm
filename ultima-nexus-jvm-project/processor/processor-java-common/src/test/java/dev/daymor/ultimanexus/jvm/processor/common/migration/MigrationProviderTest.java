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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationProvider#fromOption(String)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationProviderTest {

    @Test
    void shouldResolveLiquibaseFromOption() {

        assertThat(MigrationProvider.fromOption("liquibase")).isEqualTo(MigrationProvider.LIQUIBASE);
    }

    @Test
    void shouldResolveLiquibaseIgnoringCaseAndWhitespace() {

        assertThat(MigrationProvider.fromOption("  LIQUIBASE  ")).isEqualTo(MigrationProvider.LIQUIBASE);
    }

    @Test
    void shouldResolveFlywayFromOption() {

        assertThat(MigrationProvider.fromOption("flyway")).isEqualTo(MigrationProvider.FLYWAY);
    }

    @Test
    void shouldDefaultToFlywayForUnknownOption() {

        assertThat(MigrationProvider.fromOption("unknown")).isEqualTo(MigrationProvider.FLYWAY);
    }

    @Test
    void shouldDefaultToFlywayForBlankOption() {

        assertThat(MigrationProvider.fromOption("   ")).isEqualTo(MigrationProvider.FLYWAY);
    }
}
