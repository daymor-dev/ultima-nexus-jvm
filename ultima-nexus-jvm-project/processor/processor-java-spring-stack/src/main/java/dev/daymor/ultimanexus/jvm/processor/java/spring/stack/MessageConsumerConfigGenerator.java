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

import java.util.List;
import java.util.function.Consumer;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Generates the {@code {Entity}MessageConsumers} {@code @Configuration}
 * that drives an entity's write use cases from inbound broker messages.
 *
 * <p>
 * Emitted only when the entity carries the messaging input adapter (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasMessagingInput()}).
 * It registers a {@code MessageCommandDispatcher} bound to the entity's
 * service plus one {@code Consumer<Message<EventMessage>>} bean per
 * enabled write operation, each delegating to the dispatcher. The
 * consumer beans are bound to broker destinations through Spring Cloud
 * Stream's {@code spring.cloud.function.definition}, so the concrete
 * broker (Kafka or RabbitMQ) is a runtime binder choice rather than
 * anything named in the generated code.
 * </p>
 *
 * <p>
 * Each consumer also receives the configured {@code MessagingPrincipal} and
 * acts as it while a message is handled: the principal is bound into the
 * security context, so an {@code @OwnedBy} entity is read and written in its
 * scope, and the dispatcher checks each inbound model's restricted fields as
 * that principal before writing it, so a message can supply such a field only
 * when the consumer's configured principal holds one of its roles.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new MessageConsumerConfigGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @Configuration
 * // public class OrderMessageConsumers {
 * //
 * //     @Bean
 * //     public MessageCommandDispatcher<UUID, Order> orderCommandDispatcher(
 * //             InboundEventMessageMapper mapper, OrderService service,
 * //             ObjectProvider<InboundTenantBinder> tenantBinder) {
 * //         return new MessageCommandDispatcher<>(mapper, Order.class, UUID::fromString,
 * //             new WritePorts<>(service, service, service, null, null), null,
 * //             tenantBinder.getIfAvailable(InboundTenantBinder::noop), CommandFieldAccess.<Order>none());
 * //     }
 * //
 * //     @Bean
 * //     public Consumer<Message<EventMessage>> orderSave(MessageCommandDispatcher<UUID, Order> dispatcher) {
 * //         return message -> dispatcher.onSave(message.getPayload());
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class MessageConsumerConfigGenerator {

    /** Simple name suffix of the generated configuration class. */
    private static final String CONFIG_SUFFIX = "MessageConsumers";

    /** Suffix of the generated service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated composite-key type for a link relationship. */
    private static final String COMPOSITE_KEY_SUFFIX = "Id";

    /** Bean-name suffix of the per-relationship link consumer. */
    private static final String LINK_SUFFIX = "Link";

    /** Bean-name suffix of the per-relationship unlink consumer. */
    private static final String UNLINK_SUFFIX = "Unlink";

    /** Dispatch-method name returning the link consumer. */
    private static final String LINK_CONSUMER_METHOD = "linkConsumer";

    /** Dispatch-method name returning the unlink consumer. */
    private static final String UNLINK_CONSUMER_METHOD = "unlinkConsumer";

    /** Suffix of the generated dispatcher bean name. */
    private static final String DISPATCHER_BEAN_SUFFIX = "CommandDispatcher";

    /** The bean name + parameter the consumer beans receive. */
    private static final String DISPATCHER_PARAM = "dispatcher";

    /** The mapper parameter the dispatcher bean receives. */
    private static final String MAPPER_PARAM = "mapper";

    /** The service parameter the dispatcher bean receives. */
    private static final String SERVICE_PARAM = "service";

    /** The action use-case parameter an action consumer bean receives. */
    private static final String USE_CASE_PARAM = "useCase";

    /** The per-entity patch-applier parameter the dispatcher bean receives when patch is carried. */
    private static final String PATCH_APPLIER_PARAM = "patchApplier";

    /** Suffix of the generated per-entity patch applier the dispatcher binds to. */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /** The optional tenant-binder provider parameter the dispatcher bean receives. */
    private static final String TENANT_BINDER_PARAM = "tenantBinder";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The {@code null} literal emitted for a disabled operation port. */
    private static final String NULL_LITERAL = "null";

    /** The consumer-bean body delegating to the dispatcher's dispatch method. */
    private static final String RETURN_DISPATCH = "return $N.$L()";

    /** Entity metadata supplying the package, names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** The resolved bulk configuration scoping the bulk message commands. */
    private final BulkConfig bulkConfig;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the entity's messaging-input
     * configuration.
     *
     * @param entityMetadata the entity metadata.
     * @param bulk           the resolved bulk configuration.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public MessageConsumerConfigGenerator(
        final EntityMetadata entityMetadata, final BulkConfig bulk, final String processor) {

        this.metadata = entityMetadata;
        this.bulkConfig = bulk;
        this.processorName = processor;
    }

    /**
     * Generates the messaging-input configuration class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final String simpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final TypeName idType = metadata.idType();
        final ClassName modelType = DomainTypes.domainOf(metadata);
        final ClassName serviceType = ClassName.get(packageName, simpleName + SERVICE_SUFFIX);
        final ParameterizedTypeName dispatcherType
            = ParameterizedTypeName.get(SpringEventClassNames.MESSAGE_COMMAND_DISPATCHER, idType.box(), modelType);

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName + CONFIG_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.CONFIGURATION)
            .addAnnotation(generatedAnnotation())
            .addMethod(dispatcherBean(idType, modelType, serviceType, dispatcherType));

        for (final Command command: commands()) {

            if (command.carried()) {

                type.addMethod(consumerBean(consumerBeanName(simpleName, command.suffix()), command.dispatchMethod(),
                    dispatcherType));
            }
        }

        if (MessageLookupBeans.carried(metadata)) {

            type.addMethod(MessageLookupBeans.blocking(metadata));
        }
        MessageChildrenCreationConsumer.beans(metadata, processorName).forEach(type::addMethod);
        appendActionConsumers(type, simpleName);
        appendLinkConsumers(type, simpleName);
        appendBulkConsumers(type, simpleName, modelType, idType);

        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void appendLinkConsumers(final TypeSpec.Builder type, final String simpleName) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            final RelationshipDescriptor rel = property.relationship();

            if (rel.type() == RelationshipDescriptor.Type.MANY_TO_MANY && rel.link() && !rel.joinTable()) {

                type.addMethod(linkConsumerBean(simpleName, property, rel, LINK_SUFFIX, LINK_CONSUMER_METHOD));
                type.addMethod(linkConsumerBean(simpleName, property, rel, UNLINK_SUFFIX, UNLINK_CONSUMER_METHOD));
            }
        }
    }

    private MethodSpec linkConsumerBean(
        final String simpleName, final PropertyDescriptor property, final RelationshipDescriptor rel,
        final String beanSuffix, final String dispatchMethod) {

        final String targetSimple = rel.targetSourceType().simpleName();
        final String prefix = simpleName + targetSimple;
        final ClassName serviceType = ClassName.get(metadata.packageName(), prefix + SERVICE_SUFFIX);
        final ClassName compositeKeyType = ClassName.get(metadata.packageName(), prefix + COMPOSITE_KEY_SUFFIX);
        final ClassName ownerEntity = metadata.entityTypeName();
        final ClassName targetEntity = rel.targetEntityType();
        final CodeBlock idParser = idParser(metadata.idType());

        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);
        final ParameterizedTypeName consumerType = ParameterizedTypeName.get(ClassName.get(Consumer.class),
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE));

        final String beanName
            = consumerBeanName(simpleName, NamingConventions.capitalize(property.fieldName()) + beanSuffix);

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(beanName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(consumerType)
            .addParameter(serviceType, SERVICE_PARAM)
            .addParameter(tenantBinderProvider, TENANT_BINDER_PARAM);
        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean
            .addStatement(
                "return new $T<>($N, $L, $L, ownerId -> $T.builder().id(ownerId).build(),"
                    + " targetId -> $T.builder().id(targetId).build(), $T::new, $L).$L()",
                SpringEventClassNames.LINK_COMMAND_DISPATCHER, SERVICE_PARAM, idParser, idParser, ownerEntity,
                targetEntity, compositeKeyType,
                InboundActingEmission.tenantBinder(TENANT_BINDER_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL),
                dispatchMethod)
            .build();
    }

    private void appendBulkConsumers(
        final TypeSpec.Builder type, final String simpleName, final ClassName modelType, final TypeName idType) {

        new MessageBulkConsumerEmitter(metadata, bulkConfig).appendTo(type, simpleName, modelType, idType);
    }

    private void appendActionConsumers(final TypeSpec.Builder type, final String simpleName) {

        if (!metadata.hasActions()) {

            return;
        }
        final ActionNaming naming = new ActionNaming(metadata);

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (action.isMessagingCommand()) {

                type.addMethod(actionConsumerBean(simpleName, action, naming));
            }
        }
    }

    private MethodSpec actionConsumerBean(
        final String simpleName, final ActionDescriptor action, final ActionNaming naming) {

        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);
        final ParameterizedTypeName consumerType = ParameterizedTypeName.get(ClassName.get(Consumer.class),
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE));

        final String actionSuffix = NamingConventions.capitalize(action.methodName());

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(consumerBeanName(simpleName, actionSuffix))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(consumerType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(naming.useCaseType(action), USE_CASE_PARAM)
            .addParameter(tenantBinderProvider, TENANT_BINDER_PARAM);
        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean.addStatement("return new $T<>($N, $T.class, $N, $L).consumer()",
            SpringEventClassNames.ACTION_COMMAND_DISPATCHER, MAPPER_PARAM, naming.commandType(action), USE_CASE_PARAM,
            InboundActingEmission.tenantBinder(TENANT_BINDER_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL)).build();
    }

    private MethodSpec dispatcherBean(
        final TypeName idType, final ClassName modelType, final ClassName serviceType,
        final ParameterizedTypeName dispatcherType) {

        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);

        final List<Command> commands = commands();
        final CodeBlock ports = CodeBlock.join(commands.stream().map(Command::portArg).toList(), ", ");
        final boolean carriesPatch = carriesPatch();
        CodeBlock applierArg = CodeBlock.of(NULL_LITERAL);

        if (carriesPatch) {

            applierArg = CodeBlock.of("new $T<>($N, $T.class)", SpringClassNames.PATCH_BINDING, PATCH_APPLIER_PARAM,
                PatchApplierGenerator.partialType(metadata));
        }

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(dispatcherBeanName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(dispatcherType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(serviceType, SERVICE_PARAM);

        if (carriesPatch) {

            bean.addParameter(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + PATCH_APPLIER_SUFFIX),
                PATCH_APPLIER_PARAM);
        }

        bean.addParameter(tenantBinderProvider, TENANT_BINDER_PARAM);
        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);
        bean.addParameter(CommandFieldAccessEmission.validatorsParameter());

        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean
            .addStatement("return new $T<>($N, $T.class, $L, new $T<>($L), $L, $L,\n$L)",
                SpringEventClassNames.MESSAGE_COMMAND_DISPATCHER, MAPPER_PARAM, modelType, idParser(idType),
                SpringEventClassNames.MESSAGE_WRITE_PORTS, ports, applierArg,
                InboundActingEmission.tenantBinder(TENANT_BINDER_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL),
                fieldAccess.writeChecks(actingRoles))
            .build();
    }

    private List<Command> commands() {

        final boolean restore = metadata.restorable() && metadata.operations().hasDeleteById();
        return List.of(
            new Command("Save", "saveConsumer", carries(CrudOperation.SAVE, metadata.operations().exposesSave())),
            new Command("Update", "updateConsumer",
                carries(CrudOperation.UPDATE_BY_ID, metadata.operations().hasUpdateById())),
            new Command("Delete", "deleteConsumer",
                carries(CrudOperation.DELETE_BY_ID, metadata.operations().hasDeleteById())),
            new Command("Restore", "restoreConsumer", restore), new Command("Patch", "patchConsumer", carriesPatch()));
    }

    private boolean carriesPatch() {

        return metadata.operations().hasPatchById()
            && metadata.adapterPlan().hasJpaOutput()
            && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.PATCH_BY_ID);
    }

    private boolean carries(final CrudOperation operation, final boolean enabledOnCore) {

        return enabledOnCore && metadata.adapterPlan().carriesMessagingOperation(operation);
    }

    private MethodSpec consumerBean(
        final String beanName, final String dispatchMethod, final ParameterizedTypeName dispatcherType) {

        final ParameterizedTypeName consumerType = ParameterizedTypeName.get(ClassName.get(Consumer.class),
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE));

        return MethodSpec.methodBuilder(beanName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(consumerType)
            .addParameter(ParameterSpec.builder(dispatcherType, DISPATCHER_PARAM).build())
            .addStatement(RETURN_DISPATCH, DISPATCHER_PARAM, dispatchMethod)
            .build();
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

    private String dispatcherBeanName() {

        return NamingConventions.decapitalize(metadata.entitySimpleName()) + DISPATCHER_BEAN_SUFFIX;
    }

    private static String consumerBeanName(final String simpleName, final String operation) {

        return NamingConventions.decapitalize(simpleName) + operation;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private record Command(String suffix, String dispatchMethod, boolean carried) {

        private CodeBlock portArg() {

            if (carried) {

                return CodeBlock.of("$N", SERVICE_PARAM);
            }
            return CodeBlock.of(NULL_LITERAL);
        }
    }
}
