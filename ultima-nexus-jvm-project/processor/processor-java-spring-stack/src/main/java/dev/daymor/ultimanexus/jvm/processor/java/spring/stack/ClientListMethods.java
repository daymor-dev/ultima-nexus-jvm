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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits the generated typed client's list methods — {@code findAll} and
 * {@code count} — that carry the entity's typed filter and paging.
 *
 * <p>
 * Kept out of {@link TypedClientGenerator} because these two methods are richer
 * than the uniform item-level operations: each flattens the generated
 * {@code {Entity}FilterRequest} into one query parameter per filter component
 * (form-style, the shape the server's {@code @ModelAttribute} binding consumes),
 * {@code findAll} additionally sends {@code page} / {@code size} / {@code sort}
 * and decodes the paged response into a neutral {@code ClientPage}. The filter
 * components are read from {@link QueryRequestComponents}, the same source that
 * generated the {@code {Entity}FilterRequest} record, so the client's query keys
 * never drift from the record's fields.
 * </p>
 *
 * {@snippet :
 *
 * new ClientListMethods(metadata, "companies", "", queryConfig).appendTo(clientTypeBuilder);
 * }
 *
 * @author Malcolm Rozé
 * @see    TypedClientGenerator
 * @since  0.9.0
 */
final class ClientListMethods {

    /** The filter method-parameter name. */
    private static final String FILTER = "filter";

    /** The page-number query parameter and method-parameter name. */
    private static final String PAGE = "page";

    /** The page-size query parameter and method-parameter name. */
    private static final String SIZE = "size";

    /** The sort query parameter and method-parameter name. */
    private static final String SORT = "sort";

    /** The count sub-resource path. */
    private static final String COUNT_PATH = "/count";

    /** The aggregate sub-resource path. */
    private static final String AGGREGATE_PATH = "/aggregate";

    /** The soft-delete trash sub-resource path. */
    private static final String DELETED_PATH = "/deleted";

    /** The resource-root path. */
    private static final String ROOT = "/";

    /** The paged-list operation name. */
    private static final String FIND_ALL = "findAll";

    /** The count operation name. */
    private static final String COUNT = "count";

    /** The soft-deleted-list operation name. */
    private static final String FIND_ALL_DELETED = "findAllDeleted";

    /** The injected transport field name. */
    private static final String TRANSPORT = "transport";

    /** The local response variable name. */
    private static final String RESPONSE = "response";

    /** JavaPoet format for a query-parameter binding. */
    private static final String QUERY_PARAM_FORMAT = ".queryParameter($S, $N)";

    /** JavaPoet format for a response-type binding. */
    private static final String RESPONSE_TYPE_FORMAT = ".responseType($T.class)";

    /** JavaPoet format for the response element-type binding. */
    private static final String ELEMENT_TYPE_FORMAT = ".elementType($T.class)";

    /** JavaPoet fragment closing the request builder. */
    private static final String BUILD_FORMAT = ".build()";

    /** JavaPoet format for the send-and-capture statement. */
    private static final String SEND_FORMAT = "final $T $N = $N.send($L)";

    /** JavaPoet format for the cast-and-return statement. */
    private static final String RETURN_BODY_FORMAT = "return ($T) $N.body()";

    /** Entity metadata supplying the id, filter, and response types. */
    private final EntityMetadata metadata;

    /** Logical service name the client's calls target. */
    private final String service;

    /** Base-path override, or empty to use the derived REST path. */
    private final String basePath;

    /** Query configuration supplying the typed-filter component shape. */
    private final QueryConfig queryConfig;

    /**
     * Creates a list-method emitter for the entity's typed client.
     *
     * @param metadata    the entity metadata.
     * @param service     the logical service name.
     * @param basePath    the base-path override, or empty.
     * @param queryConfig the resolved query configuration.
     */
    ClientListMethods(
        final EntityMetadata metadata, final String service, final String basePath, final QueryConfig queryConfig) {

        this.metadata = metadata;
        this.service = service;
        this.basePath = basePath;
        this.queryConfig = queryConfig;
    }

    /**
     * Appends the {@code findAll} and {@code count} methods the entity's
     * operation set enables.
     *
     * @param builder the client type being built.
     */
    void appendTo(final TypeSpec.Builder builder) {

        if (metadata.operations().hasFindAll()) {

            builder.addMethod(findAllMethod());
        }

        if (metadata.operations().hasCount()) {

            builder.addMethod(countMethod());
        }

        if (metadata.operations().hasDeleteById() && metadata.restorable()) {

            builder.addMethod(findAllDeletedMethod());
        }

        if (ClientAggregateSurface.of(metadata, queryConfig).isPresent()) {

            builder.addMethod(ClientAggregateMethod.of(metadata, requestBuilder(AGGREGATE_PATH),
                this::appendFilterParameters, filterParameter()));
        }
    }

    private MethodSpec findAllDeletedMethod() {

        final ClassName response = DomainTypes.responseOf(metadata);
        final ParameterizedTypeName listType = ParameterizedTypeName.get(ClientClassNames.LIST, response);

        return MethodSpec.methodBuilder(FIND_ALL_DELETED)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(uncheckedSuppression())
            .returns(listType)
            .addCode(findAllDeletedBody(response))
            .build();
    }

    private CodeBlock findAllDeletedBody(final ClassName response) {

        final CodeBlock.Builder request = requestBuilder(DELETED_PATH);
        request.add(RESPONSE_TYPE_FORMAT, ClientClassNames.LIST).add(ELEMENT_TYPE_FORMAT, response).add(BUILD_FORMAT);
        return CodeBlock.builder()
            .addStatement(SEND_FORMAT, ClientClassNames.CLIENT_RESPONSE, RESPONSE, TRANSPORT, request.build())
            .addStatement(RETURN_BODY_FORMAT, ParameterizedTypeName.get(ClientClassNames.LIST, response), RESPONSE)
            .build();
    }

    private MethodSpec findAllMethod() {

        final ClassName response = DomainTypes.responseOf(metadata);
        final ParameterizedTypeName pageType = ParameterizedTypeName.get(ClientClassNames.CLIENT_PAGE, response);

        return MethodSpec.methodBuilder(FIND_ALL)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(uncheckedSuppression())
            .returns(pageType)
            .addParameter(filterParameter())
            .addParameter(pagingParameter(PAGE))
            .addParameter(pagingParameter(SIZE))
            .addParameter(sortParameter())
            .addCode(findAllBody(response))
            .build();
    }

    private CodeBlock findAllBody(final ClassName response) {

        final CodeBlock.Builder request = requestBuilder(ROOT);
        appendFilterParameters(request);
        request.add(QUERY_PARAM_FORMAT, PAGE, PAGE)
            .add(QUERY_PARAM_FORMAT, SIZE, SIZE)
            .add(QUERY_PARAM_FORMAT, SORT, SORT)
            .add(RESPONSE_TYPE_FORMAT, ClientClassNames.CLIENT_PAGE)
            .add(ELEMENT_TYPE_FORMAT, response)
            .add(BUILD_FORMAT);
        return CodeBlock.builder()
            .addStatement(SEND_FORMAT, ClientClassNames.CLIENT_RESPONSE, RESPONSE, TRANSPORT, request.build())
            .addStatement(RETURN_BODY_FORMAT, ParameterizedTypeName.get(ClientClassNames.CLIENT_PAGE, response),
                RESPONSE)
            .build();
    }

    private MethodSpec countMethod() {

        return MethodSpec.methodBuilder(COUNT)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.LONG.box())
            .addParameter(filterParameter())
            .addCode(countBody())
            .build();
    }

    private CodeBlock countBody() {

        final CodeBlock.Builder request = requestBuilder(COUNT_PATH);
        appendFilterParameters(request);
        request.add(RESPONSE_TYPE_FORMAT, TypeName.LONG.box()).add(BUILD_FORMAT);
        return CodeBlock.builder()
            .addStatement(SEND_FORMAT, ClientClassNames.CLIENT_RESPONSE, RESPONSE, TRANSPORT, request.build())
            .addStatement(RETURN_BODY_FORMAT, TypeName.LONG.box(), RESPONSE)
            .build();
    }

    private static AnnotationSpec uncheckedSuppression() {

        return AnnotationSpec.builder(SuppressWarnings.class).addMember("value", "$S", "unchecked").build();
    }

    private CodeBlock.Builder requestBuilder(final String pathTemplate) {

        return CodeBlock.builder()
            .add("$T.builder($T.$L, $S, $S)", ClientClassNames.CLIENT_REQUEST, ClientClassNames.CLIENT_METHOD, "GET",
                service, pathOf(pathTemplate));
    }

    private void appendFilterParameters(final CodeBlock.Builder request) {

        for (final QueryRequestComponent component: QueryRequestComponents.of(queryConfig)) {

            request.add(".queryParameter($S, $N.$N())", component.name(), FILTER, component.name());
        }
    }

    private ParameterSpec filterParameter() {

        return ParameterSpec.builder(DomainTypes.filterRequestOf(metadata), FILTER)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    private static ParameterSpec pagingParameter(final String name) {

        return ParameterSpec.builder(ClassName.get(Integer.class), name).addModifiers(Modifier.FINAL).build();
    }

    private static ParameterSpec sortParameter() {

        return ParameterSpec.builder(ClassName.get(String.class), SORT).addModifiers(Modifier.FINAL).build();
    }

    private String pathOf(final String pathTemplate) {

        final String base = resourceBase();

        if (ROOT.equals(pathTemplate)) {

            return base;
        }
        return base + pathTemplate;
    }

    private String resourceBase() {

        if (basePath.isEmpty()) {

            return metadata.restPath();
        }
        return basePath;
    }
}
