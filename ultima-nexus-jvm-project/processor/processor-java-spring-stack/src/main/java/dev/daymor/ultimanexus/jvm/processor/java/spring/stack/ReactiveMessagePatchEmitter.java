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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ReactiveMessagingCarriage;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits the reactive patch function - a {@code ReactivePatchCommandDispatcher} bean plus one
 * {@code Function<Flux<Message<EventMessage>>, Mono<Void>>} bean - into an {@code {Entity}ReactiveMessageConsumers}
 * configuration, the peer of the blocking {@code patchConsumer}.
 *
 * <p>
 * The patch function is emitted only when the entity exposes a patch, persists through R2DBC and has not left the
 * patch out of the operations its messaging input carries. The dispatcher drives the reactive service's patch use case
 * with the entity's generated {@code PatchApplier} and the partial body type that applier merges from, checks the
 * rebuilt model as a patch as the configured principal - a restricted field it carries is refused, while the
 * constraints of a whole model, which would refuse a field the patch leaves out, do not apply to it - and acts as that
 * principal in the message's tenant and, for an owned entity, in the principal's ownership scope.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveMessagePatchEmitter(metadata).appendTo(typeBuilder, orderModel, idType);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMessageConsumerConfigGenerator
 * @since  0.9.0
 */
final class ReactiveMessagePatchEmitter {

    /** Suffix of the generated reactive service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated per-entity patch applier the dispatcher binds to. */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /** Suffix of the dispatcher bean name. */
    private static final String DISPATCHER_BEAN_SUFFIX = "PatchCommandDispatcher";

    /** Suffix of the function bean name. */
    private static final String FUNCTION_BEAN_SUFFIX = "Patch";

    /** The mapper parameter the dispatcher bean receives. */
    private static final String MAPPER_PARAM = "mapper";

    /** The service parameter the dispatcher bean receives. */
    private static final String SERVICE_PARAM = "service";

    /** The patch-applier parameter the dispatcher bean receives. */
    private static final String PATCH_APPLIER_PARAM = "patchApplier";

    /** The dispatcher parameter the function bean receives. */
    private static final String DISPATCHER_PARAM = "dispatcher";

    /** Entity metadata supplying the package, names and the operation set. */
    private final EntityMetadata metadata;

    /**
     * Creates an emitter for the entity's reactive patch function.
     *
     * @param entityMetadata the entity metadata.
     */
    ReactiveMessagePatchEmitter(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Appends the patch dispatcher bean and the patch function bean to {@code type}, or nothing when the patch is not
     * carried.
     *
     * @param type      the configuration class being built.
     * @param modelType the generated model type the dispatcher binds.
     * @param idType    the entity id type.
     */
    void appendTo(final TypeSpec.Builder type, final ClassName modelType, final TypeName idType) {

        if (!ReactiveMessagingCarriage.carriesPatch(metadata)) {

            return;
        }
        final ParameterizedTypeName dispatcherType = ParameterizedTypeName
            .get(ReactiveStackClassNames.REACTIVE_PATCH_COMMAND_DISPATCHER, idType.box(), modelType);
        type.addMethod(dispatcherBean(modelType, idType, dispatcherType));
        type.addMethod(ReactiveMessageConsumerConfigGenerator
            .functionBeanSignature(ReactiveMessageConsumerConfigGenerator.functionBeanName(metadata.entitySimpleName(),
                FUNCTION_BEAN_SUFFIX))
            .addParameter(ParameterSpec.builder(dispatcherType, DISPATCHER_PARAM).build())
            .addStatement("return $N.function()", DISPATCHER_PARAM)
            .build());
    }

    private MethodSpec dispatcherBean(
        final ClassName modelType, final TypeName idType, final ParameterizedTypeName dispatcherType) {

        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);
        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final ClassName applierType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + PATCH_APPLIER_SUFFIX);

        final MethodSpec.Builder bean = MethodSpec
            .methodBuilder(NamingConventions.decapitalize(metadata.entitySimpleName()) + DISPATCHER_BEAN_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(dispatcherType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(serviceType, SERVICE_PARAM)
            .addParameter(applierType, PATCH_APPLIER_PARAM)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());
        ReactiveActingEmission.addParameters(bean, metadata);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL);

        return bean
            .addStatement("return new $T<>($N, $T.class, $L, $N,\nnew $T<>($N, $T.class),\n$L,\n$L)",
                ReactiveStackClassNames.REACTIVE_PATCH_COMMAND_DISPATCHER, MAPPER_PARAM, modelType,
                ReactiveMessageConsumerConfigGenerator.idParser(idType), SERVICE_PARAM, SpringClassNames.PATCH_BINDING,
                PATCH_APPLIER_PARAM, PatchApplierGenerator.partialType(metadata),
                ReactiveActingEmission.expression(metadata), fieldAccess.writeChecks(actingRoles))
            .build();
    }
}
