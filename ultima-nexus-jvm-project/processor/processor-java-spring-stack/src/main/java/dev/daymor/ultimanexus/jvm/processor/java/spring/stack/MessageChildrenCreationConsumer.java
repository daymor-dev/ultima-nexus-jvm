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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits the consumer bean that creates a parent together with its children from
 * a broker message.
 *
 * <p>
 * It sits in the child's message-consumer configuration, beside the save
 * consumer, and drives the same use case a REST request does through
 * {@code MessageChildrenCreationDispatcher}: the payload names the parent and its
 * children, the message's tenant is bound, and the configured messaging principal
 * acts for the message.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec bean = new MessageChildrenCreationConsumer(metadata, generator).bean();
 *
 * // spring.cloud.function.definition=ticketWithTasksCreate
 * }
 *
 * @param  metadata  the child entity metadata.
 * @param  generator the creation the consumer drives.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record MessageChildrenCreationConsumer(EntityMetadata metadata, CommandCreation generator) {

    /** The mapper parameter. */
    private static final String MAPPER = "mapper";

    /** The use case parameter. */
    private static final String USE_CASE = "useCase";

    /** The tenant-binder parameter. */
    private static final String TENANT_BINDER = "tenantBinder";

    /**
     * Returns the consumer beans the child's configuration carries for the creations its parents declared.
     *
     * @param  metadata      the child entity metadata.
     * @param  processorName the processor name for {@code @Generated}.
     * @return               the beans, empty when the child serves no message creation.
     */
    static List<MethodSpec> beans(final EntityMetadata metadata, final String processorName) {

        return new ChildrenCreationCoordinator(metadata, processorName, note -> {}).messagingCreations()
            .stream()
            .map(creation -> new MessageChildrenCreationConsumer(metadata, creation).bean())
            .toList();
    }

    /**
     * Returns the consumer bean's name.
     *
     * @return the name, for example {@code ticketWithTasksCreate}.
     */
    String beanName() {

        return NamingConventions.decapitalize(generator.creation().baseName()) + "Create";
    }

    /**
     * Builds the consumer bean.
     *
     * @return the bean method.
     */
    MethodSpec bean() {

        final ParameterizedTypeName consumerType = ParameterizedTypeName.get(ClassName.get(Consumer.class),
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.EVENT_MESSAGE));
        final MethodSpec.Builder bean = MethodSpec.methodBuilder(beanName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(consumerType)
            .addParameter(SpringEventClassNames.INBOUND_EVENT_MESSAGE_MAPPER, MAPPER)
            .addParameter(generator.useCaseType(), USE_CASE)
            .addParameter(ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER,
                SpringEventClassNames.INBOUND_TENANT_BINDER), TENANT_BINDER)
            .addParameter(CommandFieldAccessEmission.validatorsParameter());

        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean.addStatement("return new $T<>($N, $T.class, $N::create,\n$L,\n$L,\n$L).createConsumer()",
            SpringEventClassNames.CHILDREN_MESSAGE_DISPATCHER, MAPPER, generator.commandType(), USE_CASE,
            InboundActingEmission.tenantBinder(TENANT_BINDER, SpringEventClassNames.MESSAGING_PRINCIPAL),
            ChildrenCommandChecks.parent(generator), ChildrenCommandChecks.child(metadata, generator,
                InboundActingEmission.actingRoles(SpringEventClassNames.MESSAGING_PRINCIPAL)))
            .build();
    }
}
