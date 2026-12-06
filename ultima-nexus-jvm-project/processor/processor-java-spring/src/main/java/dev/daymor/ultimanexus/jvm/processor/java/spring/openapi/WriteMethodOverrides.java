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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * Builds the minimal delegating single-entity write overrides
 * ({@code save}, {@code updateById}, {@code patchById},
 * {@code deleteById}) {@link ControllerOpenApiWeave} emits when no earlier
 * weave has declared the handler, so it has a method to attach
 * {@code @ApiResponses} to.
 *
 * <p>
 * Each override binds the request exactly as the framework's
 * super-interface default does and delegates straight to it. The
 * {@code save} / {@code updateById} body is validated as
 * {@link RequestBodyValidation} decides for the entity. The
 * {@link BulkMethodOverrides} peer does the same for the bulk handlers.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec save = WriteMethodOverrides.save(metadata);
 * // @Override
 * // public ResponseEntity<?> save(@Valid @RequestBody final CompanyRequest body) {
 * //     return MvcControllerSave.super.save(body);
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkMethodOverrides
 * @since  0.9.0
 */
@Internal
final class WriteMethodOverrides {

    /** {@code byte[]} type used for the patch-by-id body parameter. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** Request-body parameter name. */
    private static final String BODY_PARAM = "body";

    /** {@code If-Match} HTTP header parameter name. */
    private static final String IF_MATCH_PARAM = "ifMatch";

    /** {@code If-Match} HTTP header constant on {@code HttpHeaders}. */
    private static final String IF_MATCH_HEADER = "IF_MATCH";

    /** {@code If-Unmodified-Since} HTTP header parameter name. */
    private static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** {@code If-Unmodified-Since} HTTP header constant on {@code HttpHeaders}. */
    private static final String IF_UNMODIFIED_SINCE_HEADER = "IF_UNMODIFIED_SINCE";

    /** {@code Content-Type} HTTP header parameter name. */
    private static final String CONTENT_TYPE_PARAM = "contentType";

    /** {@code Content-Type} HTTP header constant on {@code HttpHeaders}. */
    private static final String CONTENT_TYPE_HEADER = "CONTENT_TYPE";

    /** Delegation statement template. */
    private static final String DELEGATE_TEMPLATE = "return $T.super.$N($L)";

    /** Generated controller method name for create writes. */
    private static final String SAVE_METHOD = "save";

    /** Generated controller method name for full-replacement writes. */
    private static final String UPDATE_BY_ID_METHOD = "updateById";

    /** Generated controller method name for partial-update writes. */
    private static final String PATCH_BY_ID_METHOD = "patchById";

    /** Generated controller method name for delete writes. */
    private static final String DELETE_BY_ID_METHOD = "deleteById";

    private WriteMethodOverrides() {

        // Not instantiable
    }

    /**
     * Returns the {@code save} override delegating to {@code MvcControllerSave}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating override.
     */
    static MethodSpec save(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(SAVE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(
                RequestBodyValidation.createRequestBodyParameter(metadata, DomainTypes.requestOf(metadata), BODY_PARAM))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_SAVE, SAVE_METHOD, BODY_PARAM)
            .build();
    }

    /**
     * Returns the {@code updateById} override delegating to {@code MvcControllerUpdateById}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating override.
     */
    static MethodSpec updateById(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(
                RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata), BODY_PARAM))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH_HEADER))
            .addParameter(
                OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_UPDATE_BY_ID, UPDATE_BY_ID_METHOD,
                "id, body, ifMatch, ifUnmodifiedSince")
            .build();
    }

    /**
     * Returns the {@code patchById} override delegating to
     * {@code MvcControllerPatchByIdMultiStrategy}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating override.
     */
    static MethodSpec patchById(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(PATCH_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(ParameterSpec.builder(BYTE_ARRAY, BODY_PARAM, Modifier.FINAL)
                .addAnnotation(SpringWebClassNames.REQUEST_BODY)
                .build())
            .addParameter(OverrideParameters.optionalHeaderParameter(CONTENT_TYPE_PARAM, CONTENT_TYPE_HEADER))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH_HEADER))
            .addParameter(
                OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_PATCH_BY_ID_MULTI_STRATEGY,
                PATCH_BY_ID_METHOD, "id, body, contentType, ifMatch, ifUnmodifiedSince")
            .build();
    }

    /**
     * Returns the {@code deleteById} override delegating to {@code MvcControllerDeleteById}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating override.
     */
    static MethodSpec deleteById(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(DELETE_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH_HEADER))
            .addParameter(
                OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_DELETE_BY_ID, DELETE_BY_ID_METHOD,
                "id, ifMatch, ifUnmodifiedSince")
            .build();
    }
}
