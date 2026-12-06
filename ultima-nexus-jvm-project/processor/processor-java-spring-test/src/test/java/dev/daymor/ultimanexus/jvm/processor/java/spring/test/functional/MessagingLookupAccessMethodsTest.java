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
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the lookup suite the messaging functional test emitters mix in, servlet and reactive: when it applies,
 * which function it binds and which payloads it hands the suite.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessagingLookupAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String COURIER = "Courier";

    /** The processor name stamped on the generated tests. */
    private static final String PROCESSOR = "processor";

    /** The key property. */
    private static final String REFERENCE = "reference";

    /** The lookup suite's interface name. */
    private static final String SUITE = "FTMessagingBusinessKeyTest";

    /** The function the suite binds. */
    private static final String FUNCTION = "courierFindByBusinessKey";

    /** The save function the suite seeds its row with. */
    private static final String SAVE_FUNCTION = "courierSave";

    @Test
    void shouldBindTheLookupAndTheSaveItSeedsWithWhenServlet() {

        final String emitted = String.valueOf(servlet(entity(ClassName.get(String.class), Set.of(), servletPlan())));

        assertThat(emitted).contains(SUITE)
            .contains("courierSave;courierUpdate;courierDelete;")
            .contains(FUNCTION + '"')
            .contains("OutputDestination output")
            .contains("public OutputDestination getOutput()");
    }

    @Test
    void shouldHandTheSuiteJsonPayloadsOfTheSavedAndAnAbsentKeyWhenServlet() {

        final String emitted = String.valueOf(servlet(entity(ClassName.get(String.class), Set.of(), servletPlan())));

        assertThat(emitted).contains("return \"{\\\"reference\\\":\\\"Sample Reference\\\"}\"")
            .contains("return \"{\\\"reference\\\":\\\"absent-business-key\\\"}\"");
    }

    @Test
    void shouldWriteIntegralKeysUnquoted() {

        final String payload
            = BusinessKeyAccessMethods.keyPayload(entity(ClassName.get(Integer.class), Set.of(), servletPlan()), false);

        assertThat(payload).isEqualTo("{\"reference\":100}");
    }

    @Test
    void shouldBindTheLookupWhenReactive() {

        final String emitted = String.valueOf(reactive(entity(ClassName.get(String.class), Set.of(), reactivePlan())));

        assertThat(emitted).contains(SUITE).contains(FUNCTION).contains(SAVE_FUNCTION);
    }

    @Test
    void shouldNotMixTheSuiteInWhenTheEntityDeclaresNoKey() {

        final EntityMetadata unkeyed = build(BusinessKeyField.NONE, List.of(), servletPlan());

        assertThat(MessagingLookupAccessMethods.applies(unkeyed)).isFalse();
    }

    @Test
    void shouldNotMixTheSuiteInWhenTheSurfaceIsScopedAwayFromTheRead() {

        final EntityMetadata scoped = entity(ClassName.get(String.class), Set.of(CrudOperation.SAVE), servletPlan());

        assertThat(MessagingLookupAccessMethods.applies(scoped)).isFalse();
    }

    @Test
    void shouldNotMixTheSuiteInWhenTheSurfaceDoesNotCarrySaveToSeedWith() {

        final EntityMetadata scoped
            = entity(ClassName.get(String.class), Set.of(CrudOperation.FIND_BY_ID), servletPlan());

        assertThat(MessagingLookupAccessMethods.applies(scoped)).isFalse();
    }

    @Test
    void shouldNotMixTheSuiteInWhenTheKeyCannotBeReproduced() {

        assertThat(MessagingLookupAccessMethods.applies(entity(ClassName.get(UUID.class), Set.of(), servletPlan())))
            .isFalse();
    }

    private static JavaFile servlet(final EntityMetadata metadata) {

        return EntityMessagingFunctionalTestEmitter.emit(metadata, BulkConfig.disabled(), PROCESSOR,
            GenerateTestsConfig.TestProfileConfig.defaults(),
            new RoundDeclarations(List.of(), new FakeSourceEnvironment(), EntityGenerationExtensions.empty()));
    }

    private static JavaFile reactive(final EntityMetadata metadata) {

        return EntityReactiveMessagingFunctionalTestEmitter.emit(metadata, BulkConfig.disabled(), PROCESSOR,
            GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static AdapterPlan servletPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA));
    }

    private static AdapterPlan reactivePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC));
    }

    private static
        EntityMetadata entity(final TypeName keyType, final Set<CrudOperation> scope, final AdapterPlan base) {

        final AdapterPlan plan;

        if (scope.isEmpty()) {

            plan = base;
        } else {

            plan = new AdapterPlan(base.inputs(), base.outputs(), EnumSet.copyOf(scope), BulkDeliverySemantic.ATOMIC);
        }
        return build(BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, keyType))),
            List.of(new PropertyDescriptor(REFERENCE, keyType, List.of(), false, false, false, null)), plan);
    }

    private static EntityMetadata build(
        final BusinessKeyField key, final List<PropertyDescriptor> properties, final AdapterPlan plan) {

        final TypeName uuid = ClassName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE, COURIER, ClassName.get(PACKAGE, COURIER), ClassName.get(PACKAGE, COURIER + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/couriers")
            .persistence("courier", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .businessKey(key)
            .build();
    }
}
