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

package dev.daymor.ultimanexus.jvm.processor.common.controller;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Single source of truth for the ordered set of collaborators a generated
 * {@code {Entity}Controller} injects.
 *
 * <p>
 * The controller generator consumes this list to emit the controller's
 * fields and constructor parameters; the {@code @WebMvcTest} slice-test
 * emitter consumes the same list to declare a matching {@code @MockitoBean}
 * for each. Because both read one resolver fed identical
 * {@link ControllerShapeInputs}, the slice mocks exactly what the
 * controller requires — eliminating the drift that previously forced the
 * controller-slice integration test to be reserved.
 * </p>
 *
 * <p>
 * The emission order below is the contract: it matches the order the
 * controller generator historically added each collaborator, so routing
 * the generator through this resolver leaves the generated source
 * byte-identical.
 * </p>
 *
 * {@snippet :
 * List<ControllerCollaborator> beans = ControllerCollaboratorResolver.resolve(inputs);
 * beans.forEach(bean -> typeBuilder.addField(mockField(bean)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ControllerCollaboratorResolver {

    /** Field name of the on-the-fly projection resolver. */
    private static final String ON_THE_FLY_RESOLVER_FIELD = "onTheFlyProjectionResolver";

    /** Field name of the projection-leaf registries lookup. */
    private static final String PROJECTION_REGISTRIES_FIELD = "projectionLeafRegistries";

    /** Field name of the on-the-fly projected entity manager. */
    private static final String PROJECTED_ENTITY_MANAGER_FIELD = "onTheFlyProjectedEntityManager";

    /** Field name of the on-the-fly filter spec builder. */
    private static final String FILTER_SPEC_BUILDER_FIELD = "onTheFlyFilterSpecBuilder";

    /** Field name of the on-the-fly restricted-field registry. */
    private static final String RESTRICTED_REGISTRY_FIELD = "onTheFlyRestrictedFieldRegistry";

    /** Field name of the on-the-fly security-context accessor. */
    private static final String SECURITY_ACCESSOR_FIELD = "onTheFlySecurityContextAccessor";

    /** Field name of the HATEOAS link context resolver. */
    private static final String HATEOAS_RESOLVER_FIELD = "hateoasLinkContextResolver";

    /** Field name of the cursor encoder. */
    private static final String CURSOR_ENCODER_FIELD = "cursorEncoder";

    /** Field name of the HATEOAS link builder. */
    private static final String LINK_BUILDER_FIELD = "linkBuilder";

    /** Field name of the HATEOAS DTO mapper. */
    private static final String DTO_MAPPER_FIELD = "dtoMapper";

    /** Field name of the patch payload parser. */
    private static final String PATCH_PAYLOAD_PARSER_FIELD = "patchPayloadParser";

    /** Field name of the per-entity merge-DTO patch parser. */
    private static final String MERGE_DTO_PARSER_FIELD = "mergeDtoPatchParser";

    /** Field name of the bulk properties bean. */
    private static final String BULK_PROPERTIES_FIELD = "bulkProperties";

    /** Field name of the bulk prefer-header parser. */
    private static final String BULK_PREFER_PARSER_FIELD = "bulkPreferHeaderParser";

    /** Field name of the bulk safety validator. */
    private static final String BULK_SAFETY_VALIDATOR_FIELD = "bulkSafetyValidator";

    /** Field name of the bulk response encoder. */
    private static final String BULK_RESPONSE_ENCODER_FIELD = "bulkResponseEncoder";

    /** Field name of the patch content-type negotiator. */
    private static final String PATCH_NEGOTIATOR_FIELD = "patchContentTypeNegotiator";

    /** Field name of the body deserializer. */
    private static final String BODY_DESERIALIZER_FIELD = "bodyDeserializer";

    /** Field name of the bulk request parser. */
    private static final String BULK_REQUEST_PARSER_FIELD = "bulkRequestParser";

    /** Field name of the conversion service. */
    private static final String CONVERSION_SERVICE_FIELD = "conversionService";

    /** Field name of the async operation responder. */
    private static final String ASYNC_RESPONDER_FIELD = "asyncOperationResponder";

    /** Field name of the export read port. */
    private static final String EXPORT_READ_PORT_FIELD = "exportReadPort";

    /** Field name of the export column resolver. */
    private static final String EXPORT_COLUMNS_FIELD = "exportColumns";

    /** Field name of the injected export-port list. */
    private static final String EXPORT_PORTS_FIELD = "exportPorts";

    /** Suffix of the entity's composed write-output-port interface. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Simple-name suffix of an action input adapter. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    private ControllerCollaboratorResolver() {

        // Not instantiable
    }

    /**
     * Resolves the ordered collaborators an entity's controller injects.
     *
     * @param  inputs the vendor-neutral shape signals plus the framework
     *                type carrier
     * @return        the ordered collaborators, in controller-constructor
     *                order
     */
    public static List<ControllerCollaborator> resolve(final ControllerShapeInputs inputs) {

        final ControllerCollaboratorTypes types = inputs.types();
        final List<ControllerCollaborator> beans = new ArrayList<>();

        beans.add(ControllerCollaborator.of(inputAdapterField(inputs), inputs.inputAdapterType()));
        addPatch(beans, inputs, types);
        addBulk(beans, inputs, types);
        addPatchAll(beans, inputs, types);
        addQuery(beans, inputs, types);
        addHateoas(beans, inputs, types);
        addActions(beans, inputs, types);
        addExport(beans, inputs, types);
        addCustom(beans, inputs);
        return beans;
    }

    private static void addExport(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.exportEnabled()) {

            return;
        }
        beans.add(ControllerCollaborator.of(EXPORT_READ_PORT_FIELD,
            ClassName.get(inputs.controllerPackage(), inputs.entitySimpleName() + OUTPUT_PORT_SUFFIX)));
        beans.add(ControllerCollaborator.of(EXPORT_COLUMNS_FIELD, types.exportColumns()));
        beans.add(ControllerCollaborator.of(EXPORT_PORTS_FIELD,
            ParameterizedTypeName.get(ClassName.get(List.class), types.exportPort())));
    }

    private static void addPatch(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.hasPatch()) {

            return;
        }
        beans.add(ControllerCollaborator.of(PATCH_PAYLOAD_PARSER_FIELD, types.patchPayloadParser()));
        beans.add(ControllerCollaborator.qualified(MERGE_DTO_PARSER_FIELD,
            ParameterizedTypeName.get(types.mergeDtoPatchParser(), WildcardTypeName.subtypeOf(ClassName.OBJECT)),
            inputs.mergeDtoParserBean()));
    }

    private static void addBulk(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.hasBulk()) {

            return;
        }
        beans.add(ControllerCollaborator.of(BULK_PROPERTIES_FIELD, types.bulkProperties()));
        beans.add(ControllerCollaborator.of(BULK_PREFER_PARSER_FIELD, types.bulkPreferHeaderParser()));
        beans.add(ControllerCollaborator.of(BULK_SAFETY_VALIDATOR_FIELD, types.bulkSafetyValidator()));
        beans.add(ControllerCollaborator.of(BULK_RESPONSE_ENCODER_FIELD, types.bulkResponseEncoder()));
    }

    private static void addPatchAll(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.hasPatchAll()) {

            return;
        }
        beans.add(ControllerCollaborator.of(PATCH_NEGOTIATOR_FIELD, types.patchContentTypeNegotiator()));
        beans.add(ControllerCollaborator.of(BODY_DESERIALIZER_FIELD, types.bodyDeserializer()));
        beans.add(ControllerCollaborator.of(BULK_REQUEST_PARSER_FIELD, types.bulkRequestParser()));
        beans.add(ControllerCollaborator.of(CONVERSION_SERVICE_FIELD, types.conversionService()));
    }

    private static void addQuery(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.queryEnabled()) {

            return;
        }
        beans.add(ControllerCollaborator.of(ON_THE_FLY_RESOLVER_FIELD, types.onTheFlyProjectionResolver()));
        beans.add(ControllerCollaborator.of(PROJECTION_REGISTRIES_FIELD, types.projectionLeafRegistries()));
        beans.add(ControllerCollaborator.of(PROJECTED_ENTITY_MANAGER_FIELD, types.entityManager()));

        if (inputs.filterEnabled()) {

            beans.add(ControllerCollaborator.of(FILTER_SPEC_BUILDER_FIELD,
                ParameterizedTypeName.get(types.onTheFlyFilterSpecBuilder(), inputs.entityType())));
        }

        if (inputs.restrictedFieldAccess()) {

            beans.add(ControllerCollaborator.of(RESTRICTED_REGISTRY_FIELD, types.restrictedFieldRegistry()));
            beans.add(ControllerCollaborator.of(SECURITY_ACCESSOR_FIELD, types.securityContextAccessor()));
        }
    }

    private static void addHateoas(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        if (!inputs.hateoasEnabled()) {

            return;
        }
        beans.add(ControllerCollaborator.of(LINK_BUILDER_FIELD, inputs.linkBuilderType()));
        beans.add(ControllerCollaborator.of(HATEOAS_RESOLVER_FIELD, types.hateoasLinkContextResolver()));
        beans.add(ControllerCollaborator.of(CURSOR_ENCODER_FIELD, types.cursorEncoder()));

        if (inputs.dtoMapperType() != null) {

            beans.add(ControllerCollaborator.of(DTO_MAPPER_FIELD, inputs.dtoMapperType()));
        }
    }

    private static void addActions(
        final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs,
        final ControllerCollaboratorTypes types) {

        for (final ActionDescriptor action: inputs.actions().actions()) {

            final ClassName adapterType = ClassName.get(inputs.controllerPackage(),
                inputs.entitySimpleName() + NamingConventions.capitalize(action.methodName()) + INPUT_ADAPTER_SUFFIX);
            beans.add(ControllerCollaborator.of(NamingConventions.decapitalize(adapterType.simpleName()), adapterType));
        }

        if (inputs.asyncCrudEnabled() || hasAsyncAction(inputs)) {

            beans.add(ControllerCollaborator.of(ASYNC_RESPONDER_FIELD, types.asyncOperationResponder()));
        }
    }

    private static boolean hasAsyncAction(final ControllerShapeInputs inputs) {

        for (final ActionDescriptor action: inputs.actions().actions()) {

            if (action.async()) {

                return true;
            }
        }
        return false;
    }

    private static void addCustom(final List<ControllerCollaborator> beans, final ControllerShapeInputs inputs) {

        final String adapterField = inputAdapterField(inputs);

        for (final CustomDependency dependency: inputs.customDependencies()) {

            if (!dependency.fieldName().equals(adapterField)) {

                beans.add(ControllerCollaborator.of(dependency.fieldName(), dependency.typeName()));
            }
        }
    }

    private static String inputAdapterField(final ControllerShapeInputs inputs) {

        return NamingConventions.decapitalize(inputs.inputAdapterType().simpleName());
    }
}
