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
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits the reactive body-driven bulk functions - a {@code SaveAll}, {@code UpdateAll} and {@code DeleteAll} function
 * bean per enabled bulk operation plus the shared {@code ReactiveBulkCommandDispatcher} bean - into an
 * {@code {Entity}ReactiveMessageConsumers} configuration, the peer of {@link MessageBulkConsumerEmitter}.
 *
 * <p>
 * A bulk function is emitted only when {@link ReactiveMessagingCarriage} says the entity carries it: it enables the
 * bulk operation, exposes the single-row operation the reactive service builds it on, persists through R2DBC and does
 * not opt out via {@code BulkDeliverySemantic.NONE}.
 * The dispatcher bean resolves the entity's {@code BulkLimits} from the same {@code BulkProperties} the reactive REST
 * controller uses, so the two transports share one safety cap, and binds the declared {@code BulkDeliverySemantic}. An
 * owned entity receives the scope-taking ports and acts in its principal's ownership scope.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveMessageBulkEmitter(metadata, bulkConfig).appendTo(typeBuilder, orderModel, idType);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMessageConsumerConfigGenerator
 * @since  0.9.0
 */
final class ReactiveMessageBulkEmitter {

    /** Suffix of the generated reactive service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the bulk dispatcher bean name. */
    private static final String DISPATCHER_BEAN_SUFFIX = "BulkCommandDispatcher";

    /** The mapper parameter the dispatcher bean receives. */
    private static final String MAPPER_PARAM = "mapper";

    /** The service parameter the dispatcher bean receives. */
    private static final String SERVICE_PARAM = "service";

    /** The bulk-properties parameter the dispatcher bean receives. */
    private static final String BULK_PROPERTIES_PARAM = "bulkProperties";

    /** The dispatcher parameter the function beans receive. */
    private static final String DISPATCHER_PARAM = "dispatcher";

    /** The {@code null} literal emitted for a disabled bulk port. */
    private static final String NULL_LITERAL = "null";

    /** Entity metadata supplying the package, names and the operation set. */
    private final EntityMetadata metadata;

    /** The resolved bulk configuration scoping the bulk message commands. */
    private final BulkConfig bulkConfig;

    /**
     * Creates an emitter for the entity's reactive bulk functions.
     *
     * @param entityMetadata the entity metadata.
     * @param bulk           the resolved bulk configuration.
     */
    ReactiveMessageBulkEmitter(final EntityMetadata entityMetadata, final BulkConfig bulk) {

        this.metadata = entityMetadata;
        this.bulkConfig = bulk;
    }

    /**
     * Appends the bulk dispatcher bean and the enabled bulk function beans to {@code type}, or nothing when the
     * entity carries no reactive messaging bulk operation.
     *
     * @param type      the configuration class being built.
     * @param modelType the generated model type the dispatcher binds.
     * @param idType    the entity id type.
     */
    void appendTo(final TypeSpec.Builder type, final ClassName modelType, final TypeName idType) {

        final boolean saveAll = ReactiveMessagingCarriage.carriesSaveAll(metadata, bulkConfig);
        final boolean updateAll = ReactiveMessagingCarriage.carriesUpdateAll(metadata, bulkConfig);
        final boolean deleteAll = ReactiveMessagingCarriage.carriesDeleteAll(metadata, bulkConfig);

        if (!saveAll && !updateAll && !deleteAll) {

            return;
        }
        final ParameterizedTypeName dispatcherType = ParameterizedTypeName
            .get(ReactiveStackClassNames.REACTIVE_BULK_COMMAND_DISPATCHER, idType.box(), modelType);
        type.addMethod(dispatcherBean(modelType, idType, dispatcherType, saveAll, updateAll, deleteAll));

        if (saveAll) {

            type.addMethod(functionBean("SaveAll", "saveAllFunction", dispatcherType));
        }

        if (updateAll) {

            type.addMethod(functionBean("UpdateAll", "updateAllFunction", dispatcherType));
        }

        if (deleteAll) {

            type.addMethod(functionBean("DeleteAll", "deleteAllFunction", dispatcherType));
        }
    }

    private MethodSpec dispatcherBean(
        final ClassName modelType, final TypeName idType, final ParameterizedTypeName dispatcherType,
        final boolean saveAll, final boolean updateAll, final boolean deleteAll) {

        final ClassName serviceType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);
        final ClassName portsType;

        if (metadata.owned()) {

            portsType = ReactiveStackClassNames.REACTIVE_OWNED_BULK_PORTS;
        } else {

            portsType = ReactiveStackClassNames.REACTIVE_BULK_PORTS;
        }
        final CodeBlock ports
            = CodeBlock.of("new $T<>($L, $L, $L)", portsType, portArg(saveAll), portArg(updateAll), portArg(deleteAll));

        final MethodSpec.Builder bean = MethodSpec
            .methodBuilder(NamingConventions.decapitalize(metadata.entitySimpleName()) + DISPATCHER_BEAN_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(dispatcherType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(serviceType, SERVICE_PARAM)
            .addParameter(SpringClassNames.BULK_PROPERTIES, BULK_PROPERTIES_PARAM)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());
        ReactiveActingEmission.addParameters(bean, metadata);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL);

        return bean
            .addStatement("return new $T<>($N, $T.class, $L, $L,\n$L,\n$L,\n$L)",
                ReactiveStackClassNames.REACTIVE_BULK_COMMAND_DISPATCHER, MAPPER_PARAM, modelType,
                ReactiveMessageConsumerConfigGenerator.idParser(idType), ports,
                MessageBulkConsumerEmitter.policyExpression(bulkConfig, metadata.adapterPlan().bulkDelivery()),
                ReactiveActingEmission.expression(metadata), fieldAccess.writeChecks(actingRoles))
            .build();
    }

    private static CodeBlock portArg(final boolean carried) {

        if (carried) {

            return CodeBlock.of("$N", SERVICE_PARAM);
        }
        return CodeBlock.of(NULL_LITERAL);
    }

    private MethodSpec functionBean(
        final String operationSuffix, final String functionMethod, final ParameterizedTypeName dispatcherType) {

        return ReactiveMessageConsumerConfigGenerator
            .functionBeanSignature(
                ReactiveMessageConsumerConfigGenerator.functionBeanName(metadata.entitySimpleName(), operationSuffix))
            .addParameter(ParameterSpec.builder(dispatcherType, DISPATCHER_PARAM).build())
            .addStatement("return $N.$L()", DISPATCHER_PARAM, functionMethod)
            .build();
    }
}
