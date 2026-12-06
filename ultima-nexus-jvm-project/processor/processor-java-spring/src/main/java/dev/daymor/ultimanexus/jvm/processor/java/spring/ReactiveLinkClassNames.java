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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * The four framework types a generated reactive link surface implements.
 *
 * {@snippet :
 *
 * builder.addSuperinterface(ReactiveLinkClassNames.REACTIVE_CONTROLLER_LINK);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveLinkTypes
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class ReactiveLinkClassNames {

    /** {@code ReactiveServiceLink} — the reactive link service. */
    public static final ClassName REACTIVE_SERVICE_LINK
        = ClassName.get(Packages.WEBFLUX_SERVICE, "ReactiveServiceLink");

    /** {@code ReactiveOutputPortLink} — the reactive link output port. */
    public static final ClassName REACTIVE_OUTPUT_PORT_LINK
        = ClassName.get(Packages.OUTPUT_PORT, "ReactiveOutputPortLink");

    /** {@code ReactiveInputPortLink} — the reactive link input port. */
    public static final ClassName REACTIVE_INPUT_PORT_LINK
        = ClassName.get(Packages.INPUT_PORT, "ReactiveInputPortLink");

    /** {@code ReactiveControllerLink} — the reactive link controller. */
    public static final ClassName REACTIVE_CONTROLLER_LINK
        = ClassName.get(Packages.WEBFLUX_REST, "ReactiveControllerLink");

    /** The link service of an owned target, narrowing each link to the caller's scope over it. */
    public static final ClassName REACTIVE_SERVICE_LINK_OWNED
        = ClassName.get(Packages.WEBFLUX_SERVICE, "ReactiveServiceLinkOwned");

    /** The link output port of an owned target, answering whether a target is in scope. */
    public static final ClassName REACTIVE_OWNED_LINK_PORT
        = ClassName.get(Packages.OUTPUT_PORT, "ReactiveOutputPortLinkOwned");

    /** {@code OwnershipScope} — the rows of an owned type a caller may reach. */
    public static final ClassName OWNERSHIP_SCOPE = ClassName.get(Packages.CONTRACT_SECURITY, "OwnershipScope");

    /** {@code ReactiveOwnedController} — resolves a controller's scope from an ownership policy. */
    public static final ClassName REACTIVE_OWNED_CONTROLLER
        = ClassName.get(Packages.WEBFLUX_REST, "ReactiveOwnedController");

    /** {@code ReactiveScopeResolver} — resolves a caller's scope on the reactive stack. */
    public static final ClassName REACTIVE_SCOPE_RESOLVER
        = ClassName.get(Packages.SECURITY_REACTIVE, "ReactiveScopeResolver");

    /** {@code OwnershipPolicy} — what an owned type declared. */
    public static final ClassName OWNERSHIP_POLICY = ClassName.get(Packages.CONTRACT_SECURITY, "OwnershipPolicy");

    /** {@code OwnershipRegistry} — every owned type's policy, by name. */
    public static final ClassName OWNERSHIP_REGISTRY = ClassName.get(Packages.CONTRACT_SECURITY, "OwnershipRegistry");

    private ReactiveLinkClassNames() {

        // Not instantiable
    }

    /** Package name constants, nested so the outer constants may refer to them. */
    static final class Packages {

        /** The {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service} package. */
        static final String WEBFLUX_SERVICE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service";

        /** The {@code dev.daymor.ultimanexus.jvm.application.port.output.reactive} package. */
        static final String OUTPUT_PORT = "dev.daymor.ultimanexus.jvm.application.port.output.reactive";

        /** The {@code dev.daymor.ultimanexus.jvm.application.port.input.reactive} package. */
        static final String INPUT_PORT = "dev.daymor.ultimanexus.jvm.application.port.input.reactive";

        /** The {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest} package. */
        static final String WEBFLUX_REST = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

        /** The {@code dev.daymor.ultimanexus.jvm.application.contract.security} package. */
        static final String CONTRACT_SECURITY = "dev.daymor.ultimanexus.jvm.application.contract.security";

        /** The {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive} package. */
        static final String SECURITY_REACTIVE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive";

        private Packages() {

            // Not instantiable
        }
    }
}
