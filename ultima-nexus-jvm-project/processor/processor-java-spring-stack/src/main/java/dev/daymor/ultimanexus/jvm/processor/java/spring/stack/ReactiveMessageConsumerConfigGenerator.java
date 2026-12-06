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
import java.util.function.Function;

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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ReactiveMessagingCarriage;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Generates the {@code {Entity}ReactiveMessageConsumers}
 * {@code @Configuration} that drives an entity's reactive write use cases
 * from inbound broker messages.
 *
 * <p>
 * The reactive peer of {@link MessageConsumerConfigGenerator}: emitted
 * when the entity carries the reactive messaging input adapter (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasReactiveMessagingInput()}).
 * It registers a {@code ReactiveMessageCommandDispatcher} bound to the
 * entity's reactive service plus one
 * {@code Function<Flux<Message<EventMessage>>, Mono<Void>>} bean per
 * enabled write operation, each delegating to the dispatcher. A reactive
 * {@code Function} returning {@code Mono<Void>} is the idiomatic Spring
 * Cloud Stream binding for a non-blocking consumer. A refused or failing
 * message is logged and skipped inside the function, so the binding keeps
 * its subscriber and the next message is consumed; the binder's retry and
 * dead-letter handling applies to imperative handlers only. The function beans are bound to broker
 * destinations through {@code spring.cloud.function.definition}, so Kafka
 * or RabbitMQ is a runtime binder choice rather than anything named in the
 * generated code.
 * </p>
 *
 * <p>
 * The entity's merge patch and its body-driven bulk operations ({@code @Bulk}) are carried too, by a
 * {@code ReactivePatchCommandDispatcher} and a {@code ReactiveBulkCommandDispatcher} bean and their function beans
 * ({@code {entity}Patch}, {@code {entity}SaveAll}, {@code {entity}UpdateAll}, {@code {entity}DeleteAll}), each emitted
 * only when the reactive service offers the operation. A soft-deleting, restorable entity also gets a
 * {@code {entity}Restore} function, which brings a soft-deleted row back by the id the message carries.
 * </p>
 *
 * <p>
 * An entity whose rows belong to a subject ({@code @OwnedBy}) is driven through the scope-taking ports with the
 * scope of the configured {@code MessagingPrincipal}: nothing ambient survives Reactor, so the scope is passed to
 * every write as an argument, and a message changes only that principal's rows.
 * </p>
 *
 * <p>
 * Every command - save, update, delete and restore as well as patch, bulk and the actions - runs through a
 * {@code ReactiveInboundActing} built from the optional tenant binder, the optional reactive principal binder and the
 * configured {@code MessagingPrincipal}: the principal is written to the Reactor context of the command's own
 * subscription, so an audit stamp or a history revision records it rather than nobody.
 * </p>
 *
 * <p>
 * An entity with write-restricted fields also receives the configured
 * {@code MessagingPrincipal}, whose roles decide which of those fields an
 * inbound message may supply.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveMessageConsumerConfigGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @Configuration
 * // public class OrderReactiveMessageConsumers {
 * //
 * //     @Bean
 * //     public ReactiveMessageCommandDispatcher<UUID, Order> orderCommandDispatcher(
 * //             InboundEventMessageMapper mapper, OrderService service,
 * //             ObjectProvider<InboundTenantBinder> tenantBinder,
 * //             ObjectProvider<ReactiveInboundPrincipalBinder> principalBinder,
 * //             ObjectProvider<MessagingPrincipal> principal) {
 * //         return new ReactiveMessageCommandDispatcher<>(mapper, Order.class, UUID::fromString,
 * //             new ReactiveWritePorts<>(service, service, service),
 * //             new ReactiveInboundActing(tenantBinder.getIfAvailable(...), principalBinder.getIfAvailable(...),
 * //                 principal.getIfAvailable(MessagingPrincipal::anonymous)),
 * //             CommandFieldAccess.<Order>none());
 * //     }
 * //
 * //     @Bean
 * //     public Function<Flux<Message<EventMessage>>, Mono<Void>> orderSave(
 * //             ReactiveMessageCommandDispatcher<UUID, Order> dispatcher) {
 * //         return dispatcher.saveFunction();
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class ReactiveMessageConsumerConfigGenerator {

    /** Simple name suffix of the generated configuration class. */
    private static final String CONFIG_SUFFIX = "ReactiveMessageConsumers";

    /** Suffix of the generated reactive service the dispatcher binds to. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Suffix of the generated dispatcher bean name. */
    private static final String DISPATCHER_BEAN_SUFFIX = "CommandDispatcher";

    /** The bean name + parameter the function beans receive. */
    private static final String DISPATCHER_PARAM = "dispatcher";

    /** The mapper parameter the dispatcher bean receives. */
    private static final String MAPPER_PARAM = "mapper";

    /** The service parameter the dispatcher bean receives. */
    private static final String SERVICE_PARAM = "service";

    /** The tenant-binder provider parameter the dispatcher bean receives. */
    private static final String TENANT_BINDER_PARAM = "tenantBinder";

    /** The action use-case parameter an action function bean receives. */
    private static final String USE_CASE_PARAM = "useCase";

    /** The restore command's suffix; its port is bundled only when carried, so other entities keep their ports. */
    private static final String RESTORE = "Restore";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The {@code null} literal emitted for a disabled operation port. */
    private static final String NULL_LITERAL = "null";

    /** The function-bean body delegating to the dispatcher's function method. */
    private static final String RETURN_FUNCTION = "return $N.$L()";

    /** Entity metadata supplying the package, names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** The resolved bulk configuration scoping the bulk message commands. */
    private final BulkConfig bulkConfig;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the entity's reactive messaging-input
     * configuration.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public ReactiveMessageConsumerConfigGenerator(final EntityMetadata entityMetadata, final String processor) {

        this(entityMetadata, BulkConfig.disabled(), processor);
    }

    /**
     * Creates a generator for the entity's reactive messaging-input configuration, including the body-driven bulk
     * functions the entity's {@code @Bulk} block enables.
     *
     * @param entityMetadata the entity metadata.
     * @param bulk           the resolved bulk configuration.
     * @param processor      the canonical processor name written to {@code @Generated}.
     */
    public ReactiveMessageConsumerConfigGenerator(
        final EntityMetadata entityMetadata, final BulkConfig bulk, final String processor) {

        this.metadata = entityMetadata;
        this.bulkConfig = bulk;
        this.processorName = processor;
    }

    /**
     * Generates the reactive messaging-input configuration class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final String simpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final TypeName idType = metadata.idType();
        final ClassName modelType = DomainTypes.domainOf(metadata);
        final ClassName serviceType = ClassName.get(packageName, simpleName + SERVICE_SUFFIX);
        final ParameterizedTypeName dispatcherType = ParameterizedTypeName
            .get(ReactiveStackClassNames.REACTIVE_MESSAGE_COMMAND_DISPATCHER, idType.box(), modelType);

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName + CONFIG_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.CONFIGURATION)
            .addAnnotation(generatedAnnotation())
            .addMethod(dispatcherBean(idType, modelType, serviceType, dispatcherType));

        for (final Command command: commands()) {

            if (command.carried()) {

                type.addMethod(functionBean(functionBeanName(simpleName, command.suffix()), command.functionMethod(),
                    dispatcherType));
            }
        }

        if (MessageLookupBeans.carried(metadata)) {

            type.addMethod(MessageLookupBeans.reactive(metadata));
        }
        new ReactiveMessagePatchEmitter(metadata).appendTo(type, modelType, idType);
        new ReactiveMessageBulkEmitter(metadata, bulkConfig).appendTo(type, modelType, idType);
        appendActionFunctions(type, simpleName);
        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void appendActionFunctions(final TypeSpec.Builder type, final String simpleName) {

        if (!metadata.hasActions()) {

            return;
        }
        final ActionNaming naming = new ActionNaming(metadata);

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (action.isMessagingCommand()) {

                type.addMethod(actionFunctionBean(simpleName, action, naming));
            }
        }
    }

    private MethodSpec actionFunctionBean(
        final String simpleName, final ActionDescriptor action, final ActionNaming naming) {

        final ParameterizedTypeName tenantBinderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);
        final ParameterizedTypeName principalBinderProvider = ParameterizedTypeName
            .get(SpringClassNames.OBJECT_PROVIDER, ReactiveStackClassNames.REACTIVE_INBOUND_PRINCIPAL_BINDER);
        final ParameterizedTypeName principalProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.MESSAGING_PRINCIPAL);

        return functionBeanSignature(functionBeanName(simpleName, NamingConventions.capitalize(action.methodName())))
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(naming.useCaseType(action), USE_CASE_PARAM)
            .addParameter(tenantBinderProvider, TENANT_BINDER_PARAM)
            .addParameter(principalBinderProvider, InboundActingEmission.PRINCIPAL_BINDER_PARAM)
            .addParameter(principalProvider, InboundActingEmission.PRINCIPAL_PARAM)
            .addStatement(
                "return new $T<>($N, $T.class, $N::invoke, $N.getIfAvailable($T::noop),\n"
                    + "$N.getIfAvailable($T::noop), $N.getIfAvailable($T::anonymous)).function($S)",
                ReactiveStackClassNames.REACTIVE_ACTION_COMMAND_DISPATCHER, MAPPER_PARAM, naming.commandType(action),
                USE_CASE_PARAM, TENANT_BINDER_PARAM, SpringEventClassNames.INBOUND_TENANT_BINDER,
                InboundActingEmission.PRINCIPAL_BINDER_PARAM, ReactiveStackClassNames.REACTIVE_INBOUND_PRINCIPAL_BINDER,
                InboundActingEmission.PRINCIPAL_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL, action.methodName())
            .build();
    }

    static MethodSpec.Builder functionBeanSignature(final String beanName) {

        final ParameterizedTypeName messageType
            = ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE);
        final ParameterizedTypeName fluxType = ParameterizedTypeName.get(ReactorClassNames.FLUX, messageType);
        final ParameterizedTypeName monoVoid
            = ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class));

        return MethodSpec.methodBuilder(beanName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(ParameterizedTypeName.get(ClassName.get(Function.class), fluxType, monoVoid));
    }

    private MethodSpec dispatcherBean(
        final TypeName idType, final ClassName modelType, final ClassName serviceType,
        final ParameterizedTypeName dispatcherType) {

        final CodeBlock ports = CodeBlock.join(commands().stream()
            .filter(command -> command.carried() || !RESTORE.equals(command.suffix()))
            .map(Command::portArg)
            .toList(), ", ");
        final CommandFieldAccessEmission fieldAccess = new CommandFieldAccessEmission(metadata, modelType);

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(dispatcherBeanName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(dispatcherType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER_PARAM)
            .addParameter(serviceType, SERVICE_PARAM)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());
        ReactiveActingEmission.addParameters(bean, metadata);
        final CodeBlock actingRoles = InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL);

        return bean
            .addStatement("return new $T<>($N, $T.class, $L, new $T<>($L),\n$L,\n$L)",
                ReactiveStackClassNames.REACTIVE_MESSAGE_COMMAND_DISPATCHER, MAPPER_PARAM, modelType, idParser(idType),
                portsType(), ports, ReactiveActingEmission.expression(metadata), fieldAccess.writeChecks(actingRoles))
            .build();
    }

    private ClassName portsType() {

        if (metadata.owned()) {

            return ReactiveStackClassNames.REACTIVE_OWNED_WRITE_PORTS;
        }
        return ReactiveStackClassNames.REACTIVE_WRITE_PORTS;
    }

    private MethodSpec functionBean(
        final String beanName, final String functionMethod, final ParameterizedTypeName dispatcherType) {

        return functionBeanSignature(beanName)
            .addParameter(ParameterSpec.builder(dispatcherType, DISPATCHER_PARAM).build())
            .addStatement(RETURN_FUNCTION, DISPATCHER_PARAM, functionMethod)
            .build();
    }

    private List<Command> commands() {

        return List.of(new Command("Save", "saveFunction", metadata.operations().exposesSave()),
            new Command("Update", "updateFunction", metadata.operations().hasUpdateById()),
            new Command("Delete", "deleteFunction", metadata.operations().hasDeleteById()),
            new Command(RESTORE, "restoreFunction", ReactiveMessagingCarriage.carriesRestore(metadata)));
    }

    static CodeBlock idParser(final TypeName idType) {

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

    static String functionBeanName(final String simpleName, final String operation) {

        return NamingConventions.decapitalize(simpleName) + operation;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private record Command(String suffix, String functionMethod, boolean carried) {

        private CodeBlock portArg() {

            if (carried) {

                return CodeBlock.of("$N", SERVICE_PARAM);
            }
            return CodeBlock.of(NULL_LITERAL);
        }
    }
}
