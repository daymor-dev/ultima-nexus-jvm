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
 * The framework types the generated audit-history artefacts reference.
 *
 * <p>
 * Centralises the package and simple name of every type emitted into a
 * generated history controller or contribution, so a package move is a
 * one-line change here rather than a scattered edit across the
 * generators.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HistoryControllerClassGenerator
 * @since  0.9.0
 */
final class HistoryStackClassNames {

    /** The audit-history web-transport controller-base package. */
    private static final String HISTORY_WEB_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history";

    /** The reactive audit-history web-transport controller-base package. */
    private static final String HISTORY_WEBFLUX_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.history";

    /** The audit-history contract package. */
    private static final String HISTORY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.history";

    /** The backend-neutral audit-history infrastructure package. */
    private static final String HISTORY_INFRA_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.history";

    /** The reactive REST controller-base package. */
    private static final String WEBFLUX_REST_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** The servlet read controller-base package. */
    private static final String MVC_READABLE_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable";

    /** The servlet write controller-base package. */
    private static final String MVC_WRITABLE_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable";

    /** The tenancy-contract package. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The audit-trail controller base the generated controller implements. */
    static final ClassName MVC_CONTROLLER_HISTORY = ClassName.get(HISTORY_WEB_PACKAGE, "MvcControllerHistory");

    /** The reactive audit-trail controller base the generated reactive controller implements. */
    static final ClassName REACTIVE_CONTROLLER_HISTORY
        = ClassName.get(HISTORY_WEBFLUX_PACKAGE, "ReactiveControllerHistory");

    /** The restoring audit-trail controller base, for an entity replaced over REST. */
    static final ClassName MVC_HISTORY_RESTORE = ClassName.get(HISTORY_WEB_PACKAGE, "MvcControllerHistoryRestore");

    /** The restoring reactive audit-trail controller base, for an entity replaced over REST. */
    static final ClassName REACTIVE_HISTORY_RESTORE
        = ClassName.get(HISTORY_WEBFLUX_PACKAGE, "ReactiveControllerHistoryRestore");

    /** The builder of the replace request a restore sends. */
    static final ClassName HISTORY_RESTORE_REQUESTS = ClassName.get(HISTORY_INFRA_PACKAGE, "HistoryRestoreRequests");

    /** The entity's servlet read by identifier a restore starts from. */
    static final ClassName MVC_FIND_BY_ID = ClassName.get(MVC_READABLE_PACKAGE, "MvcControllerFindById");

    /** The entity's servlet replace a restore goes through. */
    static final ClassName MVC_UPDATE_BY_ID = ClassName.get(MVC_WRITABLE_PACKAGE, "MvcControllerUpdateById");

    /** The entity's reactive read by identifier a restore starts from. */
    static final ClassName REACTIVE_FIND_BY_ID = ClassName.get(WEBFLUX_REST_PACKAGE, "ReactiveControllerFindById");

    /** The entity's reactive replace a restore goes through. */
    static final ClassName REACTIVE_UPDATE_BY_ID = ClassName.get(WEBFLUX_REST_PACKAGE, "ReactiveControllerUpdateById");

    /** The port the generated controller reads the trail through. */
    static final ClassName HISTORY_PORT = ClassName.get(HISTORY_CONTRACT_PACKAGE, "HistoryPort");

    /** The reactive port the generated reactive controller reads the trail through. */
    static final ClassName REACTIVE_HISTORY_PORT = ClassName.get(HISTORY_CONTRACT_PACKAGE, "ReactiveHistoryPort");

    /** The recording strategy the generated contribution names. */
    static final ClassName HISTORY_STRATEGY = ClassName.get(HISTORY_CONTRACT_PACKAGE, "HistoryStrategy");

    /** The SPI the generated contribution implements to register its entity as audited. */
    static final ClassName AUDITED_ENTITY_CONTRIBUTION
        = ClassName.get(HISTORY_INFRA_PACKAGE, "AuditedEntityContribution");

    /** The current-tenant seam scoping the trail. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    private HistoryStackClassNames() {

        // Not instantiable
    }
}
