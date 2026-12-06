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

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorTypes;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerShapeInputs;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.export.SpringExportClassNames;

/**
 * Builds the Spring-side {@link ControllerCollaboratorTypes} carrier and
 * the {@link ControllerShapeInputs} the {@code ControllerCollaboratorResolver}
 * reads, gathering every framework collaborator type the generated
 * controller injects from the processor's class-name pools.
 *
 * <p>
 * The vendor-neutral resolver in {@code processor-java-common} owns the
 * collaborator <em>order</em> and <em>conditions</em> but cannot name a
 * Spring type; this helper supplies those types so the controller
 * generator and the {@code @WebMvcTest} slice emitter resolve the same
 * collaborator set from one source. Centralising the input assembly here
 * also keeps {@code ControllerClassGenerator} below the import-coupling
 * ceiling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SpringControllerCollaboratorTypes {

    /** Suffix of the generated controller input adapter. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Suffix of the per-entity HATEOAS link-builder. */
    private static final String LINK_BUILDER_SUFFIX = "LinkBuilder";

    /** Suffix forming the per-entity merge-DTO patch-parser qualifier bean name. */
    private static final String MERGE_DTO_PARSER_BEAN_SUFFIX = "MergeDtoPatchParser";

    private SpringControllerCollaboratorTypes() {

        // Not instantiable
    }

    /**
     * Builds the framework type carrier.
     *
     * @return the carrier of every framework controller-collaborator type.
     */
    public static ControllerCollaboratorTypes carrier() {

        return new ControllerCollaboratorTypes(SpringClassNames.PATCH_PAYLOAD_PARSER,
            SpringClassNames.MERGE_DTO_PATCH_PARSER, SpringClassNames.BULK_PROPERTIES,
            SpringClassNames.BULK_PREFER_HEADER_PARSER, SpringClassNames.BULK_SAFETY_VALIDATOR,
            SpringClassNames.BULK_RESPONSE_ENCODER, SpringClassNames.PATCH_CONTENT_TYPE_NEGOTIATOR,
            SpringClassNames.BODY_DESERIALIZER, SpringClassNames.BULK_REQUEST_PARSER,
            SpringClassNames.CONVERSION_SERVICE, OnTheFlyControllerSupport.ON_THE_FLY_PROJECTION_RESOLVER,
            OnTheFlyControllerSupport.PROJECTION_LEAF_REGISTRIES, OnTheFlyControllerSupport.ENTITY_MANAGER,
            OnTheFlyControllerSupport.ON_THE_FLY_FILTER_SPEC_BUILDER,
            OnTheFlyControllerSupport.RESTRICTED_FIELD_REGISTRY, SpringClassNames.SECURITY_CONTEXT_ACCESSOR,
            SpringHateoasClassNames.HATEOAS_LINK_CONTEXT_RESOLVER, SpringHateoasClassNames.CURSOR_ENCODER,
            ActionClassNames.ASYNC_OPERATION_RESPONDER, SpringExportClassNames.EXPORT_COLUMNS,
            SpringExportClassNames.EXPORT_PORT);
    }

    /**
     * Builds the controller shape inputs for an entity. The custom
     * dependencies are intentionally empty: they are emitted by
     * {@code CustomDependencySupport} (which also emits their getters and
     * dedups against the input adapter), so the collaborator resolver
     * covers only the framework and action collaborators.
     *
     * @param  metadata the entity metadata.
     * @param  flags    the resolved controller-surface flags.
     * @return          the shape inputs.
     */
    public static ControllerShapeInputs shapeInputs(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final String pkg = metadata.packageName();
        final String simpleName = metadata.entitySimpleName();
        final SecurityConfig security = metadata.dtoContext().securityConfig();

        return new ControllerShapeInputs(pkg, simpleName, ClassName.get(pkg, simpleName + INPUT_ADAPTER_SUFFIX),
            metadata.entityTypeName(), NamingConventions.decapitalize(simpleName) + MERGE_DTO_PARSER_BEAN_SUFFIX,
            ClassName.get(pkg, simpleName + LINK_BUILDER_SUFFIX), metadata.naming().dtoTypology().dtoMapperType(),
            flags.hasPatch(), flags.hasBulk(), flags.hasPatchAll(), flags.queryEnabled(), flags.queryFilterEnabled(),
            security.enabled() && security.fieldAccess(), flags.hateoasEnabled(), metadata.actions(),
            flags.asyncCrudEnabled(), List.of(), flags.exportEnabled(), carrier());
    }

    /**
     * The resolved controller-surface flags this helper reads to build
     * the shape inputs, supplied by the controller generator from its own
     * resolved configuration.
     *
     * @param  hasPatch           whether the multi-strategy PATCH parsers
     *                            are injected.
     * @param  hasBulk            whether the bulk-support quartet is
     *                            injected.
     * @param  hasPatchAll        whether the body-driven PATCH-all quartet
     *                            is injected.
     * @param  queryEnabled       whether the on-the-fly projection trio is
     *                            injected.
     * @param  queryFilterEnabled whether the filter spec builder is
     *                            injected.
     * @param  hateoasEnabled     whether the HATEOAS link collaborators
     *                            are injected.
     * @param  asyncCrudEnabled   whether an async CRUD or bulk operation
     *                            injects the async responder.
     * @param  exportEnabled      whether {@code @Export} injects the read
     *                            port, column resolver, and port list.
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    // A flags carrier that exists precisely to bundle the controller-surface booleans so the
    // shapeInputs call site stays under the parameter ceiling — the same role, and the same
    // suppression, as the ControllerShapeInputs record it feeds.
    @SuppressWarnings("checkstyle:RecordComponentNumber")
    public record ControllerSurfaceFlags(
        boolean hasPatch, boolean hasBulk, boolean hasPatchAll, boolean queryEnabled, boolean queryFilterEnabled,
        boolean hateoasEnabled, boolean asyncCrudEnabled, boolean exportEnabled) {}
}
