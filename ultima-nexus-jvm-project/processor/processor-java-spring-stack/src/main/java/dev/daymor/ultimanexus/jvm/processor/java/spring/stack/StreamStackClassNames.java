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

/**
 * Centralises the {@code (package, simple-name)} pairs the change-feed
 * stream controller generator emits, so no generator carries an inline
 * framework type string.
 *
 * @author Malcolm Rozé
 * @see    StreamControllerClassGenerator
 * @since  0.9.0
 */
final class StreamStackClassNames {

    /** The change-feed web-transport controller-base package. */
    private static final String STREAM_WEB_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream";

    /** The reactive change-feed web-transport controller-base package. */
    private static final String STREAM_WEBFLUX_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.stream";

    /** The security-contract package. */
    private static final String SECURITY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The reactive security package. */
    private static final String SECURITY_REACTIVE_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive";

    /** The change-feed contract package. */
    private static final String CHANGEFEED_CONTRACT_PACKAGE
        = "dev.daymor.ultimanexus.jvm.application.contract.changefeed";

    /** The tenancy-contract package. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The Server-Sent Events change-feed controller base the generated controller implements. */
    static final ClassName MVC_CONTROLLER_STREAM = ClassName.get(STREAM_WEB_PACKAGE, "MvcControllerStream");

    /** The reactive change-feed controller base a WebFlux application's generated controller implements. */
    static final ClassName REACTIVE_CONTROLLER_STREAM
        = ClassName.get(STREAM_WEBFLUX_PACKAGE, "ReactiveControllerStream");

    /** The registry of declared entity ownership the stream narrows an owned entity by. */
    static final ClassName OWNERSHIP_REGISTRY = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipRegistry");

    /** The servlet resolver of the caller's ownership scope. */
    static final ClassName OWNERSHIP_RESOLVER = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipResolver");

    /** The reactive resolver of the caller's ownership scope. */
    static final ClassName REACTIVE_SCOPE_RESOLVER = ClassName.get(SECURITY_REACTIVE_PACKAGE, "ReactiveScopeResolver");

    /** The change-feed port the generated controller subscribes to. */
    static final ClassName CHANGE_FEED_PORT = ClassName.get(CHANGEFEED_CONTRACT_PACKAGE, "ChangeFeedPort");

    /** The current-tenant seam scoping the stream. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    private StreamStackClassNames() {

        // Not instantiable
    }
}
