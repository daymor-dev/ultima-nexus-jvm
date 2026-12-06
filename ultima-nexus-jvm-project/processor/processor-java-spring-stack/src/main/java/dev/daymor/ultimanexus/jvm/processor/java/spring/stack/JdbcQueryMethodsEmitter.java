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

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the read methods of a generated Spring Data JDBC output adapter: the
 * lookup and existence check by id, the page, the counts and the aggregate.
 *
 * <p>
 * Split from {@link JdbcOutputAdapterGenerator}, which decides which methods
 * an entity's surface has and emits its writes, so each read is emitted in one
 * place together with the narrowing {@link JdbcOwnershipEmitter} gives it for
 * an owned entity. An unowned entity's reads are the plain template and
 * executor calls.
 * </p>
 *
 * {@snippet :
 *
 * JdbcQueryMethodsEmitter queries = new JdbcQueryMethodsEmitter(ownership, softDelete, metadata, true);
 * builder.addMethod(queries.findById(entityType, domainType, idType));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcQueryMethodsEmitter {

    /** The injected aggregate-template field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The injected aggregate-executor field name. */
    private static final String AGGREGATE_EXECUTOR_FIELD = "aggregateExecutor";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The filter parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The query parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The {@code count} method name. */
    private static final String COUNT = "count";

    /** The {@code aggregate} method and parameter name. */
    private static final String AGGREGATE_NAME = "aggregate";

    /** Statement returning a generated expression. */
    private static final String RETURN_EXPRESSION = "return $L";

    /** Emits the row-ownership narrowing of an owned entity's reads. */
    private final JdbcOwnershipEmitter ownership;

    /** Emits the visibility restriction of a soft-deleting entity's reads. */
    private final JdbcSoftDeleteEmitter trash;

    /** Whether the filtered find surface is enabled. */
    private final boolean filterEnabled;

    /**
     * Creates the read-method emission for one entity.
     *
     * @param ownershipEmitter the entity's ownership narrowing.
     * @param softDelete       the entity's soft-delete emitter.
     * @param metadata         the entity metadata.
     * @param filterFindAll    whether the filtered find surface is enabled.
     */
    JdbcQueryMethodsEmitter(
        final JdbcOwnershipEmitter ownershipEmitter, final JdbcSoftDeleteEmitter softDelete,
        final EntityMetadata metadata, final boolean filterFindAll) {

        this.ownership = ownershipEmitter;
        this.trash = softDelete;
        this.filterEnabled = filterFindAll;
    }

    /**
     * Emits the lookup by id.
     *
     * @param  entityType the stored entity type.
     * @param  domainType the domain type the port speaks.
     * @param  idType     the entity's id type.
     * @return            the method.
     */
    MethodSpec findById(final ClassName entityType, final ClassName domainType, final TypeName idType) {

        final MethodSpec.Builder builder = MethodSpec.methodBuilder("findById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(idParameter(idType));

        final CodeBlock lookup = lookup(entityType);

        if (!entityType.equals(domainType)) {

            return builder.addStatement("return $L.map($N::toDomain)", lookup, MAPPER_FIELD).build();
        }
        return builder.addStatement(RETURN_EXPRESSION, lookup).build();
    }

    /**
     * The expression of the optional entity a read by id resolves, narrowed exactly as {@link #findById} narrows it.
     *
     * @param  entityType the stored entity type.
     * @return            the expression.
     */
    CodeBlock lookup(final ClassName entityType) {

        if (ownership.applies()) {

            return ownership.findById(ID_PARAM);
        }

        if (trash.applies()) {

            return CodeBlock.of("$N.findVisible($N)", JdbcSoftDeleteEmitter.FIELD_NAME, ID_PARAM);
        }
        return CodeBlock.of("$T.ofNullable($N.findById($N, $T.class))", SpringClassNames.OPTIONAL, TEMPLATE_FIELD,
            ID_PARAM, entityType);
    }

    /**
     * Emits the existence check by id.
     *
     * @param  entityType the stored entity type.
     * @param  idType     the entity's id type.
     * @return            the method.
     */
    MethodSpec existsById(final ClassName entityType, final TypeName idType) {

        final CodeBlock exists;

        if (ownership.applies()) {

            exists = ownership.existsById(ID_PARAM);
        } else if (trash.applies()) {

            exists = CodeBlock.of("$N.existsVisible($N)", JdbcSoftDeleteEmitter.FIELD_NAME, ID_PARAM);
        } else {

            exists = CodeBlock.of("$N.existsById($N, $T.class)", TEMPLATE_FIELD, ID_PARAM, entityType);
        }
        return MethodSpec.methodBuilder("existsById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(idParameter(idType))
            .addStatement(RETURN_EXPRESSION, exists)
            .build();
    }

    /**
     * Emits the page read, filtered when the surface is.
     *
     * @param  domainType the domain type the port speaks.
     * @param  mapped     whether results cross the entity mapper.
     * @return            the method.
     */
    MethodSpec findAll(final ClassName domainType, final boolean mapped) {

        final ParameterizedTypeName queryOfDomain
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, domainType);
        final ParameterizedTypeName pageOfDomain = ParameterizedTypeName.get(JdbcStackClassNames.PAGE, domainType);
        final MethodSpec.Builder builder = MethodSpec.methodBuilder("findAll")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(pageOfDomain);

        if (filterEnabled) {

            builder.addParameter(filterParameter());
        }
        builder.addParameter(ParameterSpec.builder(queryOfDomain, QUERY_PARAM).addModifiers(Modifier.FINAL).build());
        appendFindAllBody(builder, mapped);
        return builder.build();
    }

    /**
     * Emits the unfiltered and the filtered count.
     *
     * @param builder the adapter type being built.
     */
    void addCounts(final TypeSpec.Builder builder) {

        final CodeBlock everyRow;
        final CodeBlock filtered;

        if (ownership.applies()) {

            everyRow = CodeBlock.of("return $N.count($T.empty(), $L)", EXECUTOR_FIELD, SpringClassNames.FILTER_REQUEST,
                ownership.restriction());
            filtered = CodeBlock.of("return $N.count($N, $L)", EXECUTOR_FIELD, FILTER_PARAM, ownership.restriction());
        } else {

            everyRow = CodeBlock.of("return $N.count()", EXECUTOR_FIELD);
            filtered = CodeBlock.of("return $N.count($N)", EXECUTOR_FIELD, FILTER_PARAM);
        }
        builder.addMethod(MethodSpec.methodBuilder(COUNT)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addStatement(everyRow)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(COUNT)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addParameter(filterParameter())
            .addStatement(filtered)
            .build());
    }

    /**
     * Emits the aggregate.
     *
     * @return the method.
     */
    MethodSpec aggregate() {

        final ParameterizedTypeName mapStringObject
            = ParameterizedTypeName.get(SpringClassNames.MAP, ClassName.get(String.class), ClassName.get(Object.class));
        final ParameterizedTypeName listOfRows = ParameterizedTypeName.get(SpringClassNames.LIST, mapStringObject);
        return MethodSpec.methodBuilder(AGGREGATE_NAME)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfRows)
            .addParameter(ParameterSpec.builder(SpringClassNames.AGGREGATE_REQUEST, AGGREGATE_NAME)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(filterParameter())
            .addStatement("return $N.aggregate(" + AGGREGATE_NAME + ", $N$L)", AGGREGATE_EXECUTOR_FIELD, FILTER_PARAM,
                aggregateNarrowing())
            .build();
    }

    private CodeBlock aggregateNarrowing() {

        if (ownership.applies()) {

            return ownership.aggregateArguments();
        }
        return CodeBlock.of("");
    }

    private void appendFindAllBody(final MethodSpec.Builder builder, final boolean mapped) {

        final String query;
        final String trailer;

        if (mapped) {

            query = QUERY_PARAM + ".cast()";
            trailer = ".map($N::toDomain)";
        } else {

            query = QUERY_PARAM;
            trailer = "";
        }
        final List<Object> args = new ArrayList<>(5);
        args.add(EXECUTOR_FIELD);

        if (ownership.applies()) {

            args.add(filterArgument());
            args.add(ownership.restriction());
        } else if (filterEnabled) {

            args.add(FILTER_PARAM);
        }
        args.add(query);

        if (mapped) {

            args.add(MAPPER_FIELD);
        }
        builder.addStatement(findAllFormat() + trailer, args.toArray());
    }

    private String findAllFormat() {

        if (ownership.applies()) {

            return "return $N.findAll($L, $L, $L)";
        }

        if (filterEnabled) {

            return "return $N.findAll($N, $L)";
        }
        return "return $N.findAll($L)";
    }

    // An owned read always joins the owner restriction to a filter, so an unfiltered surface passes the
    // empty one: the restriction is what narrows the rows, not the caller's request.
    private CodeBlock filterArgument() {

        if (filterEnabled) {

            return CodeBlock.of("$N", FILTER_PARAM);
        }
        return CodeBlock.of("$T.empty()", SpringClassNames.FILTER_REQUEST);
    }

    private static ParameterSpec filterParameter() {

        return ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    private static ParameterSpec idParameter(final TypeName idType) {

        return ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build();
    }
}
