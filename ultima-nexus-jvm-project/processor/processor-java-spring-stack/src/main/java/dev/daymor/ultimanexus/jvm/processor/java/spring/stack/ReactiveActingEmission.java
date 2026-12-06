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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits how a generated reactive message-driven binding acts as its configured principal while a patch or bulk
 * command runs: the {@code ReactiveInboundActing} the dispatcher is constructed with.
 *
 * <p>
 * The binding receives the optional tenant binder, the optional reactive principal binder and the optional configured
 * {@code MessagingPrincipal}, and acts as the role-less principal when they are absent, exactly as the generated
 * action functions do. An entity whose rows belong to a subject also receives the declared ownership registry and
 * acts in the ownership scope of that principal, which the dispatcher hands to every scope-taking port.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveActingEmission.addParameters(bean, metadata);
 *
 * CodeBlock acting = ReactiveActingEmission.expression(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveActingEmission {

    /** The tenant-binder provider parameter name. */
    static final String TENANT_BINDER_PARAM = "tenantBinder";

    /** The ownership-registry parameter name an owned entity's binding receives. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    private ReactiveActingEmission() {

        // Not instantiable
    }

    /**
     * Adds the providers {@link #expression} reads to a binding method.
     *
     * @param method   the bean method builder.
     * @param metadata the entity metadata.
     */
    static void addParameters(final MethodSpec.Builder method, final EntityMetadata metadata) {

        method.addParameter(
            ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_TENANT_BINDER),
            TENANT_BINDER_PARAM);
        method.addParameter(
            ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER,
                ReactiveStackClassNames.REACTIVE_INBOUND_PRINCIPAL_BINDER),
            InboundActingEmission.PRINCIPAL_BINDER_PARAM);
        method.addParameter(
            ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.MESSAGING_PRINCIPAL),
            InboundActingEmission.PRINCIPAL_PARAM);

        if (metadata.owned()) {

            method.addParameter(ReactiveStackClassNames.OWNERSHIP_REGISTRY, REGISTRY_PARAM);
        }
    }

    /**
     * Returns the {@code new ReactiveInboundActing(...)} expression.
     *
     * @param  metadata the entity metadata.
     * @return          the expression.
     */
    static CodeBlock expression(final EntityMetadata metadata) {

        final CodeBlock principal = CodeBlock.of("$N.getIfAvailable($T::anonymous)",
            InboundActingEmission.PRINCIPAL_PARAM, SpringEventClassNames.MESSAGING_PRINCIPAL);
        final CodeBlock base
            = CodeBlock.of("$N.getIfAvailable($T::noop),\n$N.getIfAvailable($T::noop),\n$L", TENANT_BINDER_PARAM,
                SpringEventClassNames.INBOUND_TENANT_BINDER, InboundActingEmission.PRINCIPAL_BINDER_PARAM,
                ReactiveStackClassNames.REACTIVE_INBOUND_PRINCIPAL_BINDER, principal);

        if (!metadata.owned()) {

            return CodeBlock.of("new $T($L)", ReactiveStackClassNames.REACTIVE_INBOUND_ACTING, base);
        }
        return CodeBlock.of("new $T($L,\n$T.of($N.policyFor($S).orElseThrow(), $L))",
            ReactiveStackClassNames.REACTIVE_INBOUND_ACTING, base, ReactiveStackClassNames.INBOUND_OWNERSHIP_SCOPE,
            REGISTRY_PARAM, metadata.entitySimpleName(), principal);
    }
}
