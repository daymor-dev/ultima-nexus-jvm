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
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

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
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving that {@link ServiceClassGenerator} caches the rows of an entity declaring row ownership only as
 * payloads behind a live access check.
 *
 * <p>
 * The owner scope narrows an owned entity's rows in the persistence adapter, below the service. A Spring cache on
 * the service keyed by the id would hand the row one caller was allowed to read to every other caller without the
 * scope being asked again. The service therefore asks the persistence layer whether the caller may read the row on
 * every by-id read, and serves only the payload from the cache; the list, the count and the existence check, whose
 * answers differ by caller, are never cached.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceClassGeneratorOwnedCacheTest {

    /** Spring's cache-annotation package: any import of it means the service caches something. */
    private static final String SPRING_CACHE_PKG = "org.springframework.cache.annotation";

    /** The class that serves the payload of a guarded read. */
    private static final String GUARDED = "GuardedPayloadCache";

    /** The payload read the guarded by-id override ends in. */
    private static final String GUARDED_LOAD
        = "return GuardedPayloadCache.load(cacheManager, \"company\", id, () -> ServiceFindById.super.findById(id));";

    /** The annotation a write puts its result under the id with. */
    private static final String CACHE_PUT = "@CachePut";

    /** The key a write names the entry of its row by. */
    private static final String KEY_BY_ID = "key = \"#id\"";

    /** The opening of the versioned replace. */
    private static final String VERSIONED_REPLACE = "updateByIdVersioned(";

    /** The marker opening every override. */
    private static final String OVERRIDE = "@Override";

    /** The annotation a write or a bulk write evicts entries with. */
    private static final String CACHE_EVICT = "@CacheEvict";

    @Test
    void shouldRefreshTheCachedPayloadOfTheReplaceTheControllerCallsWhateverTheRowsBelongTo() {

        for (final EntityMetadata metadata: List.of(owned(serviceTierOn(), EventsConfig.disabled()),
            unowned(serviceTierOn()))) {

            assertThat(replaceWithPrecondition(generate(metadata)))
                .as("the form every controller calls reaches the versioned one through the service itself, which no "
                    + "cache proxy sees, so it carries the cache annotation itself")
                .contains(CACHE_PUT)
                .contains(KEY_BY_ID);
        }
    }

    @Test
    void shouldEvictInsteadOfPutWhenTheVersionedReplaceAnswersVersionedResult() {

        final String code = generate(owned(serviceTierOn(), EventsConfig.disabled()));
        final String versioned = code.substring(code.lastIndexOf(OVERRIDE, code.indexOf(VERSIONED_REPLACE)),
            code.indexOf(VERSIONED_REPLACE));

        assertThat(versioned).as("the result is no payload of the region, so a put would cache the wrong type")
            .contains(CACHE_EVICT)
            .doesNotContain(CACHE_PUT);
    }

    private static String replaceWithPrecondition(final String code) {

        final Matcher method
            = Pattern.compile("updateById\\(final UUID id,\\s*final \\w+ model,\\s*final Predicate").matcher(code);
        assertThat(method.find()).as("the replace with a precondition is overridden").isTrue();
        return code.substring(code.lastIndexOf(OVERRIDE, method.start()), method.start());
    }

    private static CachedConfig serviceTierOn() {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    private static EntityMetadata owned(final CachedConfig cached, final EventsConfig events) {

        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, events);
        return GeneratorTestHelper.ownedMetadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
    }

    private static EntityMetadata unowned(final CachedConfig cached) {

        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, EventsConfig.disabled());
        return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
    }

    private static String generate(final EntityMetadata metadata) {

        return new ServiceClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    @Test
    void shouldAskThePersistenceLayerBeforeServingTheCachedPayloadWhenRowsBelongToCallers() {

        final String code = collapsed(generate(owned(serviceTierOn(), EventsConfig.disabled())));

        assertThat(code).contains("public CompanyEntity findById(final UUID id) {")
            .contains("if (!getOutputPortExistsById().existsById(id)) {")
            .contains("throw new NotFoundException(getModelClass(), id);")
            .contains(GUARDED_LOAD);
        assertThat(code.indexOf("existsById(id)")).as("the access check runs before the payload is read")
            .isLessThan(code.indexOf("GuardedPayloadCache.load("));
    }

    @Test
    void shouldInjectTheCacheManagerTheGuardedReadServesFromWhenRowsBelongToCallers() {

        final String code = generate(owned(serviceTierOn(), EventsConfig.disabled()));

        assertThat(code).contains("private final CacheManager cacheManager;")
            .contains("final CacheManager cacheManager");
    }

    @Test
    void shouldNeverCacheWhatDiffersByCallerWhenRowsBelongToCallers() {

        final String code = generate(owned(serviceTierOn(), EventsConfig.disabled()));

        assertThat(code).as("no read is cached by the id alone, nor the list, the count or the existence check")
            .doesNotContain("@Cacheable");
    }

    @Test
    void shouldKeepThePayloadCurrentWhenRowsBelongToCallersAreWritten() {

        final String code = generate(owned(serviceTierOn(), EventsConfig.disabled()));

        assertThat(code).as("a write puts or evicts the entry the guarded read serves")
            .contains(CACHE_PUT, CACHE_EVICT);
    }

    @Test
    void shouldCarryTheCacheAnnotationOntoEventOverridesWhenRowsBelongToCallers() {

        final EventsConfig events = new EventsConfig(true, EnumSet.allOf(EventOperation.class),
            EventDeliveryPhase.AFTER_COMMIT, false, false);

        final String code = generate(owned(serviceTierOn(), events));

        assertThat(code).contains("eventPublisher.publish(").contains(CACHE_PUT);
    }

    @Test
    void shouldEvictPayloadsOfBulkWritesWhenRowsBelongToCallers() {

        final BulkConfig bulk = new BulkConfig(EnumSet.allOf(BulkOperation.class), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);

        final String code = new ServiceClassGenerator(owned(serviceTierOn(), EventsConfig.disabled()),
            GeneratorTestHelper.PROCESSOR_NAME, false, false, false, bulk).generate().toString();

        assertThat(code).contains(CACHE_EVICT);
    }

    @Test
    void shouldReadByIdLiveWhenTheApplicationSwitchedTheByIdCacheOff() {

        final CachedConfig noFindById = new CachedConfig(true, "", "", true, true,
            new CacheOperationsConfig(false, true, true, true, true), CachedBehaviour.defaults());

        final String code = generate(owned(noFindById, EventsConfig.disabled()));

        assertThat(code).doesNotContain(GUARDED).doesNotContain("CacheManager cacheManager");
    }

    private static String collapsed(final String code) {

        return code.replaceAll("\\s+", " ");
    }

    // The guard is the owner scope, not caching as a whole: an entity whose rows every caller shares keeps its
    // service-tier cache keyed by the id, so this test fails if the guard ever widens to every entity.
    @Test
    void shouldKeepServiceCacheWhenRowsAreSharedByEveryCaller() {

        final String code = generate(unowned(serviceTierOn()));

        assertThat(code).contains(SPRING_CACHE_PKG + ".Cacheable").contains(KEY_BY_ID).doesNotContain(GUARDED);
    }
}
