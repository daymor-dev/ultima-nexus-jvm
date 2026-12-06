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

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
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
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for when the {@link ReactiveServiceEventWeave} publishes from the
 * reactive service, and when it leaves publishing to the output adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceEventWeaveTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String PULSE = "Pulse";

    /** The property naming the probe entity's owner. */
    private static final String OWNER = "courier";

    /** The probe entity's table. */
    private static final String TABLE = "pulse";

    /** The generated service's simple name. */
    private static final String PULSE_SERVICE = PULSE + "Service";

    @Test
    void shouldPublishFromServiceWhenEntityPersistsOverR2dbc() {

        final ReactiveServiceEventWeave weave = new ReactiveServiceEventWeave(pulseWith(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC))));

        assertThat(weave.needsPublisher()).isTrue();
    }

    @Test
    void shouldLeavePublishingToOutputAdapterWhenStoreFreeMessagingRelaysEachWrite() {

        final ReactiveServiceEventWeave weave
            = new ReactiveServiceEventWeave(pulseWith(new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST),
                EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE))));
        final TypeSpec.Builder service = TypeSpec.classBuilder(PULSE_SERVICE);

        weave.addEventOverrides(service);

        assertThat(weave.needsPublisher() || !service.build().methodSpecs.isEmpty())
            .as("the relaying output adapter publishes each change, so the service must not")
            .isFalse();
    }

    @Test
    void shouldPublishUpdatedOnlyForConditionalWriteThatMatched() {

        final ReactiveServiceEventWeave weave = new ReactiveServiceEventWeave(pulseWith(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC))));
        final TypeSpec.Builder service = TypeSpec.classBuilder(PULSE_SERVICE);

        weave.addEventOverrides(service);

        // The publish hangs off the write's element: an empty result -- the row no longer matched --
        // reaches no flatMap, so no event announces a change that did not happen.
        assertThat(service.build().toString())
            .contains("ReactiveServiceUpdateByIdIf.super.updateByIdIf(id, expected, model)")
            .contains("new com.example.event.PulseUpdatedEvent(saved)");
    }

    @Test
    void shouldPublishUpdatedOnlyForFieldWriteThatMatched() {

        final ReactiveServiceEventWeave weave = new ReactiveServiceEventWeave(pulseWith(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC))));
        final TypeSpec.Builder service = TypeSpec.classBuilder(PULSE_SERVICE);

        weave.addEventOverrides(service);

        assertThat(service.build().toString())
            .contains("ReactiveServiceUpdateByIdIf.super.updateFieldsByIdIf(id, expected, model, fields)");
    }

    @Test
    void shouldPublishFromScopedFieldWriteWhenEntityIsOwned() {

        final ReactiveServiceEventWeave weave = new ReactiveServiceEventWeave(ownedPulse());
        final TypeSpec.Builder service = TypeSpec.classBuilder(PULSE_SERVICE);

        weave.addEventOverrides(service);

        assertThat(service.build().toString())
            .contains("ReactiveServiceUpdateByIdIfOwned.super.updateFieldsByIdIf(scope, id, expected, model, fields)");
    }

    @Test
    void shouldPublishFromScopedWritesWhenEntityIsOwned() {

        final ReactiveServiceEventWeave weave = new ReactiveServiceEventWeave(ownedPulse());
        final TypeSpec.Builder service = TypeSpec.classBuilder(PULSE_SERVICE);

        weave.addEventOverrides(service);

        // The owned endpoints call the scope-taking writes, and the owned service implements only their
        // interfaces: weaving the unscoped ones would not compile and would publish nothing.
        assertThat(service.build().toString()).contains("ReactiveServiceSaveOwned.super.save(scope, model)")
            .contains("ReactiveServiceWriteByIdOwned.super.updateById(scope, id, model)")
            .contains("ReactiveServiceUpdateByIdIfOwned.super.updateByIdIf(scope, id, expected, model)")
            .contains("ReactiveServiceWriteByIdOwned.super.deleteById(scope, id)")
            .doesNotContain("ReactiveServiceUpdateById.super");
    }

    private static EntityMetadata ownedPulse() {

        final TypeName uuid = ClassName.get(UUID.class);
        final List<PropertyDescriptor> owner
            = List.of(new PropertyDescriptor(OWNER, ClassName.get(String.class), List.of(), false, false, false, null));

        return base(uuid, owner)
            .persistence(TABLE, SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false,
                    new OwnershipConfig(true, OWNER, List.of(), true, "", "")),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }

    private static EntityMetadata pulseWith(final AdapterPlan plan) {

        return base(ClassName.get(UUID.class), List.of())
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static EntityMetadataBuilder base(final TypeName uuid, final List<PropertyDescriptor> properties) {

        final EventsConfig events = new EventsConfig(true, EnumSet.allOf(EventOperation.class),
            EventDeliveryPhase.AFTER_COMMIT, false, false);
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), events);

        return EntityMetadata.builder()
            .naming(PACKAGE, PULSE, ClassName.get(PACKAGE, PULSE), ClassName.get(PACKAGE, PULSE + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/pulses")
            .dtoContext(context);
    }
}
