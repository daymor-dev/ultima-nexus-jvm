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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link EntityCacheKeyGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityCacheKeyGeneratorTest {

    /** Canonical UUID string for parity tests. */
    private static final String CANONICAL_UUID = "123e4567-e89b-12d3-a456-426614174000";

    /** Long identifier under test. */
    private static final long SAMPLE_LONG = 42L;

    /** Sample tenant component for the record-id case. */
    private static final String TENANT = "acme-corp";

    /** Sample sequence component for the record-id case. */
    private static final long SEQUENCE = 7L;

    @Test
    void shouldProduceCanonicalUuidStringForUuidIdentifiers() {

        final EntityCacheKeyGenerator<UUID> generator = new EntityCacheKeyGenerator<>();

        assertThat(generator.toKey(UUID.fromString(CANONICAL_UUID))).isEqualTo(CANONICAL_UUID);
    }

    @Test
    void shouldProduceDecimalStringForLongIdentifiers() {

        final EntityCacheKeyGenerator<Long> generator = new EntityCacheKeyGenerator<>();

        assertThat(generator.toKey(SAMPLE_LONG)).isEqualTo(String.valueOf(SAMPLE_LONG));
    }

    @Test
    void shouldReturnStringIdentifierVerbatim() {

        final EntityCacheKeyGenerator<String> generator = new EntityCacheKeyGenerator<>();

        assertThat(generator.toKey(TENANT)).isEqualTo(TENANT);
    }

    @Test
    void shouldProduceStructuralRepresentationForRecordIdentifiers() {

        final EntityCacheKeyGenerator<RecordId> generator = new EntityCacheKeyGenerator<>();
        final RecordId id = new RecordId(TENANT, SEQUENCE);

        assertThat(generator.toKey(id)).isEqualTo("RecordId[tenant=" + TENANT + ", sequence=" + SEQUENCE + "]");
    }

    @Test
    void shouldBeDeterministicAcrossInvocations() {

        final EntityCacheKeyGenerator<UUID> generator = new EntityCacheKeyGenerator<>();
        final UUID id = UUID.fromString(CANONICAL_UUID);

        assertThat(generator.toKey(id)).isEqualTo(generator.toKey(id));
    }

    @Test
    void shouldRejectNullIdentifier() {

        final EntityCacheKeyGenerator<UUID> generator = new EntityCacheKeyGenerator<>();

        assertThatNullPointerException().isThrownBy(() -> generator.toKey(null)).withMessage("identifier");
    }

    /**
     * Strongly-typed record identifier used in the
     * structural-toString test.
     *
     * @param tenant   the tenant component.
     * @param sequence the per-tenant sequence component.
     */
    private record RecordId(String tenant, long sequence) implements Comparable<RecordId>, java.io.Serializable {

        @Override
        public int compareTo(final RecordId other) {

            final int byTenant = tenant.compareTo(other.tenant);

            if (byTenant == 0) {

                return Long.compare(sequence, other.sequence);
            }
            return byTenant;
        }
    }
}
