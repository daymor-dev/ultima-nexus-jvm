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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link R2dbcSubjectKeyStore}.
 *
 * <p>
 * Deliberately thin. This store's behaviour <em>is</em> its SQL, and the
 * reactive client it runs on is a deeply generic fluent API — mocking it far
 * enough to assert on results would be asserting against the mock rather
 * than the store, and would keep passing after the statements themselves
 * broke. The store's real coverage is the integration tier, where the same
 * statements run against a real database and the key round-trip, the tenant
 * scoping, and the irreversibility of a destroy can all actually be
 * observed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcSubjectKeyStoreTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier. */
    private static final String CUSTOMER_ID = "cust-1";

    /** Key material a freshly generated key holds. */
    private static final byte[] GENERATED = "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8);

    /** A fixed clock so the recorded instant is deterministic. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-01T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void shouldBeConstructibleWithItsDeclaredCollaborators() {

        final R2dbcSubjectKeyStore store
            = new R2dbcSubjectKeyStore(mock(DatabaseClient.class), () -> SubjectKey.of(GENERATED), CLOCK);

        assertThat(store).isNotNull();
    }

    @Test
    void shouldCarryKeyMaterialOfTheGeneratedSize() {

        assertThat(SubjectKey.of(GENERATED).length()).isEqualTo(GENERATED.length);
    }

    @Test
    void shouldScopeSubjectWithNoTenantDistinctlyFromOneWithTenant() {

        // The store keys rows on (type, id, tenant), so these must not be the same subject — erasing one tenant's
        // key must never make another tenant's data unreadable.
        assertThat(SubjectRef.of(CUSTOMER, CUSTOMER_ID)).isNotEqualTo(SubjectRef.of(CUSTOMER, CUSTOMER_ID, "acme"));
    }
}
