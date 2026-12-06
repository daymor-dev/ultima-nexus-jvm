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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving that {@link ServiceClassGenerator} caches the rows of a tenant-scoped entity only as payloads
 * behind a live access check.
 *
 * <p>
 * The persistence layer confines a {@code @TenantScoped} entity's rows to the current tenant (Hibernate's
 * {@code @TenantId} filter for row-level isolation, the tenant's schema for schema-per-tenant), below the service.
 * A Spring cache on the service keyed by the id would hand one tenant's row to every other tenant. The service
 * therefore asks the persistence layer, which applies the tenant confinement, whether the row is in the current
 * tenant on every by-id read, and serves only the payload from the cache; the list and the count are never cached.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceClassGeneratorTenantCacheTest {

    /** The payload read the guarded by-id override ends in. */
    private static final String GUARDED_LOAD
        = "return GuardedPayloadCache.load(cacheManager, \"company\", id, () -> ServiceFindById.super.findById(id));";

    private static CachedConfig serviceTierOn() {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    private static EntityMetadata tenantScoped(final TenantStrategyKind strategy) {

        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), serviceTierOn(), EventsConfig.disabled());
        return GeneratorTestHelper.tenantScopedMetadataWithOpsAndDtoContext(CrudOperationSet.all(), context, strategy);
    }

    @ParameterizedTest
    @EnumSource(TenantStrategyKind.class)
    void shouldAskThePersistenceLayerBeforeServingTheCachedPayloadWhenRowsAreConfinedToTheTenant(
        final TenantStrategyKind strategy) {

        final String code = generate(strategy).replaceAll("\\s+", " ");

        assertThat(code).contains("if (!getOutputPortExistsById().existsById(id)) {").contains(GUARDED_LOAD);
        assertThat(code.indexOf("existsById(id)")).as("the tenant confinement decides before the payload is read")
            .isLessThan(code.indexOf("GuardedPayloadCache.load("));
    }

    @ParameterizedTest
    @EnumSource(TenantStrategyKind.class)
    void shouldNeverCacheByTheIdAloneWhenRowsAreConfinedToTheTenant(final TenantStrategyKind strategy) {

        assertThat(generate(strategy)).as("no read, list or count is served from a key the tenant is not part of")
            .doesNotContain("@Cacheable");
    }

    @ParameterizedTest
    @EnumSource(TenantStrategyKind.class)
    void shouldEvictPayloadsOfBulkWritesWhenRowsAreConfinedToTheTenant(final TenantStrategyKind strategy) {

        final BulkConfig bulk = new BulkConfig(EnumSet.allOf(BulkOperation.class), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);

        final String code = new ServiceClassGenerator(tenantScoped(strategy), GeneratorTestHelper.PROCESSOR_NAME, false,
            false, false, bulk).generate().toString();

        assertThat(code).contains("@CacheEvict");
    }

    private static String generate(final TenantStrategyKind strategy) {

        return new ServiceClassGenerator(tenantScoped(strategy), GeneratorTestHelper.PROCESSOR_NAME).generate()
            .toString();
    }
}
