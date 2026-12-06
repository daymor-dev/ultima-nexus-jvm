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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ServiceStateMachineWeave}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceStateMachineWeaveTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The probe entity's simple name. */
    private static final String ENTITY_NAME = "Order";

    /** The probe entity type. */
    private static final ClassName ENTITY = ClassName.get(PACKAGE_NAME, ENTITY_NAME);

    /** The probe entity's identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The generated service's simple name. */
    private static final String SERVICE_NAME = "OrderService";

    /** The state the machine starts in. */
    private static final String DRAFT = "DRAFT";

    /** An empty guard or member value. */
    private static final String EMPTY = "";

    /** The reactive service's injected output port field. */
    private static final String OUTPUT_PORT = "outputPort";

    /** The create hook's method name. */
    private static final String PREPARE_CREATE = "prepareCreate";

    /** The method naming the properties only the server writes. */
    private static final String SERVER_OWNED_FIELDS = "serverOwnedFields";

    /** The replace hook's method name. */
    private static final String PREPARE_UPDATE = "prepareUpdate";

    @Test
    void shouldSetInitialStateWhenPreparingCreate() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addCreateHook(service, metadata(stateMachine()), ENTITY);

        assertThat(render(service)).contains("public Order prepareCreate(final Order model)")
            .contains("return model.toBuilder().status(OrderStatus.DRAFT).build();");
    }

    @Test
    void shouldCarryStoredStateOverWhenPreparingBlockingReplacement() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addReplaceHook(service, metadata(stateMachine()), ENTITY);

        assertThat(render(service)).contains("public Order prepareUpdate(final UUID id, final Order model)")
            .contains("return getOutputPortFindById().findById(id).map(stored -> "
                + "model.toBuilder().status(stored.getStatus()).build()).orElse(model);");
    }

    @Test
    void shouldCarryStoredStateOverWhenPreparingReactiveReplacement() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addReactiveReplaceHook(service, metadata(stateMachine()), ENTITY, OUTPUT_PORT);

        assertThat(render(service))
            .contains("public Flow.Publisher<Order> prepareUpdate(final UUID id, final Order model)")
            .contains("ReactorFlow.toFlux(outputPort.findById(id)).next()")
            .contains(".defaultIfEmpty(model)");
    }

    @Test
    void shouldAddBothBlockingHooksWhenServiceCreatesAndReplaces() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addHooks(service, metadata(stateMachine()), ENTITY, BulkConfig.disabled());

        assertThat(service.build().methodSpecs).extracting(method -> method.name)
            .containsExactly(PREPARE_CREATE, PREPARE_UPDATE, SERVER_OWNED_FIELDS);
    }

    @Test
    void shouldAddBothReactiveHooksWhenServiceCreatesAndReplaces() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addReactiveHooks(service, metadata(stateMachine()), ENTITY, OUTPUT_PORT);

        assertThat(service.build().methodSpecs).extracting(method -> method.name)
            .containsExactly(PREPARE_CREATE, PREPARE_UPDATE);
    }

    @Test
    void shouldNameTheStateAsServerOwnedInReactiveServiceWithRelationalStore() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addReactiveHooks(service, r2dbcMetadata(), ENTITY, OUTPUT_PORT);

        assertThat(service.build().methodSpecs).extracting(method -> method.name)
            .containsExactly(PREPARE_CREATE, PREPARE_UPDATE, SERVER_OWNED_FIELDS);
    }

    @Test
    void shouldRefuseFieldWritesNamingTheStateWhenEntityDeclaresStateMachine() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);

        ServiceStateMachineWeave.addServerOwnedFields(service, metadata(stateMachine()));

        // A write by field name skips the replacement hook that keeps the stored state, so the state must be
        // named as the server's: the transitions stay the only way it moves.
        assertThat(render(service)).contains("public Set<String> serverOwnedFields()")
            .contains("return Set.of(\"status\");");
    }

    @Test
    void shouldEmitNothingWhenEntityDeclaresNoStateMachine() {

        final TypeSpec.Builder service = TypeSpec.classBuilder(SERVICE_NAME);
        final EntityMetadata plain = metadata(StateMachineDescriptor.NONE);

        ServiceStateMachineWeave.addCreateHook(service, plain, ENTITY);
        ServiceStateMachineWeave.addReplaceHook(service, plain, ENTITY);
        ServiceStateMachineWeave.addServerOwnedFields(service, plain);

        assertThat(service.build().methodSpecs).isEmpty();
    }

    private static StateMachineDescriptor stateMachine() {

        return new StateMachineDescriptor("status", ClassName.get(PACKAGE_NAME, "OrderStatus"), false,
            List.of(new TransitionDescriptor(DRAFT, "submit", "SUBMITTED", EMPTY, null)));
    }

    private static EntityMetadata r2dbcMetadata() {

        return baseBuilder(stateMachine())
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }

    private static EntityMetadata metadata(final StateMachineDescriptor stateMachine) {

        return baseBuilder(stateMachine).build();
    }

    private static EntityMetadataBuilder baseBuilder(final StateMachineDescriptor stateMachine) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ENTITY, ENTITY)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", EMPTY), PersistenceConfig.EMPTY)
            .stateMachine(stateMachine);
    }

    private static String render(final TypeSpec.Builder service) {

        return JavaFile.builder(PACKAGE_NAME, service.build()).build().toString().replaceAll("\\s+", " ");
    }
}
