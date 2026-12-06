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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * The delegating overrides the OpenAPI weave decorates on a generated reactive controller.
 *
 * <p>
 * A reactive handler returns a {@code Mono}, so its signature is not the servlet one the blocking weave
 * re-declares. Each override here repeats the signature of the framework mixin handler, delegates to it, and
 * exists only to carry the annotations; the request mapping is inherited from the mixin. The handlers are
 * listed for the surfaces the controller actually serves: the single read, the page, the filtered count and
 * aggregate, and the single-entity writes. The streaming read has no response matrix and is left to springdoc.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class ReactiveCrudOverrides {

    /** Package of the reactive controller mixins. */
    private static final String REST = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** The reactive single-value publisher every handler returns. */
    private static final ClassName MONO = ClassName.get("reactor.core.publisher", "Mono");

    /** Binds a typed record from the query string. */
    private static final ClassName MODEL_ATTRIBUTE
        = ClassName.get("org.springframework.web.bind.annotation", "ModelAttribute");

    /** The page envelope of a collection read. */
    private static final ClassName PAGE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.pagination", "Page");

    /** The raw body type of a patch. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** The statement delegating to the mixin handler. */
    private static final String DELEGATE = "return $T.super.$N($L)";

    /** The request-body parameter name. */
    private static final String BODY = "body";

    /** The typed filter parameter name. */
    private static final String FILTER = "filter";

    /** The page query parameter name. */
    private static final String QUERY = "query";

    /** The {@code If-Match} parameter name. */
    private static final String IF_MATCH = "ifMatch";

    /** The {@code If-Unmodified-Since} parameter name. */
    private static final String IF_UNMODIFIED_SINCE = "ifUnmodifiedSince";

    /** The {@code If-Match} header constant of {@code HttpHeaders}. */
    private static final String IF_MATCH_HEADER = "IF_MATCH";

    /** The {@code If-Unmodified-Since} header constant of {@code HttpHeaders}. */
    private static final String IF_UNMODIFIED_SINCE_HEADER = "IF_UNMODIFIED_SINCE";

    /** The {@code findById} handler of the mixins. */
    private static final String FIND_BY_ID_METHOD = "findById";

    /** The {@code findAllPaged} handler of the mixins. */
    private static final String FIND_ALL_METHOD = "findAllPaged";

    /** The {@code count} handler of the mixins. */
    private static final String COUNT_METHOD = "count";

    /** The {@code aggregateFiltered} handler of the mixins. */
    private static final String AGGREGATE_METHOD = "aggregateFiltered";

    /** The {@code save} handler of the mixins. */
    private static final String SAVE_METHOD = "save";

    /** The {@code updateById} handler of the mixins. */
    private static final String UPDATE_BY_ID_METHOD = "updateById";

    /** The {@code patchById} handler of the mixins. */
    private static final String PATCH_BY_ID_METHOD = "patchById";

    /** The delete handler. */
    private static final String DELETE_BY_ID = "deleteById";

    private ReactiveCrudOverrides() {

        // Not instantiable
    }

    /**
     * Lists the handlers to decorate for the entity's operation set.
     *
     * @param  metadata the entity.
     * @param  shape    the surfaces and wire types the controller serves.
     * @return          the handlers, reads first.
     */
    public static List<CrudOpenApiWeave.CrudHandler> handlers(final EntityMetadata metadata, final Shape shape) {

        final List<CrudOpenApiWeave.CrudHandler> handlers = new ArrayList<>();

        if (metadata.operations().hasFindById()) {

            handlers.add(handler(FIND_BY_ID_METHOD, OperationKind.FIND_BY_ID, () -> findById(metadata, shape)));
        }

        if (metadata.operations().hasFindAll()) {

            handlers.add(handler(FIND_ALL_METHOD, OperationKind.FIND_ALL, () -> findAllPaged(metadata, shape)));
        }

        if (shape.countEnabled()) {

            handlers.add(handler(COUNT_METHOD, OperationKind.COUNT, () -> count(metadata)));
        }

        if (shape.aggregateEnabled()) {

            handlers.add(handler(AGGREGATE_METHOD, OperationKind.AGGREGATE, () -> aggregate(metadata)));
        }
        addWrites(handlers, metadata, shape);
        return handlers;
    }

    private static void addWrites(
        final List<CrudOpenApiWeave.CrudHandler> handlers, final EntityMetadata metadata, final Shape shape) {

        if (metadata.operations().exposesSave()) {

            handlers.add(handler(SAVE_METHOD, OperationKind.SAVE, () -> save(metadata, shape)));
        }

        if (metadata.operations().hasUpdateById()) {

            handlers.add(handler(UPDATE_BY_ID_METHOD, OperationKind.UPDATE, () -> updateById(metadata, shape)));
        }

        if (metadata.operations().hasPatchById()) {

            handlers.add(handler(PATCH_BY_ID_METHOD, OperationKind.PATCH, () -> patchById(metadata, shape)));
        }

        if (metadata.operations().hasDeleteById()) {

            handlers.add(handler(DELETE_BY_ID, OperationKind.DELETE_BY_ID, () -> deleteById(metadata)));
        }
    }

    private static CrudOpenApiWeave.CrudHandler handler(
        final String method, final OperationKind kind, final Supplier<MethodSpec> override) {

        return new CrudOpenApiWeave.CrudHandler(method, kind, override);
    }

    private static MethodSpec findById(final EntityMetadata metadata, final Shape shape) {

        return base(FIND_BY_ID_METHOD, entityReply(shape.responseType()))
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerFindById"), FIND_BY_ID_METHOD, "id")
            .build();
    }

    private static MethodSpec findAllPaged(final EntityMetadata metadata, final Shape shape) {

        final TypeName reply = monoOf(ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY,
            ParameterizedTypeName.get(PAGE, shape.responseType())));
        final ParameterSpec query
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, metadata.entityTypeName()), QUERY,
                    Modifier.FINAL)
                .build();

        if (shape.filterEnabled()) {

            return base(FIND_ALL_METHOD, reply).addParameter(filterParameter(metadata))
                .addParameter(query)
                .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerFindAllFiltered"), FIND_ALL_METHOD,
                    "filter, query")
                .build();
        }
        return base(FIND_ALL_METHOD, reply).addParameter(query)
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerFindAllPaged"), FIND_ALL_METHOD, QUERY)
            .build();
    }

    private static MethodSpec count(final EntityMetadata metadata) {

        return base(COUNT_METHOD, entityReply(ClassName.get(Long.class))).addParameter(filterParameter(metadata))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerCountFiltered"), COUNT_METHOD, FILTER)
            .build();
    }

    private static MethodSpec aggregate(final EntityMetadata metadata) {

        final TypeName rows = ParameterizedTypeName.get(ClassName.get(List.class),
            ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class),
                ClassName.OBJECT.annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build())));
        final ParameterSpec aggregate = ParameterSpec
            .builder(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "AggregateRequest"),
                "aggregate", Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
        return base(AGGREGATE_METHOD, entityReply(rows)).addParameter(aggregate)
            .addParameter(filterParameter(metadata))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerAggregateFiltered"), AGGREGATE_METHOD,
                "aggregate, filter")
            .build();
    }

    private static MethodSpec save(final EntityMetadata metadata, final Shape shape) {

        final String mixin;

        if (metadata.owned()) {

            mixin = "ReactiveControllerSaveOwned";
        } else {

            mixin = "ReactiveControllerSave";
        }
        return base(SAVE_METHOD, entityReply(shape.responseType()))
            .addParameter(RequestBodyValidation.createRequestBodyParameter(metadata, shape.requestType(), BODY))
            .addStatement(DELEGATE, ClassName.get(REST, mixin), SAVE_METHOD, BODY)
            .build();
    }

    private static MethodSpec updateById(final EntityMetadata metadata, final Shape shape) {

        return base(UPDATE_BY_ID_METHOD, entityReply(shape.responseType()))
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(RequestBodyValidation.requestBodyParameter(metadata, shape.requestType(), BODY))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH, IF_MATCH_HEADER))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerUpdateById"), UPDATE_BY_ID_METHOD,
                "id, body, ifMatch, ifUnmodifiedSince")
            .build();
    }

    private static MethodSpec patchById(final EntityMetadata metadata, final Shape shape) {

        return base(PATCH_BY_ID_METHOD, entityReply(shape.responseType()))
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(ParameterSpec.builder(BYTE_ARRAY, BODY, Modifier.FINAL)
                .addAnnotation(SpringWebClassNames.REQUEST_BODY)
                .build())
            .addParameter(OverrideParameters.optionalHeaderParameter("contentType", "CONTENT_TYPE"))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH, IF_MATCH_HEADER))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerPatchById"), PATCH_BY_ID_METHOD,
                "id, body, contentType, ifMatch, ifUnmodifiedSince")
            .build();
    }

    private static MethodSpec deleteById(final EntityMetadata metadata) {

        return base(DELETE_BY_ID, entityReply(ClassName.get(Void.class)))
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_MATCH, IF_MATCH_HEADER))
            .addParameter(OverrideParameters.optionalHeaderParameter(IF_UNMODIFIED_SINCE, IF_UNMODIFIED_SINCE_HEADER))
            .addStatement(DELEGATE, ClassName.get(REST, "ReactiveControllerDeleteById"), DELETE_BY_ID,
                "id, ifMatch, ifUnmodifiedSince")
            .build();
    }

    private static ParameterSpec filterParameter(final EntityMetadata metadata) {

        return ParameterSpec
            .builder(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "FilterRequest"), FILTER,
                Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
    }

    private static MethodSpec.Builder base(final String name, final TypeName returns) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns);
    }

    private static TypeName entityReply(final TypeName body) {

        return monoOf(ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, body));
    }

    private static TypeName monoOf(final TypeName inner) {

        return ParameterizedTypeName.get(MONO, inner);
    }

    /**
     * The surfaces and wire types a reactive controller serves.
     *
     * @param requestType      the request body type of a write.
     * @param responseType     the response body type of a read or write.
     * @param filterEnabled    whether the page binds the entity's typed filter record.
     * @param countEnabled     whether the filtered count is served.
     * @param aggregateEnabled whether the grouped aggregate is served.
     */
    public record Shape(
        TypeName requestType, TypeName responseType, boolean filterEnabled, boolean countEnabled,
        boolean aggregateEnabled) {

    }
}
