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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * The request/reply function bean of an entity's lookup by business key over messaging, on the blocking and the
 * reactive stack.
 *
 * <p>
 * Messaging carries commands and no read, so the lookup is the one request/reply on the transport: a function bean
 * named {@code <entity>FindByBusinessKey} that takes a {@code LookupRequest} and answers a {@code LookupReply} on its
 * output binding. It reads through the entity's service, the use case every other transport calls, as the configured
 * messaging principal under the request's tenant, so the read scope is the one a read by id has. It is carried unless
 * the messaging surface is scoped with {@code operations} to a set that leaves out {@code FIND_BY_ID}, the read of one
 * row, which is the operation name that scopes it.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec bean = MessageLookupBeans.blocking(metadata).orElseThrow();
 *
 * // @Bean Function<Message<LookupRequest>, Message<LookupReply>> courierFindByBusinessKey(...)
 * }
 *
 * @author Malcolm Rozé
 * @see    MessageConsumerConfigGenerator
 * @see    ReactiveMessageConsumerConfigGenerator
 * @since  0.9.0
 */
final class MessageLookupBeans {

    /** The bean-name suffix of the lookup function. */
    static final String SUFFIX = "FindByBusinessKey";

    /** The serializer parameter. */
    private static final String SERIALIZER = "serializer";

    /** The service parameter. */
    private static final String SERVICE = "service";

    /** The tenant-binder parameter of the blocking bean. */
    private static final String TENANT_BINDER = "tenantBinder";

    /** The local variable holding the key. */
    private static final String KEY = "key";

    /** The lambda parameter of the key reader. */
    private static final String MODEL = "model";

    /** The local variable holding the reactive acting context. */
    private static final String ACTING = "acting";

    private MessageLookupBeans() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's messaging surface carries the lookup.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity declares a business key and the surface is not scoped away from
     *                  reads.
     */
    static boolean carried(final EntityMetadata metadata) {

        return metadata.hasBusinessKey() && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.FIND_BY_ID);
    }

    /**
     * Returns the name of the function bean, which is also the name of its bindings.
     *
     * @param  metadata the entity metadata.
     * @return          the bean name.
     */
    static String beanName(final EntityMetadata metadata) {

        return NamingConventions.decapitalize(metadata.entitySimpleName()) + SUFFIX;
    }

    /**
     * Builds the blocking function bean.
     *
     * @param  metadata the entity metadata, whose lookup is carried.
     * @return          the bean method.
     */
    static MethodSpec blocking(final EntityMetadata metadata) {

        final ClassName model = DomainTypes.domainOf(metadata);
        final TypeName key = metadata.businessKey().keyType().box();
        final ParameterizedTypeName binderProvider
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER);

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(beanName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(ParameterizedTypeName.get(ClassName.get(Function.class), message(), reply()))
            .addParameter(serializerType(), SERIALIZER)
            .addParameter(serviceType(metadata), SERVICE)
            .addParameter(binderProvider, TENANT_BINDER);
        InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
        return bean
            .addStatement("return new $T<$T, $T>($N, $T.class, $L, $S, $N, $L).function()",
                SpringEventClassNames.MESSAGE_LOOKUP_DISPATCHER, key, model, SERIALIZER, model, keyReader(metadata),
                entityType(metadata), SERVICE,
                InboundActingEmission.tenantBinder(TENANT_BINDER, SpringEventClassNames.MESSAGING_PRINCIPAL))
            .build();
    }

    /**
     * Builds the reactive function bean.
     *
     * @param  metadata the entity metadata, whose lookup is carried.
     * @return          the bean method.
     */
    static MethodSpec reactive(final EntityMetadata metadata) {

        final ClassName model = DomainTypes.domainOf(metadata);
        final TypeName key = metadata.businessKey().keyType().box();
        final ParameterizedTypeName flux = ParameterizedTypeName.get(ReactorClassNames.FLUX, message());
        final ParameterizedTypeName replies = ParameterizedTypeName.get(ReactorClassNames.FLUX,
            ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.LOOKUP_REPLY));

        final MethodSpec.Builder bean = MethodSpec.methodBuilder(beanName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.BEAN)
            .returns(ParameterizedTypeName.get(ClassName.get(Function.class), flux, replies))
            .addParameter(serializerType(), SERIALIZER)
            .addParameter(serviceType(metadata), SERVICE);
        ReactiveActingEmission.addParameters(bean, metadata);

        final CodeBlock lookup;

        if (metadata.owned()) {

            lookup
                = CodeBlock.of("$N -> $N.findByBusinessKey($N.scope().orElseThrow(), $N)", KEY, SERVICE, ACTING, KEY);
        } else {

            lookup = CodeBlock.of("$N -> $N.findByBusinessKey($N)", KEY, SERVICE, KEY);
        }
        return bean
            .addStatement("final $T $N = $L", ReactiveStackClassNames.REACTIVE_INBOUND_ACTING, ACTING,
                ReactiveActingEmission.expression(metadata))
            .addStatement("return new $T<$T, $T>($N, $T.class, $L, $S, $L, $N).function()",
                ReactiveStackClassNames.REACTIVE_MESSAGE_LOOKUP_DISPATCHER, key, model, SERIALIZER, model,
                keyReader(metadata), entityType(metadata), lookup, ACTING)
            .build();
    }

    private static ClassName serviceType(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "Service");
    }

    private static String entityType(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + "Entity";
    }

    private static ParameterizedTypeName message() {

        return ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.LOOKUP_REQUEST);
    }

    private static ParameterizedTypeName reply() {

        return ParameterizedTypeName.get(SpringEventClassNames.SPRING_MESSAGE, SpringEventClassNames.LOOKUP_REPLY);
    }

    private static ParameterizedTypeName serializerType() {

        return ParameterizedTypeName.get(SpringEventClassNames.BASE_SERIALIZER, ClassName.get(String.class));
    }

    // Reads the key off the model the request payload is read into; a key the payload leaves out reads as null, which
    // the dispatcher refuses.
    private static CodeBlock keyReader(final EntityMetadata metadata) {

        final ClassName domain = DomainTypes.domainOf(metadata);
        final BusinessKeyField key = metadata.businessKey();

        if (!key.isCompound()) {

            final BusinessKeyField.Component only = key.components().getFirst();
            return CodeBlock.of("$N -> $N.$N()", MODEL, MODEL,
                DomainTypes.readAccessor(metadata, domain, only.fieldName(), only.type()));
        }
        // Plain lines, not statements: the block is nested in the dispatcher's constructor statement.
        final CodeBlock.Builder body = CodeBlock.builder().add("$N -> {\n", MODEL).indent();

        for (final BusinessKeyField.Component component: key.components()) {

            if (!component.type().isPrimitive()) {

                body.add("if ($N.$N() == null) {\n", MODEL,
                    DomainTypes.readAccessor(metadata, domain, component.fieldName(), component.type()))
                    .indent()
                    .add("return null;\n")
                    .unindent()
                    .add("}\n");
            }
        }
        body.add("final $T<$T, $T> $N = new $T<>();\n", Map.class, String.class, Object.class, KEY,
            LinkedHashMap.class);

        for (final BusinessKeyField.Component component: key.components()) {

            body.add("$N.put($S, $N.$N());\n", KEY, component.fieldName(), MODEL,
                DomainTypes.readAccessor(metadata, domain, component.fieldName(), component.type()));
        }
        return body.add("return $N;\n", KEY).unindent().add("}").build();
    }
}
