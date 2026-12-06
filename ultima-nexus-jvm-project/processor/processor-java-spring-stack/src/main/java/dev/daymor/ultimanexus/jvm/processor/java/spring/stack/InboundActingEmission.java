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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Emits how a generated command-line or message-driven binding acts as its
 * configured principal while a command runs.
 *
 * <p>
 * A command or message carries no signed-in user, so the binding's tenant
 * binder is wrapped to also bind the configured principal into the security
 * context for the command's duration — the context the ownership scope reads.
 * The principal and the binder that installs it are optional beans: without
 * them the binding acts as the role-less principal and binds nothing.
 * </p>
 *
 * {@snippet :
 *
 * InboundActingEmission.addParameters(bean, SpringEventClassNames.MESSAGING_PRINCIPAL);
 *
 * CodeBlock binder = InboundActingEmission.tenantBinder("tenantBinder", SpringEventClassNames.MESSAGING_PRINCIPAL);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InboundActingEmission {

    /** The principal-binder provider parameter name. */
    static final String PRINCIPAL_BINDER_PARAM = "principalBinder";

    /** The configured-principal provider parameter name. */
    static final String PRINCIPAL_PARAM = "principal";

    private InboundActingEmission() {

        // Not instantiable
    }

    /**
     * Adds the two providers {@link #tenantBinder} reads to a binding method.
     *
     * @param method        the bean method or constructor builder.
     * @param principalType the configured principal's type.
     */
    static void addParameters(final MethodSpec.Builder method, final ClassName principalType) {

        method.addParameter(
            ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, SpringEventClassNames.INBOUND_PRINCIPAL_BINDER),
            PRINCIPAL_BINDER_PARAM);
        method.addParameter(ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, principalType),
            PRINCIPAL_PARAM);
    }

    /**
     * Returns the expression of the tenant binder that also acts as the
     * configured principal.
     *
     * @param  tenantBinderParam the tenant-binder provider parameter name.
     * @param  principalType     the configured principal's type.
     * @return                   the expression.
     */
    static CodeBlock tenantBinder(final String tenantBinderParam, final ClassName principalType) {

        return CodeBlock.of(
            "$N.getIfAvailable($T::noop).actingAs($N.getIfAvailable($T::noop), $N.getIfAvailable($T::anonymous))",
            tenantBinderParam, SpringEventClassNames.INBOUND_TENANT_BINDER, PRINCIPAL_BINDER_PARAM,
            SpringEventClassNames.INBOUND_PRINCIPAL_BINDER, PRINCIPAL_PARAM, principalType);
    }

    /**
     * Returns the expression of the roles the binding writes as.
     *
     * @param  principalType the configured principal's type.
     * @return               the expression.
     */
    static CodeBlock actingRoles(final ClassName principalType) {

        return CodeBlock.of("$N.getIfAvailable($T::anonymous).roles()", PRINCIPAL_PARAM, principalType);
    }
}
