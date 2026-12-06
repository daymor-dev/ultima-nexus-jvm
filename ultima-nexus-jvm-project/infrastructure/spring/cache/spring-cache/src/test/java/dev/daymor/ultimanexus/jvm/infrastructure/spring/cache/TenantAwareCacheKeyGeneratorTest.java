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

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link TenantAwareCacheKeyGenerator} verifying
 * tenant-prefixed key composition, fall-through when no tenant is
 * active, dynamic per-call tenant resolution, and the
 * null-rejection contract.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantAwareCacheKeyGeneratorTest {

    /** String form of the stable identifier used across every test for repeatable assertions. */
    private static final String FIXED_ID_STRING = "123e4567-e89b-12d3-a456-426614174000";

    /** UUID parsed from {@link #FIXED_ID_STRING}. */
    private static final UUID FIXED_ID = UUID.fromString(FIXED_ID_STRING);

    /** Tenant identifier used in the happy-path assertion. */
    private static final String TENANT_ID = "acme-corp";

    /** Tenant-prefix literal used in every prefixed-key assertion. */
    private static final String TENANT_PREFIX = "tenant:";

    /** Separator literal between tenant id and the wrapped key. */
    private static final String SEPARATOR = ":";

    @Test
    void shouldPrependTenantPrefixWhenAccessorReturnsTenant() {

        final TenantAwareCacheKeyGenerator<UUID> generator = wrap(() -> Optional.of(TENANT_ID));

        final String key = generator.toKey(FIXED_ID);

        assertThat(key).isEqualTo(TENANT_PREFIX + TENANT_ID + SEPARATOR + FIXED_ID_STRING);
    }

    @Test
    void shouldFallThroughToBaseKeyWhenAccessorReturnsEmpty() {

        final TenantAwareCacheKeyGenerator<UUID> generator = wrap(Optional::empty);

        final String key = generator.toKey(FIXED_ID);

        assertThat(key).isEqualTo(FIXED_ID_STRING);
    }

    @Test
    void shouldReflectAccessorChangesAcrossCalls() {

        final String firstTenant = "first";
        final String secondTenant = "second";
        final AtomicReference<Optional<Object>> tenant = new AtomicReference<>(Optional.of(firstTenant));
        final TenantAwareCacheKeyGenerator<UUID> generator = wrap(tenant::get);

        assertThat(generator.toKey(FIXED_ID)).isEqualTo(TENANT_PREFIX + firstTenant + SEPARATOR + FIXED_ID_STRING);

        tenant.set(Optional.of(secondTenant));

        assertThat(generator.toKey(FIXED_ID)).isEqualTo(TENANT_PREFIX + secondTenant + SEPARATOR + FIXED_ID_STRING);

        tenant.set(Optional.empty());

        assertThat(generator.toKey(FIXED_ID)).isEqualTo(FIXED_ID_STRING);
    }

    @Test
    void shouldStringifyNonStringTenantIdentifiers() {

        final UUID tenantUuid = UUID.fromString("11111111-1111-1111-1111-111111111111");
        final TenantAwareCacheKeyGenerator<UUID> generator = wrap(() -> Optional.of(tenantUuid));

        final String key = generator.toKey(FIXED_ID);

        assertThat(key).isEqualTo(TENANT_PREFIX + tenantUuid + SEPARATOR + FIXED_ID_STRING);
    }

    @Test
    void shouldRejectNullDelegate() {

        final TenantContextAccessor accessor = Optional::empty;

        assertThatNullPointerException().isThrownBy(() -> new TenantAwareCacheKeyGenerator<>(null, accessor))
            .withMessageContaining("delegate");
    }

    @Test
    void shouldRejectNullTenantAccessor() {

        final CacheKeyGenerator<UUID> base = baseGenerator();

        assertThatNullPointerException().isThrownBy(() -> new TenantAwareCacheKeyGenerator<>(base, null))
            .withMessageContaining("tenantAccessor");
    }

    /**
     * Factory returning a fresh {@link EntityCacheKeyGenerator} for
     * UUID identifiers. Extracted so the wrapper-construction tests
     * can use diamond inference without the double-nested-diamond
     * compile error.
     *
     * @return a fresh UUID-typed key generator.
     */
    private static CacheKeyGenerator<UUID> baseGenerator() {

        return new EntityCacheKeyGenerator<>();
    }

    /**
     * Wraps {@link #baseGenerator()} in a tenant-aware decorator
     * consulting {@code tenantAccessor}.
     *
     * @param  tenantAccessor the accessor returning the active tenant
     *                        identifier.
     * @return                a fresh tenant-aware decorator.
     */
    private static TenantAwareCacheKeyGenerator<UUID> wrap(final TenantContextAccessor tenantAccessor) {

        return new TenantAwareCacheKeyGenerator<>(baseGenerator(), tenantAccessor);
    }
}
