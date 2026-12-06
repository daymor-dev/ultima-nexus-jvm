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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SqlTypeFamily}: the type comparison the persistence
 * provider's schema validation applies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SqlTypeFamilyTest {

    /** The zoned timestamp type the provider declares for an instant. */
    private static final String INSTANT_TYPE = "timestamp(6) with time zone";

    /** The name PostgreSQL reports for a 64-bit integer. */
    private static final String INT8 = "int8";

    /** The tsvector type, which has no family of its own. */
    private static final String TSVECTOR = "tsvector";

    @Test
    void shouldResolveFamilyWithoutArgumentsWhenTypeDeclaresPrecision() {

        // Arrange
        final String instant = INSTANT_TYPE;

        // Act
        final SqlTypeFamily family = SqlTypeFamily.ofDeclared(instant);

        // Assert
        assertThat(family).isEqualTo(SqlTypeFamily.TIMESTAMP_WITH_ZONE);
        assertThat(SqlTypeFamily.ofDeclared("numeric(19, 2)")).isEqualTo(SqlTypeFamily.DECIMAL);
        assertThat(SqlTypeFamily.ofDeclared("VARCHAR(80)")).isEqualTo(SqlTypeFamily.TEXT);
        assertThat(SqlTypeFamily.ofDeclared("interval day to second")).isEqualTo(SqlTypeFamily.INTERVAL);
        assertThat(SqlTypeFamily.ofDeclared("text[]")).isEqualTo(SqlTypeFamily.OTHER);
    }

    @Test
    void shouldMatchWhenTwoSpellingsShareFamily() {

        // Arrange
        final SqlTypeFamily mapped = SqlTypeFamily.BIGINT;

        // Act
        final boolean matches = mapped.matches("bigint", SqlTypeFamily.ofDeclared(INT8), INT8);

        // Assert
        assertThat(matches).isTrue();
        assertThat(SqlTypeFamily.TEXT.matches("varchar(255)", SqlTypeFamily.TEXT, "text")).isTrue();
        assertThat(SqlTypeFamily.FLOATING.matches("float(53)", SqlTypeFamily.FLOATING, "double precision")).isTrue();
    }

    @Test
    void shouldRefuseColumnWhenNeitherFamilyNorNameMatches() {

        // Arrange
        final SqlTypeFamily mapped = SqlTypeFamily.TIMESTAMP_WITH_ZONE;

        // Act
        final boolean matches = mapped.matches(INSTANT_TYPE, SqlTypeFamily.DATE, "date");

        // Assert
        assertThat(matches).isFalse();
    }

    @Test
    void shouldAcceptLocalTimestampWhenNameCutAtParenthesisMatchesAsProviderDoes() {

        // Arrange
        final SqlTypeFamily mapped = SqlTypeFamily.TIMESTAMP_WITH_ZONE;

        // Act
        final boolean matches = mapped.matches(INSTANT_TYPE, SqlTypeFamily.TIMESTAMP, "timestamp");

        // Assert
        assertThat(matches).as("the provider compares 'timestamp' with 'timestamp' once the declaration is cut")
            .isTrue();
    }

    @Test
    void shouldMatchByNameWhenCreatedTypeHasNoFamily() {

        // Arrange
        final SqlTypeFamily mapped = SqlTypeFamily.TEXT;

        // Act
        final boolean matches = mapped.matches(TSVECTOR, SqlTypeFamily.OTHER, TSVECTOR);

        // Assert
        assertThat(matches).isTrue();
    }

    @Test
    void shouldRefuseDefinitionCarryingItsExpressionWhenNameIsCutAtParenthesis() {

        // Arrange
        final SqlTypeFamily mapped = SqlTypeFamily.TEXT;

        // Act
        final boolean matches
            = mapped.matches("tsvector GENERATED ALWAYS AS (to_tsvector(title)) STORED", SqlTypeFamily.OTHER, TSVECTOR);

        // Assert
        assertThat(matches).as("the provider compares 'tsvector generated always as', not 'tsvector'").isFalse();
    }
}
