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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorTypes;

/**
 * Builds the {@link ControllerCollaboratorTypes} carrier on the
 * test-processor side, naming the same framework collaborator types the
 * controller generator injects.
 *
 * <p>
 * The shared {@code ControllerCollaboratorResolver} owns the collaborator
 * order and conditions; this carrier supplies the Spring / framework leaf
 * types so the {@code @WebMvcTest} slice declares a {@code @MockitoBean}
 * for exactly the beans the controller's constructor requires. The
 * {@code processor-java-spring} generator depends on this test module not
 * at all and vice-versa, so the leaf type names are restated here — any
 * mismatch surfaces immediately as a failed slice-context start, never as
 * a silent divergence.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SpringTestControllerCollaboratorTypes {

    /** {@code spring-web-mvc-patch} package. */
    private static final String WEB_PATCH = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch";

    /** {@code spring-web-mvc-bulk} package. */
    private static final String WEB_BULK = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk";

    /** {@code application-contract-projection} package. */
    private static final String CONTRACT_PROJECTION = "dev.daymor.ultimanexus.jvm.application.contract.projection";

    /** {@code spring-data-projection} package. */
    private static final String DATA_PROJECTION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection";

    /** {@code spring-web-mvc-projection} package. */
    private static final String WEB_MVC_PROJECTION
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection";

    /** {@code spring-web-mvc-hateoas} package. */
    private static final String WEB_MVC_HATEOAS = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas";

    /** {@code spring-web-mvc-async} package. */
    private static final String WEB_MVC_ASYNC = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async";

    /** Vendor-neutral pagination-contract package. */
    private static final String CONTRACT_PAGINATION = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

    /** Vendor-neutral security-contract package. */
    private static final String CONTRACT_SECURITY = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The application-layer export output-port package. */
    private static final String PORT_EXPORT = "dev.daymor.ultimanexus.jvm.application.port.output.export";

    private SpringTestControllerCollaboratorTypes() {

        // Not instantiable
    }

    /**
     * Builds the framework type carrier.
     *
     * @return the carrier of every framework controller-collaborator type.
     */
    static ControllerCollaboratorTypes carrier() {

        return new ControllerCollaboratorTypes(ClassName.get(WEB_PATCH, "PatchPayloadParser"),
            ClassName.get(WEB_PATCH, "MergeDtoPatchParser"), ClassName.get(WEB_BULK, "BulkProperties"),
            ClassName.get(WEB_BULK, "BulkPreferHeaderParser"), ClassName.get(WEB_BULK, "BulkSafetyValidator"),
            ClassName.get(WEB_BULK, "BulkResponseEncoder"), ClassName.get(WEB_PATCH, "PatchContentTypeNegotiator"),
            ClassName.get(WEB_PATCH, "BodyDeserializer"), ClassName.get(WEB_BULK, "BulkRequestParser"),
            ClassName.get("org.springframework.core.convert", "ConversionService"),
            ClassName.get(DATA_PROJECTION, "OnTheFlyProjectionResolver"),
            ClassName.get(CONTRACT_PROJECTION, "ProjectionLeafRegistries"),
            ClassName.get("jakarta.persistence", "EntityManager"),
            ClassName.get(WEB_MVC_PROJECTION, "OnTheFlyFilterSpecBuilder"),
            ClassName.get(CONTRACT_SECURITY, "RestrictedFieldRegistry"),
            ClassName.get(CONTRACT_SECURITY, "SecurityContextAccessor"),
            ClassName.get(WEB_MVC_HATEOAS, "HateoasLinkContextResolver"),
            ClassName.get(CONTRACT_PAGINATION, "CursorEncoder"),
            ClassName.get(WEB_MVC_ASYNC, "AsyncOperationResponder"), ClassName.get(PORT_EXPORT, "ExportColumns"),
            ClassName.get(PORT_EXPORT, "ExportPort"));
    }
}
