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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Shared parameter-spec builders for the {@code 202 Accepted} overrides the
 * {@link AsyncBulkControllerWeave} emits on the bulk and filtered-write
 * handlers.
 *
 * <p>
 * Spring binds a handler to a request by its parameter annotations, so an
 * async override must reproduce the exact {@code @RequestBody} /
 * {@code @ModelAttribute} / {@code @RequestHeader(required = false)} binding
 * the inherited bulk default declares — otherwise the override would not
 * intercept the same request. Centralising the specs here keeps the bindings
 * consistent across the seven bulk handlers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkOverrideParameters {

    /** {@code @RequestBody} envelope / template parameter name. */
    private static final String REQUEST_PARAM = "request";

    /** {@code @RequestBody} replacement-template parameter name on filtered updates. */
    private static final String TEMPLATE_PARAM = "template";

    /** {@code byte[]} patch body parameter name. */
    private static final String BODY_PARAM = "body";

    /** Optional {@code Content-Type} header parameter name. */
    private static final String CONTENT_TYPE_PARAM = "contentType";

    /** {@code Prefer:} header parameter name. */
    private static final String PREFER_HEADERS_PARAM = "preferHeaders";

    /** {@code @ModelAttribute BulkQueryParams} parameter name. */
    private static final String QUERY_PARAMS_PARAM = "queryParams";

    /** Typed filter-record {@code @ModelAttribute} parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** Suffix used for the typed filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** {@code Prefer:} header literal (RFC 7240). */
    private static final String PREFER_HEADER_VALUE = "Prefer";

    /** {@code HttpHeaders.CONTENT_TYPE} constant name. */
    private static final String CONTENT_TYPE_HEADER = "CONTENT_TYPE";

    /** Spring's {@code org.springframework.web.bind.annotation} package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Spring's {@code @RequestBody}. */
    private static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** Spring's {@code @RequestHeader}. */
    private static final ClassName REQUEST_HEADER = ClassName.get(SPRING_WEB_BIND, "RequestHeader");

    /** Spring's {@code @ModelAttribute}. */
    private static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** Spring's {@code HttpHeaders} constants holder. */
    private static final ClassName HTTP_HEADERS = ClassName.get("org.springframework.http", "HttpHeaders");

    /** {@code byte[]} type used for the patch body parameter. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** {@code @RequestHeader} / {@code @PathVariable} value member name. */
    private static final String VALUE = "value";

    /** {@code @RequestHeader} required member name. */
    private static final String REQUIRED_MEMBER = "required";

    private BulkOverrideParameters() {

        // Not instantiable
    }

    /**
     * Returns the {@code ResponseEntity<?>} return type.
     *
     * @return the wildcard response-entity type.
     */
    static ParameterizedTypeName wildcardResponseEntity() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Returns a {@code BulkRequest<item>} type.
     *
     * @param  itemType the envelope item type.
     * @return          the parameterised bulk-request type.
     */
    static ParameterizedTypeName bulkRequestOf(final TypeName itemType) {

        return ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, itemType);
    }

    /**
     * Returns a {@code PatchAllPreparation<id>} type.
     *
     * @param  boxedId the boxed id type.
     * @return         the parameterised preparation-carrier type.
     */
    static ParameterizedTypeName patchAllPreparationOf(final TypeName boxedId) {

        return ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_PATCH_ALL.nestedClass("PatchAllPreparation"),
            boxedId);
    }

    /**
     * Returns the {@code @RequestBody BulkRequest<item>} envelope parameter of
     * an envelope whose items carry nothing to validate — the identifiers of a
     * bulk delete.
     *
     * @param  itemType the envelope item type.
     * @return          the envelope-body parameter.
     */
    static ParameterSpec envelopeBodyParameter(final TypeName itemType) {

        return ParameterSpec.builder(bulkRequestOf(itemType), REQUEST_PARAM, Modifier.FINAL)
            .addAnnotation(REQUEST_BODY)
            .build();
    }

    /**
     * Returns the {@code @RequestBody BulkRequest<item>} envelope parameter
     * carrying {@code validation} — the groups each item is validated with,
     * read by the bulk item validator from the parameter's hints.
     *
     * @param  itemType   the envelope item type.
     * @param  validation the validation annotation, e.g.
     *                    {@link RequestBodyValidation#createAnnotationFor}
     *                    for a bulk create.
     * @return            the validated envelope-body parameter.
     */
    static ParameterSpec envelopeBodyParameter(final TypeName itemType, final AnnotationSpec validation) {

        return ParameterSpec.builder(bulkRequestOf(itemType), REQUEST_PARAM, Modifier.FINAL)
            .addAnnotation(validation)
            .addAnnotation(REQUEST_BODY)
            .build();
    }

    /**
     * Returns the validated {@code @RequestBody template} replacement-template
     * parameter for filtered updates, validated as
     * {@link RequestBodyValidation} decides for the entity.
     *
     * @param  metadata the entity metadata whose request type and
     *                  validation groups the template carries.
     * @return          the template-body parameter.
     */
    static ParameterSpec templateBodyParameter(final EntityMetadata metadata) {

        return RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata), TEMPLATE_PARAM);
    }

    /**
     * Returns the {@code byte[] @RequestBody body} patch parameter.
     *
     * @return the raw-body patch parameter.
     */
    static ParameterSpec byteArrayBodyParameter() {

        return ParameterSpec.builder(BYTE_ARRAY, BODY_PARAM, Modifier.FINAL).addAnnotation(REQUEST_BODY).build();
    }

    /**
     * Returns the optional {@code Content-Type} {@code @RequestHeader}
     * parameter.
     *
     * @return the optional content-type-header parameter.
     */
    static ParameterSpec optionalContentTypeHeader() {

        return ParameterSpec.builder(ClassName.get(String.class), CONTENT_TYPE_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, CONTENT_TYPE_HEADER)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    /**
     * Returns the optional {@code Prefer:} {@code @RequestHeader} list
     * parameter every bulk endpoint declares.
     *
     * @return the prefer-header parameter.
     */
    static ParameterSpec preferHeaderParameter() {

        final ParameterizedTypeName nullableStringList
            = ParameterizedTypeName.get(ClassName.get(List.class), ClassName.get(String.class));
        return ParameterSpec.builder(nullableStringList, PREFER_HEADERS_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$S", PREFER_HEADER_VALUE)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    /**
     * Returns the {@code @ModelAttribute BulkQueryParams} parameter every
     * bulk endpoint declares.
     *
     * @return the bulk-query-params parameter.
     */
    static ParameterSpec bulkQueryParamsParameter() {

        return ParameterSpec.builder(SpringClassNames.BULK_QUERY_PARAMS, QUERY_PARAMS_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
    }

    /**
     * Returns the typed-filter {@code @ModelAttribute} parameter for the
     * filtered-write handlers.
     *
     * @param  metadata the entity metadata.
     * @return          the typed-filter parameter.
     */
    static ParameterSpec typedFilterModelAttribute(final EntityMetadata metadata) {

        final ClassName typedFilterRequest
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
        return ParameterSpec.builder(typedFilterRequest, FILTER_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
    }
}
