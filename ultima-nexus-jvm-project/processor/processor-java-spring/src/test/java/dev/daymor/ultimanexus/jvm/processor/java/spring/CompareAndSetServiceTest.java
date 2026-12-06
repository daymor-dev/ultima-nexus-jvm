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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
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
 * Unit tests for the compare-and-set write the generated blocking service
 * offers, and for the event and cache weaves around it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompareAndSetServiceTest {

    /** The by-id eviction the cache weave puts on a conditional write. */
    private static final String BY_ID_EVICT = "(?s)@CacheEvict\\(cacheNames = \"company\", key = \"#id\"";

    /** The captured super-call result of a conditional write. */
    private static final String RESULT = "final Optional<CompanyEntity> result = ";

    /** The return of a woven delegation. */
    private static final String RETURN = "return ";

    /** The by-id eviction carried by the compare-and-set override, and by no method between them. */
    private static final String BY_ID_EVICT_ON_WRITE
        = BY_ID_EVICT + "(?:(?!public ).)*public Optional<CompanyEntity> updateByIdIf";

    /** The by-id eviction carried by the field-selecting override. */
    private static final String BY_ID_EVICT_ON_FIELD_WRITE
        = BY_ID_EVICT + "(?:(?!public ).)*public Optional<CompanyEntity> updateFieldsByIdIf";

    /** The delegation the weaves around the unowned field write make. */
    private static final String FIELDS_DELEGATION
        = "ServiceUpdateByIdIf.super.updateFieldsByIdIf(id, expected, model, fields)";

    /** The delegation every weave around the unowned write makes. */
    private static final String PLAIN_DELEGATION = "ServiceUpdateByIdIf.super.updateByIdIf(id, expected, model)";

    @Test
    void shouldImplementCompareAndSetServiceAndExposeItsPortWhenStoreDecidesWrite() {

        final String code = generate(GeneratorTestHelper.metadata(CrudOperationSet.all()));

        assertThat(code).contains("ServiceUpdateByIdIf<UUID, CompanyEntity>")
            .contains("public OutputPortUpdateByIdIf<UUID, CompanyEntity> getOutputPortUpdateByIdIf()")
            .contains("return companyOutputPort;");
    }

    @Test
    void shouldClaimReplacementThroughOwnedPeerWhenEntityIsOwned() {

        final String code = generate(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()));

        assertThat(code).contains("ServiceUpdateByIdIfOwned<UUID, Company>")
            .doesNotContain("ServiceUpdateByIdIf<UUID, Company>");
    }

    @Test
    void shouldOfferNoCompareAndSetWhenOutputIsStoreFree() {

        final String code
            = generate(GeneratorTestHelper.storeFreeMessagingMetadata(CrudOperationSet.all(), DtoContext.DEFAULT));

        assertThat(code).doesNotContain("updateByIdIf").doesNotContain("UpdateByIdIf");
    }

    @Test
    void shouldPublishUpdatedEventOnlyForWrittenRowWhenEventsArePublished() {

        final String code = generate(GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
            context(CachedConfig.disabled(), new EventsConfig(true, EnumSet.allOf(EventOperation.class),
                EventDeliveryPhase.AFTER_COMMIT, false, false))));

        // An empty result is a write that did not happen; announcing it would report a change nobody made.
        assertThat(code).contains(RESULT + PLAIN_DELEGATION + ";")
            .contains("result.ifPresent(written -> eventPublisher.publish(new CompanyUpdatedEvent(written)));");
    }

    @Test
    void shouldEvictCachedRowWhenCompareAndSetWriteRuns() {

        final String code = generate(GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
            context(new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults()),
                EventsConfig.disabled())));

        // The row's by-id entry is dropped rather than replaced: whether the write happened is only known
        // from the result, and caching an empty answer would hide the stored row.
        assertThat(code).containsPattern(BY_ID_EVICT_ON_WRITE).contains(RETURN + PLAIN_DELEGATION + ";");
    }

    @Test
    void shouldPublishUpdatedEventForRowWrittenByFieldNameOnly() {

        final String code = generate(GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
            context(CachedConfig.disabled(), new EventsConfig(true, EnumSet.allOf(EventOperation.class),
                EventDeliveryPhase.AFTER_COMMIT, false, false))));

        assertThat(code).contains("public Optional<CompanyEntity> updateFieldsByIdIf(")
            .contains("final Set<String> fields")
            .contains(RESULT + FIELDS_DELEGATION + ";");
    }

    @Test
    void shouldEvictCachedRowWhenFieldWriteRuns() {

        final String code = generate(GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
            context(new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults()),
                EventsConfig.disabled())));

        assertThat(code).containsPattern(BY_ID_EVICT_ON_FIELD_WRITE).contains(RETURN + FIELDS_DELEGATION + ";");
    }

    @Test
    void shouldOfferNoFieldWriteWhenOutputIsStoreFree() {

        final String code
            = generate(GeneratorTestHelper.storeFreeMessagingMetadata(CrudOperationSet.all(), DtoContext.DEFAULT));

        assertThat(code).doesNotContain("updateFieldsByIdIf");
    }

    private static String generate(final EntityMetadata metadata) {

        return new ServiceClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    private static DtoContext context(final CachedConfig cached, final EventsConfig events) {

        return new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, events);
    }
}
