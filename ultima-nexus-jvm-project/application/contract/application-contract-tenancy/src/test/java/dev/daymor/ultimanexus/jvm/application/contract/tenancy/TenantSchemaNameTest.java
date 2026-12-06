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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantSchemaName}: a tenant identifier becomes a schema name only when it is a plain
 * lower-case identifier that names no schema every tenant shares.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantSchemaNameTest {

    /** The application's default schema, which no tenant may select. */
    private static final String DEFAULT = "app";

    /** The longest identifier PostgreSQL keeps whole. */
    private static final int LONGEST = 63;

    /** A plain identifier with a digit and an underscore. */
    private static final String PLAIN = "acme_2";

    @Test
    void shouldUsePlainIdentifierAsTheSchemaItself() {

        assertThat(TenantSchemaName.of(PLAIN, DEFAULT)).isEqualTo(PLAIN);
        assertThat(TenantSchemaName.of("_t", DEFAULT)).isEqualTo("_t");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "public", "information_schema", "pg_catalog", "pg_temp", "pg_toast", "app"
    })
    void shouldRefuseSharedSchema(final String tenant) {

        assertThatThrownBy(() -> TenantSchemaName.of(tenant, DEFAULT)).isInstanceOf(InvalidTenantException.class)
            .isInstanceOf(TenantRequiredException.class)
            .hasMessageNotContaining(tenant);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "1acme", "ac-me", "ac me", "acme;drop", "ac\"me", "acme.core", "ac'me", "é", "a/b", "Acme", "ACME",
        "PUBLIC", "Public", "PG_TEMP"
    })
    void shouldRefuseIdentifierThatIsNoPlainLowerCaseName(final String tenant) {

        assertThatThrownBy(() -> TenantSchemaName.of(tenant, DEFAULT)).isInstanceOf(InvalidTenantException.class);
    }

    @Test
    void shouldRefuseIdentifierLongerThanPostgresqlKeeps() {

        assertThat(TenantSchemaName.of("a".repeat(LONGEST), DEFAULT)).hasSize(LONGEST);
        assertThatThrownBy(() -> TenantSchemaName.of("a".repeat(LONGEST + 1), DEFAULT))
            .isInstanceOf(InvalidTenantException.class);
    }
}
