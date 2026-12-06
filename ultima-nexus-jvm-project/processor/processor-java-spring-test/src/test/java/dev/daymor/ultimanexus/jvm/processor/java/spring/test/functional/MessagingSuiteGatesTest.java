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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for when {@link MessagingSuiteGates#eventsCarried(EntityMetadata)}
 * adds the {@code @Events} suite to a message-driven entity's functional test.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessagingSuiteGatesTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String BULLETIN = "Bulletin";

    /** The save operation name. */
    private static final String SAVE_OP = "SAVE";

    /** The update-by-id operation name. */
    private static final String UPDATE_OP = "UPDATE_BY_ID";

    /** The find-by-id operation name. */
    private static final String FIND_OP = "FIND_BY_ID";

    /** Assertion label: the blocking suite's gate stays closed for a reactive entity. */
    private static final String NOT_BLOCKING = "not the blocking suite";

    @Test
    void shouldCarryEventsSuiteWhenPersistingEntityPublishesEveryLifecycleEvent() {

        final EntityMetadata metadata = bulletinWith(CrudOperationSet.all(), EnumSet.allOf(EventOperation.class));

        assertThat(MessagingSuiteGates.eventsCarried(metadata)).isTrue();
    }

    @Test
    void shouldNotCarryEventsSuiteWhenEntityPublishesOnlyCreated() {

        final EntityMetadata metadata = bulletinWith(CrudOperationSet.all(), EnumSet.of(EventOperation.CREATED));

        assertThat(MessagingSuiteGates.eventsCarried(metadata)).isFalse();
    }

    @Test
    void shouldNotCarryEventsSuiteWhenDeleteIsNotExposed() {

        final CrudOperationSet withoutDelete = CrudOperationSet.of(SAVE_OP, FIND_OP, UPDATE_OP);

        final EntityMetadata metadata = bulletinWith(withoutDelete, EnumSet.allOf(EventOperation.class));

        assertThat(MessagingSuiteGates.eventsCarried(metadata)).isFalse();
    }

    @Test
    void shouldCarryReactiveWriteLifecycleWhenReactiveEntityExposesSaveUpdateAndDelete() {

        final EntityMetadata metadata
            = reactiveBulletinWith(CrudOperationSet.all(), EnumSet.noneOf(EventOperation.class));

        assertThat(MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)).isTrue();
        assertThat(MessagingSuiteGates.reactiveEventsCarried(metadata)).as("no events published").isFalse();
        assertThat(MessagingSuiteGates.writeLifecycleCarried(metadata)).as(NOT_BLOCKING).isFalse();
    }

    @Test
    void shouldNotCarryReactiveWriteLifecycleWhenDeleteIsNotExposed() {

        final CrudOperationSet withoutDelete = CrudOperationSet.of(SAVE_OP, FIND_OP, UPDATE_OP);

        final EntityMetadata metadata = reactiveBulletinWith(withoutDelete, EnumSet.allOf(EventOperation.class));

        assertThat(MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)).isFalse();
        assertThat(MessagingSuiteGates.reactiveEventsCarried(metadata)).isFalse();
    }

    @Test
    void shouldCarryReactiveEventsSuiteWhenReactiveEntityPublishesEveryLifecycleEvent() {

        final EntityMetadata metadata
            = reactiveBulletinWith(CrudOperationSet.all(), EnumSet.allOf(EventOperation.class));

        assertThat(MessagingSuiteGates.reactiveEventsCarried(metadata)).isTrue();
        assertThat(MessagingSuiteGates.eventsCarried(metadata)).as(NOT_BLOCKING).isFalse();
    }

    @Test
    void shouldNotCarryReactiveEventsSuiteWhenDeletedSnapshotCannotBeLoaded() {

        final CrudOperationSet withoutFind = CrudOperationSet.of(SAVE_OP, UPDATE_OP, "DELETE_BY_ID");

        final EntityMetadata metadata = reactiveBulletinWith(withoutFind, EnumSet.allOf(EventOperation.class));

        assertThat(MessagingSuiteGates.reactiveWriteLifecycleCarried(metadata)).isTrue();
        assertThat(MessagingSuiteGates.reactiveEventsCarried(metadata)).isFalse();
    }

    private static
        EntityMetadata reactiveBulletinWith(final CrudOperationSet operations, final Set<EventOperation> events) {

        return metadataOf(operations, events,
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC)));
    }

    private static EntityMetadata bulletinWith(final CrudOperationSet operations, final Set<EventOperation> events) {

        return metadataOf(operations, events,
            new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA)));
    }

    private static EntityMetadata metadataOf(
        final CrudOperationSet operations, final Set<EventOperation> events, final AdapterPlan plan) {

        final TypeName uuid = ClassName.get(UUID.class);
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(),
            new EventsConfig(true, events, EventDeliveryPhase.AFTER_COMMIT, false, false));
        return EntityMetadata.builder()
            .naming(PACKAGE, BULLETIN, ClassName.get(PACKAGE, BULLETIN), ClassName.get(PACKAGE, BULLETIN + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(operations, "/bulletins")
            .persistence("bulletin", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .adapterPlan(plan)
            .build();
    }
}
