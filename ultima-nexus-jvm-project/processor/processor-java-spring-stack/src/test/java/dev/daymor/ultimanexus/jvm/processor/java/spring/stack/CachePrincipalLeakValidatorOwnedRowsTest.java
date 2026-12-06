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
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link CachePrincipalLeakValidator} treats {@code @Cached} on rows that belong to a caller
 * ({@code @OwnedBy}).
 *
 * <p>
 * The service tier is accepted: the generated service asks the persistence layer, which applies the owner scope,
 * whether the caller may read the row on every by-id read and serves only the payload from the cache. What stays
 * refused is a {@code public} HTTP cache, which a shared cache would serve to the next caller asking for the URL.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachePrincipalLeakValidatorOwnedRowsTest {

    /** The package of the subject entity. */
    private static final String PACKAGE = "com.example";

    /** The simple name of the subject entity. */
    private static final String MEMO = "Memo";

    /** The declaration diagnostics are anchored to. */
    private FakeSourceType type;

    /** Records the diagnostics the validator reports — fresh per test. */
    private FakeSourceEnvironment environment;

    @BeforeEach
    void setUp() {

        type = FakeSourceType.of("com.example.Memo", SourceShape.RECORD, List.of(), List.of());
        environment = new FakeSourceEnvironment();
    }

    @Test
    void shouldAcceptServiceTierOnEntityWhoseRowsBelongToCallers() {

        CachePrincipalLeakValidator.validateAll(serviceTier(true), SecurityConfig.bare(), true, false, type,
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOwnedEntityWhoseServiceTierIsOff() {

        CachePrincipalLeakValidator.validateAll(serviceTier(false), SecurityConfig.bare(), true, false, type,
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptServiceTierOnEntityWhoseRowsEveryCallerShares() {

        CachePrincipalLeakValidator.validateAll(serviceTier(true), SecurityConfig.bare(), false, false, type,
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptServiceTierWhenResolvedMetadataIsOwned() {

        CachePrincipalLeakValidator.validateEntity(ownedMetadata(serviceTier(true)), type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptResolvedOwnedMetadataWhoseServiceTierIsOff() {

        CachePrincipalLeakValidator.validateEntity(ownedMetadata(serviceTier(false)), type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static CachedConfig serviceTier(final boolean on) {

        return new CachedConfig(true, "", "", true, on, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    private static EntityMetadata ownedMetadata(final CachedConfig cached) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, EventsConfig.disabled());
        return EntityMetadata.builder()
            .naming(PACKAGE, MEMO, ClassName.get(PACKAGE, MEMO), ClassName.get(PACKAGE, MEMO + "Entity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/memos")
            .persistence("memo", SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false,
                    new OwnershipConfig(true, "owner", List.of(), true, "", "")),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .dtoContext(context)
            .build();
    }
}
