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
 * The framework types the generated data-privacy artefacts reference.
 *
 * <p>
 * Centralises the package and simple name of every type emitted into a
 * generated privacy contribution or controller, so a package move is a
 * one-line change here rather than a scattered edit across the generators.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PrivacyContributionGenerator
 * @since  0.9.0
 */
final class PrivacyStackClassNames {

    /** The data-privacy contract package. */
    private static final String PRIVACY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.privacy";

    /** The backend-neutral data-privacy infrastructure package. */
    private static final String PRIVACY_INFRA_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy";

    /** The reactive data-privacy infrastructure package. */
    private static final String PRIVACY_R2DBC_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy";

    /** The data-privacy web-transport controller-base package. */
    private static final String PRIVACY_WEB_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.privacy";

    /** The reactive data-privacy web-transport controller-base package. */
    private static final String PRIVACY_WEBFLUX_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.privacy";

    /** The tenancy-contract package. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The annotation package carrying the erasure strategies. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The SPI the generated blocking contribution implements. */
    static final ClassName SUBJECT_CONTRIB = ClassName.get(PRIVACY_INFRA_PACKAGE, "SubjectDataContribution");

    /** The SPI the generated reactive contribution implements. */
    static final ClassName REACTIVE_SUBJECT_CONTRIB
        = ClassName.get(PRIVACY_R2DBC_PACKAGE, "ReactiveSubjectDataContribution");

    /** The subject a privacy request names. */
    static final ClassName SUBJECT_REF = ClassName.get(PRIVACY_CONTRACT_PACKAGE, "SubjectRef");

    /** One entity's rows as an export renders them. */
    static final ClassName SUBJECT_RECORD = ClassName.get(PRIVACY_CONTRACT_PACKAGE, "SubjectRecord");

    /** How an erasure removes a subject's data. */
    static final ClassName ERASURE_STRATEGY = ClassName.get(ANNOTATION_PACKAGE, "ErasureStrategy");

    /** The port the generated controller answers both rights through. */
    static final ClassName SUBJECT_DATA_PORT = ClassName.get(PRIVACY_CONTRACT_PACKAGE, "SubjectDataPort");

    /** The reactive port the generated reactive controller answers through. */
    static final ClassName REACTIVE_SUBJECT_DATA_PORT
        = ClassName.get(PRIVACY_CONTRACT_PACKAGE, "ReactiveSubjectDataPort");

    /** Decides who may export or erase a subject; the generated controller asks it before every request. */
    static final ClassName SUBJECT_ACCESS_POLICY = ClassName.get(PRIVACY_CONTRACT_PACKAGE, "SubjectAccessPolicy");

    /** The privacy controller base the generated controller implements. */
    static final ClassName MVC_CONTROLLER_PRIVACY = ClassName.get(PRIVACY_WEB_PACKAGE, "MvcControllerPrivacy");

    /** The reactive privacy controller base the generated reactive controller implements. */
    static final ClassName REACTIVE_CONTROLLER_PRIVACY
        = ClassName.get(PRIVACY_WEBFLUX_PACKAGE, "ReactiveControllerPrivacy");

    /** The current-tenant seam scoping a privacy request. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    private PrivacyStackClassNames() {

        // Not instantiable
    }
}
