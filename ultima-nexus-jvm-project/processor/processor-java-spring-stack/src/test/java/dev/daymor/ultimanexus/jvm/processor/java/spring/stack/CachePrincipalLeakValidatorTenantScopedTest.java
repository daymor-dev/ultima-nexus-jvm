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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link CachePrincipalLeakValidator} treats {@code @Cached} on rows confined to the current
 * tenant ({@code @TenantScoped}).
 *
 * <p>
 * The service tier is accepted: the generated service asks the persistence layer, which applies the tenant
 * confinement, whether the row is in the current tenant on every by-id read and serves only the payload from the
 * cache. A shared HTTP cache keys a reply by its URL alone, so a {@code public} reply would hand one tenant's reply
 * to the next: that stays refused, and a private or default header is accepted.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachePrincipalLeakValidatorTenantScopedTest {

    /** The annotation every refusal names. */
    private static final String TENANT_SCOPED = "@TenantScoped";

    /** The package of the subject entity. */
    private static final String PACKAGE = "com.example";

    /** The simple name of the subject entity. */
    private static final String INVOICE = "Invoice";

    /** The declaration diagnostics are anchored to. */
    private FakeSourceType type;

    /** Records the diagnostics the validator reports — fresh per test. */
    private FakeSourceEnvironment environment;

    @BeforeEach
    void setUp() {

        type = FakeSourceType.of("com.example.Invoice", SourceShape.RECORD, List.of(), List.of());
        environment = new FakeSourceEnvironment();
    }

    @Test
    void shouldAcceptServiceTierOnTenantScopedEntity() {

        CachePrincipalLeakValidator.validateAll(cached(true, HttpCachePolicy.AUTO), SecurityConfig.bare(), false, true,
            type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptTenantScopedEntityWhoseServiceTierIsOff() {

        CachePrincipalLeakValidator.validateAll(cached(false, HttpCachePolicy.AUTO), SecurityConfig.bare(), false, true,
            type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefusePublicHttpCacheOnTenantScopedEntity() {

        CachePrincipalLeakValidator.validateAll(cached(false, HttpCachePolicy.PUBLIC), SecurityConfig.bare(), false,
            true, type, environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("httpCacheControl = PUBLIC")
            .contains(TENANT_SCOPED);
    }

    @Test
    void shouldAcceptPrivateHttpCacheOnTenantScopedEntity() {

        CachePrincipalLeakValidator.validateAll(cached(false, HttpCachePolicy.PRIVATE), SecurityConfig.bare(), false,
            true, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptServiceTierWhenResolvedMetadataIsTenantScoped() {

        CachePrincipalLeakValidator.validateEntity(tenantScopedMetadata(cached(true, HttpCachePolicy.AUTO)), type,
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    // The guard is the tenant confinement, not caching as a whole: an entity every tenant shares keeps its
    // service-tier cache and its public header, so this fails if the guard ever widens to every entity.
    @Test
    void shouldAcceptServiceTierAndPublicHeaderOnEntityEveryTenantShares() {

        CachePrincipalLeakValidator.validateAll(cached(true, HttpCachePolicy.PUBLIC), SecurityConfig.bare(), false,
            false, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static CachedConfig cached(final boolean serviceTier, final HttpCachePolicy policy) {

        return new CachedConfig(true, "", "", true, serviceTier, CacheOperationsConfig.all(),
            new CachedBehaviour(true, true, policy));
    }

    private static EntityMetadata tenantScopedMetadata(final CachedConfig cached) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, EventsConfig.disabled());
        return EntityMetadata.builder()
            .naming(PACKAGE, INVOICE, ClassName.get(PACKAGE, INVOICE), ClassName.get(PACKAGE, INVOICE + "Entity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/invoices")
            .persistence("invoice", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL),
                    OwnershipConfig.none()),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .dtoContext(context)
            .build();
    }
}
