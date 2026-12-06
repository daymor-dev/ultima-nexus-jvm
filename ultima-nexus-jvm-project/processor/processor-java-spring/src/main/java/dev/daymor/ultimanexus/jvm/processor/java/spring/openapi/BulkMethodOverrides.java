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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Builds the minimal delegating method overrides
 * {@link ControllerOpenApiWeave} needs to attach {@code @ApiResponses}
 * onto each generated bulk and filtered-bulk controller method.
 *
 * <p>
 * The bulk methods are inherited as {@code default} methods from the
 * {@code MvcControllerSaveAll}, {@code MvcControllerUpdateAll},
 * {@code MvcControllerPatchAll},
 * {@code MvcControllerDeleteAllById},
 * {@code MvcControllerUpdateFiltered},
 * {@code MvcControllerPatchFiltered} and
 * {@code MvcControllerDeleteFiltered} interfaces. JavaPoet cannot
 * attach an annotation to a default method that the generated class
 * does not declare, so this helper emits a one-line
 * {@code return Iface.super.method(args)} override carrying nothing
 * but {@code @Override} (and, after the weave is done, the
 * per-operation {@code @ApiResponses} matrix the weave decorates it
 * with).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
final class BulkMethodOverrides {

    /** Shared {@code org.springframework.web.bind.annotation} package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Shared {@code org.springframework.http} package. */
    private static final String SPRING_HTTP = "org.springframework.http";

    /** Spring's {@code @Validated}. */
    private static final ClassName VALIDATED = ClassName.get("org.springframework.validation.annotation", "Validated");

    /** Spring's {@code @RequestBody}. */
    private static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** Spring's {@code @RequestHeader}. */
    private static final ClassName REQUEST_HEADER = ClassName.get(SPRING_WEB_BIND, "RequestHeader");

    /** Spring's {@code @ModelAttribute}. */
    private static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** Spring's {@code HttpHeaders} constants holder. */
    private static final ClassName HTTP_HEADERS = ClassName.get(SPRING_HTTP, "HttpHeaders");

    /** {@code byte[]} type used for the patch-body parameter on patch-all / patch-filtered. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** Annotation-member {@code value}. */
    private static final String VALUE = "value";

    /** {@code @RequestHeader.required}. */
    private static final String REQUIRED = "required";

    /** Delegation statement template — {@code return Iface.super.method(args)}. */
    private static final String DELEGATE = "return $T.super.$N($L)";

    /** Suffix used for the typed filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** {@code Prefer:} header literal (RFC 7240). */
    private static final String PREFER_HEADER_VALUE = "Prefer";

    /** Parameter name for the {@code @RequestHeader Prefer} parameter on every bulk endpoint. */
    private static final String PREFER_HEADERS_PARAM = "preferHeaders";

    /** Parameter name for the {@code @ModelAttribute BulkQueryParams} parameter on every bulk endpoint. */
    private static final String BULK_QUERY_PARAMS_PARAM = "queryParams";

    /** Parameter name for the {@code @RequestBody BulkRequest<...>} body. */
    private static final String REQUEST_PARAM = "request";

    /** Parameter name for the {@code @RequestBody <Entity>Request template} body on filtered updates. */
    private static final String TEMPLATE_BODY_PARAM = "template";

    /** Parameter name for the {@code @RequestBody byte[] body} used by patch variants. */
    private static final String BODY_PARAM = "body";

    /** Parameter name for the typed-filter {@code @ModelAttribute} on filtered bulk endpoints. */
    private static final String FILTER_PARAM = "filter";

    /** Parameter name for the optional {@code @RequestHeader Content-Type} on patch variants. */
    private static final String CONTENT_TYPE_PARAM = "contentType";

    /** {@code HttpHeaders.CONTENT_TYPE} constant name. */
    private static final String CONTENT_TYPE_HEADER = "CONTENT_TYPE";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String SAVE_ALL = "saveAll";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String UPDATE_ALL = "updateAll";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String DELETE_ALL_BY_ID = "deleteAllById";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String PATCH_ALL = "patchAll";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String UPDATE_ALL_FILTERED = "updateAllFiltered";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String PATCH_ALL_FILTERED = "patchAllFiltered";

    /** Method name shared by {@code methodBuilder(...)} and the in-statement delegation literal. */
    private static final String DELETE_ALL_FILTERED = "deleteAllFiltered";

    private BulkMethodOverrides() {

        // Not instantiable
    }

    static MethodSpec saveAll(final EntityMetadata metadata, final BulkStack stack) {

        return envelopeOverride(stack, BulkOperation.SAVE_ALL, metadata.owned(), SAVE_ALL,
            DomainTypes.requestOf(metadata), List.of(RequestBodyValidation.createAnnotationFor(metadata)));
    }

    static MethodSpec updateAll(final EntityMetadata metadata, final BulkStack stack) {

        return envelopeOverride(stack, BulkOperation.UPDATE_ALL, metadata.owned(), UPDATE_ALL,
            DomainTypes.requestOf(metadata), List.of(RequestBodyValidation.annotationFor(metadata)));
    }

    static MethodSpec deleteAllById(final EntityMetadata metadata, final BulkStack stack) {

        return envelopeOverride(stack, BulkOperation.DELETE_ALL_BY_ID, metadata.owned(), DELETE_ALL_BY_ID,
            metadata.boxedIdType(), deleteValidation(stack));
    }

    // The reactive delete handler binds its envelope with a plain @Validated; the blocking one carries none.
    private static List<AnnotationSpec> deleteValidation(final BulkStack stack) {

        if (stack == BulkStack.REACTIVE) {

            return List.of(AnnotationSpec.builder(VALIDATED).build());
        }
        return List.of();
    }

    // The bulk item validator takes its groups from this parameter's hints, so the override must carry
    // the same groups as the single-row write it stands for; delete-by-ids carries none.
    private static MethodSpec envelopeOverride(
        final BulkStack stack, final BulkOperation operation, final boolean owned, final String methodName,
        final TypeName envelopeItemType, final List<AnnotationSpec> validation) {

        final ParameterizedTypeName bulkRequest
            = ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, envelopeItemType);
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(stack.response())
            .addParameter(ParameterSpec.builder(bulkRequest, REQUEST_PARAM, Modifier.FINAL)
                .addAnnotations(validation)
                .addAnnotation(REQUEST_BODY)
                .build())
            .addParameter(preferHeaderParameter())
            .addParameter(bulkQueryParamsParameter())
            .addStatement(DELEGATE, stack.controller(operation, owned), methodName,
                REQUEST_PARAM + ", " + PREFER_HEADERS_PARAM + ", " + BULK_QUERY_PARAMS_PARAM)
            .build();
    }

    static MethodSpec patchAll(final BulkStack stack) {

        return MethodSpec.methodBuilder(PATCH_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(stack.response())
            .addParameter(byteArrayBodyParameter())
            .addParameter(optionalContentTypeHeader())
            .addParameter(preferHeaderParameter())
            .addParameter(bulkQueryParamsParameter())
            .addStatement(DELEGATE, stack.controller(BulkOperation.PATCH_ALL, false), PATCH_ALL,
                BODY_PARAM + ", " + CONTENT_TYPE_PARAM + ", " + PREFER_HEADERS_PARAM + ", " + BULK_QUERY_PARAMS_PARAM)
            .build();
    }

    static MethodSpec updateFiltered(final EntityMetadata metadata, final BulkStack stack) {

        return MethodSpec.methodBuilder(UPDATE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(stack.response())
            .addParameter(typedFilterModelAttribute(metadata))
            .addParameter(RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata),
                TEMPLATE_BODY_PARAM))
            .addParameter(preferHeaderParameter())
            .addParameter(bulkQueryParamsParameter())
            .addStatement(DELEGATE, stack.controller(BulkOperation.UPDATE_FILTERED, false), UPDATE_ALL_FILTERED,
                FILTER_PARAM
                    + ", "
                    + TEMPLATE_BODY_PARAM
                    + ", "
                    + PREFER_HEADERS_PARAM
                    + ", "
                    + BULK_QUERY_PARAMS_PARAM)
            .build();
    }

    static MethodSpec patchFiltered(final EntityMetadata metadata, final BulkStack stack) {

        return MethodSpec.methodBuilder(PATCH_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(stack.response())
            .addParameter(typedFilterModelAttribute(metadata))
            .addParameter(byteArrayBodyParameter())
            .addParameter(optionalContentTypeHeader())
            .addParameter(preferHeaderParameter())
            .addParameter(bulkQueryParamsParameter())
            .addStatement(DELEGATE, stack.controller(BulkOperation.PATCH_FILTERED, false), PATCH_ALL_FILTERED,
                FILTER_PARAM
                    + ", "
                    + BODY_PARAM
                    + ", "
                    + CONTENT_TYPE_PARAM
                    + ", "
                    + PREFER_HEADERS_PARAM
                    + ", "
                    + BULK_QUERY_PARAMS_PARAM)
            .build();
    }

    static MethodSpec deleteFiltered(final EntityMetadata metadata, final BulkStack stack) {

        return MethodSpec.methodBuilder(DELETE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(stack.response())
            .addParameter(typedFilterModelAttribute(metadata))
            .addParameter(preferHeaderParameter())
            .addParameter(bulkQueryParamsParameter())
            .addStatement(DELEGATE, stack.controller(BulkOperation.DELETE_FILTERED, false), DELETE_ALL_FILTERED,
                FILTER_PARAM + ", " + PREFER_HEADERS_PARAM + ", " + BULK_QUERY_PARAMS_PARAM)
            .build();
    }

    private static ParameterSpec byteArrayBodyParameter() {

        return ParameterSpec.builder(BYTE_ARRAY, BODY_PARAM, Modifier.FINAL).addAnnotation(REQUEST_BODY).build();
    }

    private static ParameterSpec optionalContentTypeHeader() {

        return ParameterSpec.builder(ClassName.get(String.class), CONTENT_TYPE_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, CONTENT_TYPE_HEADER)
                .addMember(REQUIRED, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static ParameterSpec preferHeaderParameter() {

        final ParameterizedTypeName nullableStringList
            = ParameterizedTypeName.get(ClassName.get(List.class), ClassName.get(String.class));
        return ParameterSpec.builder(nullableStringList, PREFER_HEADERS_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$S", PREFER_HEADER_VALUE)
                .addMember(REQUIRED, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static ParameterSpec bulkQueryParamsParameter() {

        return ParameterSpec.builder(SpringClassNames.BULK_QUERY_PARAMS, BULK_QUERY_PARAMS_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
    }

    private static ParameterSpec typedFilterModelAttribute(final EntityMetadata metadata) {

        final ClassName typedFilterRequest
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
        return ParameterSpec.builder(typedFilterRequest, FILTER_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
    }
}
