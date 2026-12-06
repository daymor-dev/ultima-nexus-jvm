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

import java.util.function.Consumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits the body-driven bulk message consumers — a {@code SaveAll} /
 * {@code UpdateAll} / {@code DeleteAll} consumer bean per enabled bulk
 * operation plus the shared {@code BulkCommandDispatcher} bean — into a
 * {@code {Entity}MessageConsumers} configuration.
 *
 * <p>
 * A bulk consumer is emitted only when the entity enables the bulk
 * operation, keeps a JPA output (a bulk write must persist), and does not
 * opt out via {@link BulkDeliverySemantic#NONE}. The dispatcher bean
 * resolves the entity's {@code BulkLimits} from the same
 * {@code BulkProperties} the REST controller uses, so the two transports
 * share one safety cap, and binds the declared
 * {@link BulkDeliverySemantic}.
 * </p>
 *
 * <p>
 * The dispatcher restores each message's tenant and checks every item's
 * restricted fields as the configured consumer principal before the batch is
 * written, exactly as the single-item dispatcher does, so a bulk command
 * cannot write a field its single-item peer would refuse.
 * </p>
 *
 * {@snippet :
 *
 * new MessageBulkConsumerEmitter(metadata, bulkConfig).appendTo(typeBuilder, "Order", orderModel, idType);
 * }
 *
 * @author Malcolm Rozé
 * @see    MessageConsumerConfigGenerator
 * @since  0.9.0
 */
final class MessageBulkConsumerEmitter {

    /** Suffix of the generated service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated bulk dispatcher bean name. */
    private static final String BULK_DISPATCHER_BEAN_SUFFIX = "BulkCommandDispatcher";

    /** The bulk-properties parameter the bulk dispatcher bean receives. */
    private static final String BULK_PROPERTIES_PARAM = "bulkProperties";

    /** The resolved-limits expression appended to the bulk-properties parameter. */
    private static final String TO_BULK_LIMITS = ".toBulkLimits()";

    /** The mapper parameter the dispatcher bean receives. */
    private static final String MAPPER_PARAM = "mapper";

    /** The service parameter the dispatcher bean receives. */
    private static final String SERVICE_PARAM = "service";

    /** The dispatcher parameter the consumer beans receive. */
    private static final String DISPATCHER_PARAM = "dispatcher";

    /** The {@code null} literal emitted for a disabled bulk port. */
    private static final String NULL_LITERAL = "null";

    /** The tenant-binder provider parameter the dispatcher bean receives. */
    private static final String TENANT_BINDER_PARAM = "tenantBinder";

    /** Entity metadata supplying the package, names, and id type. */
    private final EntityMetadata metadata;

    /** The resolved bulk configuration scoping the bulk message commands. */
    private final BulkConfig bulkConfig;

    /**
     * Creates an emitter for the entity's bulk message consumers.
     *
     * @param entityMetadata the entity metadata.
     * @param bulk           the resolved bulk configuration.
     */
    MessageBulkConsumerEmitter(final EntityMetadata entityMetadata, final BulkConfig bulk) {

        this.metadata = entityMetadata;
        this.bulkConfig = bulk;
    }

    /**
     * Appends the bulk dispatcher bean and the enabled bulk consumer beans
     * to {@code type}, or nothing when the entity carries no messaging
     * bulk operation.
     *
     * @param type       the configuration class being built.
     * @param simpleName the entity simple name.
     * @param modelType  the generated model type the dispatcher binds.
     * @param idType     the entity id type.
     */
    void appendTo(
        final TypeSpec.Builder type, final String simpleName, final ClassName modelType, final TypeName idType) {

        final boolean saveAll = carriesBulk(BulkOperation.SAVE_ALL);
        final boolean updateAll = carriesBulk(BulkOperation.UPDATE_ALL);
        final boolean deleteAll = carriesBulk(BulkOperation.DELETE_ALL_BY_ID);

        if (!saveAll && !updateAll && !deleteAll) {

            return;
        }
        type.addMethod(bulkDispatcherBean(simpleName, modelType, idType, saveAll, updateAll, deleteAll));

        if (saveAll) {

            type.addMethod(bulkConsumerBean(simpleName, "SaveAll", "saveAllConsumer"));
        }

        if (updateAll) {

            type.addMethod(bulkConsumerBean(simpleName, "UpdateAll", "updateAllConsumer"));
        }

        if (deleteAll) {

            type.addMethod(bulkConsumerBean(simpleName, "DeleteAll", "deleteAllConsumer"));
        }
    }

    private boolean carriesBulk(final BulkOperation operation) {

        return bulkConfig.operations().contains(operation)
            && metadata.adapterPlan().hasJpaOutput()
            && metadata.adapterPlan().bulkDelivery() != BulkDeliverySemantic.NONE;
    }

    private MethodSpec bulkDispatcherBean(
        final String simpleName, final ClassName modelType, final TypeName idType, final boolean saveAll,
        final boolean updateAll, final boolean deleteAll) {

        final ClassName serviceType = ClassName.get(metadata.packageName(), simpleName + SERVICE_SUFFIX);
        final ParameterizedTypeName dispatcherType
            = ParameterizedTypeName.get(SpringEventClassNames.BULK_COMMAND_DISPATCHER, idType.box(), modelType);

        final CodeBlock ports = CodeBlock.of("new $T<>($L, $L, $L)", SpringEventClassNames.BULK_PORTS,
            bulkPortArg(saveAll), bulkPortArg(updateAll), bulkPortArg(deleteAll));
        final CodeBlock policy = policyExpression(bulkConfig, metadata.adapterPlan().bulkDelivery());
        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);
        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(bulkDispatcherBeanName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(dispatcherType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(serviceType, SERVICE_PARAM)
            .addParameter(SpringClassNames.BULK_PROPERTIES, BULK_PROPERTIES_PARAM)
            .addParameter(tenantBinderProvider, TENANT_BINDER_PARAM)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());

        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean
            .addStatement("return new $T<>($N, $T.class, $L, $L,\n$L,\n$L,\n$L)",
                SpringEventClassNames.BULK_COMMAND_DISPATCHER, MAPPER_PARAM, modelType, idParser(idType), ports, policy,
                InboundActingEmission.tenantBinder(TENANT_BINDER_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL),
                fieldAccess.writeChecks(actingRoles))
            .build();
    }

    /**
     * Returns the expression building the {@code BulkDispatchPolicy} of a bulk message dispatcher: the limits the REST
     * controller resolves from the same {@code @Bulk} block, and the declared delivery semantic. The generated binding
     * must declare a {@code BulkProperties} parameter named {@code bulkProperties}.
     *
     * @param  config   the resolved {@code @Bulk} block.
     * @param  delivery the declared delivery semantic.
     * @return          the {@code new BulkDispatchPolicy(...)} expression.
     */
    static CodeBlock policyExpression(final BulkConfig config, final BulkDeliverySemantic delivery) {

        return CodeBlock.of("new $T($L, $T.$L)", SpringEventClassNames.BULK_DISPATCH_POLICY, resolvedLimits(config),
            SpringEventClassNames.BULK_DELIVERY_SEMANTIC, delivery.name());
    }

    private static CodeBlock resolvedLimits(final BulkConfig bulkConfig) {

        if (bulkConfig.hasSafetyOverrides()) {

            return CodeBlock.of("$N.withEntityOverrides($L, $L, $T.$L, $T.$L)$L", BULK_PROPERTIES_PARAM,
                bulkConfig.maxItemsPerRequest(), bulkConfig.maxAffectedRows(), SpringClassNames.BULK_SAFETY,
                bulkConfig.safety().filterRequired().name(), SpringClassNames.BULK_SAFETY,
                bulkConfig.safety().idempotencyRequired().name(), TO_BULK_LIMITS);
        }
        return CodeBlock.of("$N$L", BULK_PROPERTIES_PARAM, TO_BULK_LIMITS);
    }

    private static CodeBlock bulkPortArg(final boolean carried) {

        if (carried) {

            return CodeBlock.of("$N", SERVICE_PARAM);
        }
        return CodeBlock.of(NULL_LITERAL);
    }

    private MethodSpec bulkConsumerBean(
        final String simpleName, final String operationSuffix, final String dispatchMethod) {

        final ParameterizedTypeName dispatcherType = ParameterizedTypeName.get(
            SpringEventClassNames.BULK_COMMAND_DISPATCHER, metadata.idType().box(), DomainTypes.domainOf(metadata));
        final ParameterizedTypeName consumerType = ParameterizedTypeName.get(ClassName.get(Consumer.class),
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE));

        return MethodSpec.methodBuilder(NamingConventions.decapitalize(simpleName) + operationSuffix)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(consumerType)
            .addParameter(ParameterSpec.builder(dispatcherType, DISPATCHER_PARAM).build())
            .addStatement("return $N.$L()", DISPATCHER_PARAM, dispatchMethod)
            .build();
    }

    private String bulkDispatcherBeanName() {

        return NamingConventions.decapitalize(metadata.entitySimpleName()) + BULK_DISPATCHER_BEAN_SUFFIX;
    }

    private static CodeBlock idParser(final TypeName idType) {

        final TypeName boxed = idType.box();

        if (boxed.equals(ClassName.get("java.util", "UUID"))) {

            return CodeBlock.of("$T::fromString", boxed);
        }

        if (boxed.equals(ClassName.get(String.class))) {

            return CodeBlock.of("$T.identity()", ClassName.get("java.util.function", "Function"));
        }
        return CodeBlock.of("$T::valueOf", boxed);
    }
}
