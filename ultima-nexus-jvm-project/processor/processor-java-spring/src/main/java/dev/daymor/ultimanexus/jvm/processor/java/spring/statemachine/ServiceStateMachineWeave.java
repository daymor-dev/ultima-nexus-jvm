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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Weaves a {@code @StateMachine} entity's server-managed state into its
 * generated service.
 *
 * <p>
 * The state of such an entity moves only through its transitions. The service
 * therefore overrides the framework's write-preparation hooks: a create stores
 * the machine's initial state whatever the body carried, and a full
 * replacement carries the stored state over the one the body carried. The
 * hooks run on every create and replace path the service serves — single and
 * bulk, from every transport — before the write guards, so no input reaches
 * the state column except a transition.
 * </p>
 *
 * {@snippet :
 * ServiceStateMachineWeave.addHooks(builder, metadata, domainType, bulkConfig);
 * ServiceStateMachineWeave.addReactiveHooks(reactiveBuilder, metadata, entityType, "outputPort");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ServiceStateMachineWeave {

    /** Name of the hooks' model parameter. */
    private static final String MODEL_PARAM = "model";

    /** Name of the replace hook's identifier parameter. */
    private static final String ID_PARAM = "id";

    /** Name of the replace hook the service overrides. */
    private static final String PREPARE_UPDATE = "prepareUpdate";

    private ServiceStateMachineWeave() {

        // Not instantiable
    }

    /**
     * Adds the blocking hooks the service's write surface reaches: the create
     * hook when it creates, singly or in bulk, and the replace hook when it
     * replaces, singly or in bulk.
     *
     * @param builder    the generated service, which exposes
     *                   {@code getOutputPortFindById()}.
     * @param metadata   the entity metadata.
     * @param domainType the model type the service writes.
     * @param bulkConfig the entity's bulk operations.
     */
    public static void addHooks(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName domainType,
        final BulkConfig bulkConfig) {

        final CrudOperationSet ops = metadata.operations();

        if (ops.hasSave() || bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            addCreateHook(builder, metadata, domainType);
        }

        if (ops.hasUpdateById() || bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            addReplaceHook(builder, metadata, domainType);
        }

        if (CompareAndSetSurface.offeredBy(metadata)) {

            addServerOwnedFields(builder, metadata);
        }
    }

    /**
     * Adds the reactive hooks the service's write surface reaches: the create
     * hook when it creates and the replace hook when it replaces.
     *
     * @param builder         the generated reactive service.
     * @param metadata        the entity metadata.
     * @param domainType      the model type the service writes.
     * @param outputPortField the injected output port the stored row is read
     *                        through.
     */
    public static void addReactiveHooks(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName domainType,
        final String outputPortField) {

        if (metadata.operations().hasSave()) {

            addCreateHook(builder, metadata, domainType);
        }

        if (metadata.operations().hasUpdateById()) {

            addReactiveReplaceHook(builder, metadata, domainType, outputPortField);

            if (metadata.adapterPlan().hasR2dbcOutput()) {

                addServerOwnedFields(builder, metadata);
            }
        }
    }

    /**
     * Adds the {@code serverOwnedFields} override naming the state property, when the entity declares a state
     * machine.
     *
     * <p>
     * A write by field name, {@code updateFieldsByIdIf}, skips the replacement hook that carries the stored
     * state over, so it is refused instead when it names the state: the state still moves only through its
     * transitions.
     * </p>
     *
     * @param builder  the generated service.
     * @param metadata the entity metadata.
     */
    public static void addServerOwnedFields(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        if (!metadata.hasStateMachine()) {

            return;
        }
        builder.addMethod(MethodSpec.methodBuilder("serverOwnedFields")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)))
            .addStatement("return $T.of($S)", SpringClassNames.SET, metadata.stateMachine().stateField())
            .build());
    }

    /**
     * Adds the {@code prepareCreate} override setting the initial state, when
     * the entity declares a state machine.
     *
     * @param builder    the generated service.
     * @param metadata   the entity metadata.
     * @param domainType the model type the service writes.
     */
    public static
        void addCreateHook(final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName domainType) {

        final StateMachineDescriptor stateMachine = metadata.stateMachine();

        if (!metadata.hasStateMachine() || stateMachine.initialState().isEmpty()) {

            return;
        }
        builder.addMethod(MethodSpec.methodBuilder("prepareCreate")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM, Modifier.FINAL).build())
            .addStatement("return $N.toBuilder().$N($T.$N).build()", MODEL_PARAM, stateMachine.stateField(),
                stateMachine.stateType().withoutAnnotations(), stateMachine.initialState())
            .build());
    }

    /**
     * Adds the blocking {@code prepareUpdate} override carrying the stored
     * state over the replacement, when the entity declares a state machine.
     *
     * @param builder    the generated service, which exposes
     *                   {@code getOutputPortFindById()}.
     * @param metadata   the entity metadata.
     * @param domainType the model type the service writes.
     */
    public static
        void addReplaceHook(final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName domainType) {

        if (!metadata.hasStateMachine()) {

            return;
        }
        builder.addMethod(
            replaceHook(metadata, domainType, domainType)
                .addStatement("return getOutputPortFindById().findById($N).map($L).orElse($N)", ID_PARAM,
                    keepStoredState(metadata.stateMachine()), MODEL_PARAM)
                .build());
    }

    /**
     * Adds the reactive {@code prepareUpdate} override carrying the stored
     * state over the replacement, when the entity declares a state machine.
     *
     * @param builder         the generated reactive service.
     * @param metadata        the entity metadata.
     * @param domainType      the model type the service writes.
     * @param outputPortField the injected output port the stored row is read
     *                        through.
     */
    public static void addReactiveReplaceHook(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName domainType,
        final String outputPortField) {

        if (!metadata.hasStateMachine()) {

            return;
        }
        final TypeName publisher
            = ParameterizedTypeName.get(StateMachineClassNames.FLOW.nestedClass("Publisher"), domainType);
        builder.addMethod(
            replaceHook(metadata, domainType, publisher)
                .addStatement("return $T.$N($T.$N($N.findById($N)).next().map($L).defaultIfEmpty($N))",
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactorClassNames.TO_FLUX, outputPortField, ID_PARAM, keepStoredState(metadata.stateMachine()),
                    MODEL_PARAM)
                .build());
    }

    private static MethodSpec.Builder replaceHook(
        final EntityMetadata metadata, final TypeName domainType, final TypeName returnType) {

        return MethodSpec.methodBuilder(PREPARE_UPDATE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM, Modifier.FINAL).build());
    }

    private static CodeBlock keepStoredState(final StateMachineDescriptor stateMachine) {

        return CodeBlock.of("stored -> $N.toBuilder().$N(stored.$N()).build()", MODEL_PARAM, stateMachine.stateField(),
            stateMachine.stateGetterName());
    }
}
