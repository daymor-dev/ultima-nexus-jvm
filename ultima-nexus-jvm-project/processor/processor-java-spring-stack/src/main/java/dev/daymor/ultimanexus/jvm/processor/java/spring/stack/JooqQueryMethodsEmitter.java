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

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the read methods of a generated jOOQ output adapter: the lookup and
 * existence check by id, the page, the counts and the aggregate.
 *
 * <p>
 * Split from {@link JooqOutputAdapterGenerator}, which decides which methods
 * an entity's surface has and emits its writes, so each read is emitted in one
 * place together with the owner condition {@link JooqOwnershipEmitter} joins to
 * it for an owned entity. An unowned entity's reads are the plain DSL and
 * executor calls.
 * </p>
 *
 * {@snippet :
 *
 * JooqQueryMethodsEmitter queries
 *     = new JooqQueryMethodsEmitter(ownership, softDelete, tablesType, "NOTE", false, true);
 * builder.addMethod(queries.existsById(idType));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqQueryMethodsEmitter {

    /** The injected {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** A condition followed by the conjunct appended to it. */
    private static final String CONJOINED = "$L$L";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The select of the stored entity by a condition, up to the optional entity it fetches. */
    private static final String SELECT_ENTITY = "$N.selectFrom($T.$L).where($L).fetchOptionalInto($T.class)";

    /** The filter parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The query parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The id column member every generated table carries. */
    private static final String ID_MEMBER = "ID";

    /** The {@code count} method name. */
    private static final String COUNT = "count";

    /** The {@code aggregate} method and parameter name. */
    private static final String AGGREGATE_NAME = "aggregate";

    /** The trailing call mapping a fetched entity into the domain model. */
    private static final String TO_DOMAIN_MAP = ".map($N::toDomain)";

    /** Filtered find-all delegation to the query executor. */
    private static final String FIND_ALL_FILTERED_STATEMENT = "return $N.findAll($N, $L)";

    /** Find-all delegation of an owned entity, joining the owner restriction to the filter. */
    private static final String OWNED_FIND_ALL_STATEMENT = "return $N.findAll($L, $L, $L)";

    /** Unfiltered find-all delegation to the query executor. */
    private static final String FIND_ALL_STATEMENT = "return $N.findAll($L)";

    /** Emits the owner condition of an owned entity's reads. */
    private final JooqOwnershipEmitter ownership;

    /** Emits the visibility restriction of a soft-deleting entity's reads. */
    private final JooqSoftDeleteEmitter trash;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant on {@link #tablesType}. */
    private final String tableConstant;

    /** Whether a fetched row is hydrated with its relationships before it is returned. */
    private final boolean hydrated;

    /** Whether the filtered find surface is enabled. */
    private final boolean filterEnabled;

    /** The tenant confinement of the entity's table. */
    private final JooqTenantScope tenancy;

    /**
     * Creates the read-method emission for one entity.
     *
     * @param ownershipEmitter the entity's ownership narrowing.
     * @param softDelete       the entity's soft-delete emitter.
     * @param tables           the generated {@code Tables} class.
     * @param table            the entity's table constant on it.
     * @param hydrates         whether a fetched row is hydrated with its relationships.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param tenantScope      the tenant confinement of the entity's table.
     */
    JooqQueryMethodsEmitter(
        final JooqOwnershipEmitter ownershipEmitter, final JooqSoftDeleteEmitter softDelete, final ClassName tables,
        final String table, final boolean hydrates, final boolean filterFindAll, final JooqTenantScope tenantScope) {

        this.ownership = ownershipEmitter;
        this.tenancy = tenantScope;
        this.trash = softDelete;
        this.tablesType = tables;
        this.tableConstant = table;
        this.hydrated = hydrates;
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

        final boolean mapped = !entityType.equals(domainType);
        final StringBuilder format
            = new StringBuilder("return $N.selectFrom($T.$L).where($L).fetchOptionalInto($T.class)");

        format.append(hydration());
        final List<Object> args = new ArrayList<>(6);
        args.add(DSL_FIELD);
        args.add(tablesType);
        args.add(tableConstant);
        args.add(readableIdCondition());
        args.add(entityType);

        if (mapped) {

            format.append(TO_DOMAIN_MAP);
            args.add(MAPPER_FIELD);
        }
        return MethodSpec.methodBuilder("findById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(format.toString(), args.toArray())
            .build();
    }

    /**
     * Emits the expression reading back the row a field write has just changed.
     *
     * <p>
     * The row is addressed by id alone: the write that changed it already proved it lay within the caller's
     * writable scope, so the read-back does not narrow again.
     * </p>
     *
     * @param  entityType the stored entity type.
     * @param  domainType the domain type the port speaks.
     * @param  idMatch    the condition matching the row by id.
     * @return            the expression yielding the optional domain row.
     */
    CodeBlock writtenRow(final ClassName entityType, final ClassName domainType, final CodeBlock idMatch) {

        final CodeBlock.Builder row = CodeBlock.builder()
            .add(SELECT_ENTITY, DSL_FIELD, tablesType, tableConstant, CodeBlock.of(CONJOINED, idMatch, tenancy.and()),
                entityType)
            .add(hydration());

        if (!entityType.equals(domainType)) {

            row.add(TO_DOMAIN_MAP, MAPPER_FIELD);
        }
        return row.build();
    }

    /**
     * The expression of the optional stored entity a read by id resolves, narrowed exactly as {@link #findById}
     * narrows it, so a row the caller cannot read is absent here too.
     *
     * @param  entityType the stored entity type.
     * @return            the expression yielding the optional entity.
     */
    CodeBlock entityLookup(final ClassName entityType) {

        return CodeBlock.builder()
            .add(SELECT_ENTITY, DSL_FIELD, tablesType, tableConstant, readableIdCondition(), entityType)
            .add(hydration())
            .build();
    }

    /**
     * Emits the existence check by id.
     *
     * @param  idType the entity's id type.
     * @return        the method.
     */
    MethodSpec existsById(final TypeName idType) {

        return MethodSpec.methodBuilder("existsById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.fetchExists($T.$L, $L)", DSL_FIELD, tablesType, tableConstant,
                readableIdCondition())
            .build();
    }

    /**
     * Emits the page read, filtered when the surface is.
     *
     * @param  entityType the stored entity type.
     * @param  domainType the domain type the port speaks.
     * @return            the method.
     */
    MethodSpec findAll(final ClassName entityType, final ClassName domainType) {

        final boolean mapped = !entityType.equals(domainType);
        // The query executor reads rows into the entity, so a query typed on the domain model is
        // cast across the mapper boundary and its results mapped back out.
        final ParameterizedTypeName queryOfEntity
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, domainType);
        final MethodSpec.Builder builder = MethodSpec.methodBuilder("findAll")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, domainType));

        if (filterEnabled) {

            builder.addParameter(filterParameter());
        }
        builder.addParameter(ParameterSpec.builder(queryOfEntity, QUERY_PARAM).addModifiers(Modifier.FINAL).build());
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

        if (ownership.applies()) {

            everyRow = CodeBlock.of("return $N.count($T.empty()$L)", EXECUTOR_FIELD, SpringClassNames.FILTER_REQUEST,
                readRestriction());
        } else {

            everyRow = CodeBlock.of("return $N.count()", EXECUTOR_FIELD);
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
            .addStatement("return $N.count($N$L)", EXECUTOR_FIELD, FILTER_PARAM, readRestriction())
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
            .addStatement("return $N.aggregate(" + AGGREGATE_NAME + ", $N$L)", EXECUTOR_FIELD, FILTER_PARAM,
                readRestriction())
            .build();
    }

    // The mapper argument is only supplied when the format actually carries its placeholder; passing it
    // unconditionally leaves an unconsumed argument and JavaPoet rejects the format.
    private void appendFindAllBody(final MethodSpec.Builder builder, final boolean mapped) {

        final StringBuilder format = new StringBuilder(findAllFormat());
        final List<Object> args = new ArrayList<>(5);
        args.add(EXECUTOR_FIELD);

        if (ownership.applies()) {

            args.add(filterArgument());
            args.add(ownership.readable());
        } else if (filterEnabled) {

            args.add(FILTER_PARAM);
        }

        format.append(hydration());

        if (mapped) {

            args.add(QUERY_PARAM + ".cast()");
            format.append(TO_DOMAIN_MAP);
            args.add(MAPPER_FIELD);
        } else {

            args.add(QUERY_PARAM);
        }
        builder.addStatement(format.toString(), args.toArray());
    }

    // A fetched row owning relationships is hydrated with them before it leaves the adapter.
    String hydration() {

        if (hydrated) {

            return ".map(this::" + JooqHydrationEmitter.HYDRATE_METHOD + ")";
        }
        return "";
    }

    private String findAllFormat() {

        if (ownership.applies()) {

            return OWNED_FIND_ALL_STATEMENT;
        }

        if (filterEnabled) {

            return FIND_ALL_FILTERED_STATEMENT;
        }
        return FIND_ALL_STATEMENT;
    }

    // An owned read always joins the owner restriction to a filter, so an unfiltered surface passes the
    // empty one: the restriction is what narrows the rows, not the caller's request.
    private CodeBlock filterArgument() {

        if (filterEnabled) {

            return CodeBlock.of("$N", FILTER_PARAM);
        }
        return CodeBlock.of("$T.empty()", SpringClassNames.FILTER_REQUEST);
    }

    // The trailing restriction every read of an owned entity joins to the caller's filter, empty otherwise.
    private CodeBlock readRestriction() {

        if (ownership.applies()) {

            return CodeBlock.of(", $L", ownership.readable());
        }
        return CodeBlock.of("");
    }

    // A lookup of an owned row carries the owner condition, so a row out of scope reads exactly as an absent id.
    private CodeBlock readableIdCondition() {

        return CodeBlock.of(CONJOINED, readableRow(), tenancy.and());
    }

    private CodeBlock readableRow() {

        if (ownership.applies()) {

            return ownership.readableRow(ID_PARAM);
        }

        if (trash.applies()) {

            return CodeBlock.of("$T.$L.$L.eq(id).and($L)", tablesType, tableConstant, ID_MEMBER, trash.visible());
        }
        return CodeBlock.of("$T.$L.$L.eq(id)", tablesType, tableConstant, ID_MEMBER);
    }

    private static ParameterSpec filterParameter() {

        return ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
            .addModifiers(Modifier.FINAL)
            .build();
    }
}
