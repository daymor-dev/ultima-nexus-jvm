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
import java.util.Locale;
import java.util.UUID;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PortInterfaceEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the composed {@code {Entity}OutputPort} interface and its
 * backing {@code {Entity}PersistenceAdapter} {@code @Repository} — a driven
 * output adapter that fulfils the entity's full CRUD output ports over
 * jOOQ's type-safe DSL against the database-derived {@code Tables.*},
 * proving the persistence ports are not JPA-shaped.
 *
 * <p>
 * Emitted when the entity's adapter plan carries the jOOQ output adapter
 * (see {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasJooqOutput()})
 * and the build runs in the {@code full} persistence phase, when the
 * generated tables are on the classpath. Unlike the store-free messaging
 * and HTTP adapters, jOOQ is a relational store, so the adapter keeps the
 * full read-and-write surface.
 * </p>
 *
 * <p>
 * Reads use jOOQ's record mapper — {@code selectFrom(table)…fetchInto(Entity.class)}
 * — which marshals every column by name into the generated entity POJO.
 * Writes are explicit per-column {@code set(field, value)} statements so
 * the write path is deterministic and needs no reflection over the
 * immutable builder entity. The generated {@code id} is read back from the
 * inserted record. The filtered {@code findAll} and {@code count} surfaces
 * delegate to the runtime {@link JooqClassNames#JOOQ_QUERY_EXECUTOR}, which
 * translates the framework filter and page request into a jOOQ
 * {@code Condition} and offset / keyset-cursor pagination.
 * </p>
 *
 * <p>
 * For an entity declaring row ownership every read and write is narrowed to
 * the caller's rows; {@code JooqOwnershipEmitter} decides how.
 * </p>
 *
 * <p>
 * An updatable entity also gets {@code updateByIdIf}, the compare-and-set
 * write: one {@code UPDATE} carrying the caller's condition, whose
 * affected-row count is the answer.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> files
 *     = new JooqOutputAdapterGenerator(metadata, "proc.Name", true, true, false, bulkConfig, "com.example.jooq")
 *         .generate();
 *
 * // Produces:
 * // @Repository
 * // public final class AccountPersistenceAdapter implements AccountOutputPort {
 * // public AccountEntity save(AccountEntity model) {
 * // UUID id = model.getId() == null ? UUID.randomUUID() : model.getId();
 * // dsl.insertInto(ACCOUNT).set(ACCOUNT.ID, id)
 * // .set(ACCOUNT.REFERENCE, model.getReference()).execute();
 * // return model.toBuilder().id(id).build();
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @see    JooqClassNames
 * @since  0.9.0
 */
// The adapter is composed from one emitter per concern (reads, soft delete, ownership, tenancy, references,
// relationships); the coupling is the composition's, each concern being split out already.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects", "PMD.GodClass"
})
public final class JooqOutputAdapterGenerator {

    /** The injected {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The suffix of the conventional generated entity mapper. */
    private static final String ENTITY_MAPPER_SUFFIX = "EntityMapper";

    /** The local holding the entity a domain model was mapped into. */
    private static final String ENTITY_LOCAL = "entity";

    /** Statement mapping the domain model into the entity jOOQ writes. */
    private static final String MAP_TO_ENTITY_STATEMENT = "final $T $N = $N.toEntity($N)";

    /** Field-assignment statement shared by the constructor's assignments. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** The local holding a freshly assigned id. */
    private static final String NEW_ID_LOCAL = "newId";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The local holding how many rows a compare-and-set write changed. */
    private static final String WRITTEN_LOCAL = "written";

    /** The conditional WHERE of a compare-and-set update: id, caller condition, optional scope. */
    private static final String WHERE_EXECUTE = "    .where($L.and($T.toCondition($T.$L, $N))$L)\n    .execute()";

    /** The test for an update that matched no row. */
    private static final String NONE_WRITTEN = "if ($N == 0)";

    /** The answer of an update that matched no row. */
    private static final String RETURN_EMPTY = "return $T.empty()";

    /** One column assignment of an update. */
    private static final String SET_COLUMN = "    .set($T.$L.$L, $L)\n";

    /** The field-selection parameter's name. */
    private static final String FIELDS_PARAM = "fields";

    /** The map collecting the columns a field write sets. */
    private static final String CHANGES_LOCAL = "changes";

    /** The loop variable naming one requested field. */
    private static final String FIELD_LOCAL = "field";

    /** The {@code id} column name. */
    private static final String ID_COLUMN = "id";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The code generator's class holding one constant per table. */
    private static final String TABLES_CLASS = "Tables";

    /** Entity metadata supplying names, id type, columns, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether the filtered find surface is enabled. */
    private final boolean filterEnabled;

    /** Whether the count surface is enabled. */
    private final boolean countEnabled;

    /** Whether the aggregate surface is enabled. */
    private final boolean aggregateEnabled;

    /** The package holding the code generator's {@code Tables} class. */
    private final String tablesPackage;

    /** Emits the relationship half of this adapter. */
    private final JooqRelationshipEmitter relationshipEmitter;

    /** Emits the read-scope check of a reference to an owned entity. */
    private final JooqReferenceScope references;

    /** Emits the row-ownership narrowing of an owned entity's reads and writes. */
    private final JooqOwnershipEmitter ownership;

    /** Emits the read methods, narrowed for an owned entity. */
    private final JooqQueryMethodsEmitter queries;

    /** Emits the lookup by business key. */
    private final JooqBusinessKeyEmitter businessKey;

    /** Emits the soft delete, the restore and the visibility restriction of a soft-deleting entity. */
    private final JooqSoftDeleteEmitter trash;

    /** Emits the confinement of every statement on the table to the current tenant's rows. */
    private final JooqTenantScope tenancy;

    /** The relationships a filter path may start at, resolved by looking the related rows up. */
    private RelationalRelationships relationships = RelationalRelationships.none();

    /**
     * Creates a generator for the entity's jOOQ output adapter.
     *
     * <p>
     * Bulk-write delegation is not yet emitted by the jOOQ backend; the
     * {@code bulk} input keeps the constructor symmetric with the other
     * output-adapter generators for a future increment.
     * </p>
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to
     *                         {@code @Generated}.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateFindAll whether the aggregate surface is enabled.
     * @param bulk             the resolved bulk configuration (not yet
     *                         emitted for jOOQ).
     * @param tables           the package holding the code generator's
     *                         {@code Tables} class.
     */
    public JooqOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean filterFindAll,
        final boolean countSurface, final boolean aggregateFindAll, final BulkConfig bulk, final String tables) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.filterEnabled = filterFindAll;
        this.countEnabled = countSurface;
        this.aggregateEnabled = aggregateFindAll;
        this.tablesPackage = tables;
        final ClassName tablesType = ClassName.get(tables, TABLES_CLASS);
        final String table = NamingConventions.toSnakeCase(entityMetadata.entitySimpleName()).toUpperCase(Locale.ROOT);
        this.tenancy = new JooqTenantScope(entityMetadata, tablesType, table);
        this.relationshipEmitter = new JooqRelationshipEmitter(entityMetadata, tables, tenancy);
        this.ownership = new JooqOwnershipEmitter(entityMetadata, tablesType, table);
        this.references = new JooqReferenceScope(entityMetadata, tablesType, tenancy);
        this.trash = new JooqSoftDeleteEmitter(entityMetadata, tablesType, table, tenancy);
        this.queries = new JooqQueryMethodsEmitter(ownership, trash, tablesType, table,
            relationshipEmitter.hasOwnedRelationships(), filterFindAll, tenancy);
        this.businessKey = new JooqBusinessKeyEmitter(entityMetadata, ownership, trash, tenancy, tablesType, table);
    }

    /**
     * Returns this generator resolving filter paths that start at relationships.
     *
     * {@snippet :
     *
     * List<JavaFile> files = new JooqOutputAdapterGenerator(metadata, "proc.Name", true, true, false, bulk, tables)
     *     .relatingThrough(relationships)
     *     .generate();
     * }
     *
     * @param  related the relationships a filter path may start at.
     * @return         this generator.
     */
    JooqOutputAdapterGenerator relatingThrough(final RelationalRelationships related) {

        this.relationships = related;
        return this;
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} jOOQ {@code @Repository} as a
     * pair of {@link JavaFile}s, in that order.
     *
     * @return the generated port interface and adapter, in that order.
     */
    public List<JavaFile> generate() {

        final ClassName entityType = metadata.entityTypeName();
        final ClassName domainType = metadata.naming().dtoTypology().domainTypeOr(entityType);
        final ClassName tableType = tableConstant();
        final List<TypeName> superInterfaces
            = portSuperInterfaces(metadata.persistenceOperations(), domainType, metadata.boxedIdType());

        // Non-final: as a @Repository, Spring's persistence-exception-translation
        // post-processor proxies this bean by subclassing (CGLIB), which a final
        // class forbids. The persistence-behavior wrap still uses the composed
        // interface, so the port stays interface-injected either way.
        final TypeSpec.Builder builder = TypeSpec.classBuilder(DomainTypes.persistenceAdapterSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)))
            .addField(JooqAdapterParts.dsl(DSL_FIELD))
            .addField(JooqAdapterParts.executor(EXECUTOR_FIELD, entityType));

        if (mapped(entityType, domainType)) {

            builder.addField(JooqAdapterParts.mapper(MAPPER_FIELD, mapperTypeName()));
        }
        JooqAuditColumns.addField(builder, metadata);
        builder.addMethod(constructor(builder, entityType, domainType, tableType));

        addMethods(builder, metadata.persistenceOperations(), entityType, domainType, metadata.boxedIdType(),
            tableType);

        if (metadata.ownership().derived()) {

            builder.addMethod(ownership.parentWritable(DSL_FIELD));
        }

        if (relationshipEmitter.hasOwnedRelationships()) {

            builder.addMethod(relationshipEmitter.hydrateMethod(entityType, tableType));
        }

        return List.of(
            PortInterfaceEmitter.emit(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata),
                superInterfaces, trash.interfaceMethods(metadata.persistenceOperations()), processorName),
            JavaFile.builder(metadata.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build());
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private List<TypeName> portSuperInterfaces(
        final CrudOperationSet ops, final ClassName domainType, final TypeName idType) {

        final List<TypeName> superInterfaces = new ArrayList<>();

        if (ops.hasSave() || ops.hasPatchById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, domainType));
        }

        if (ops.hasFindById() || ops.hasPatchById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, idType, domainType));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_EXISTS_BY_ID, idType));
        }

        if (ops.hasUpdateById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID, idType, domainType));
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID_IF, idType, domainType));
        }

        if (ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_BY_ID, idType));
        }

        if (ops.hasFindAll()) {

            superInterfaces.add(ParameterizedTypeName.get(findAllSuperInterface(), idType, domainType));
        }

        if (countEnabled) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_COUNT_FILTERED, idType));
        }

        if (aggregateEnabled) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_AGGREGATE_FILTERED, idType));
        }

        superInterfaces.addAll(JooqSnapshotMethods.ports(metadata, ops, idType));
        superInterfaces.addAll(businessKey.ports(domainType));
        superInterfaces.addAll(trash.ports(ops, domainType, idType));

        if (metadata.ownership().derived()) {

            superInterfaces.add(SpringClassNames.OUTPUT_PORT_WRITABLE_PARENT);
        }
        return superInterfaces;
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private void addMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType,
        final ClassName domainType, final TypeName idType, final ClassName tableType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            builder.addMethod(saveMethod(entityType, domainType, tableType, metadata.auditable()));
            JooqSnapshotMethods.addPlainSave(builder, metadata, domainType);
        }

        if (ops.hasFindById() || ops.hasPatchById()) {

            builder.addMethod(queries.findById(entityType, domainType, idType));
            JooqSnapshotMethods.addFindByIdVersioned(builder, metadata, domainType, idType,
                queries.entityLookup(entityType), mapped(entityType, domainType));
        }

        JooqSnapshotMethods.addLoadVersionSnapshot(builder, metadata, ops, idType, queries.entityLookup(entityType));
        businessKey.addMethod(builder, entityType, domainType, queries.hydration());

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            builder.addMethod(queries.existsById(idType));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(updateByIdMethod(entityType, domainType, idType, tableType, metadata.auditable()));
            JooqSnapshotMethods.addPlainUpdateById(builder, metadata, domainType, idType);
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            builder.addMethod(updateByIdIfMethod(entityType, domainType, idType, tableType))
                .addMethod(updateFieldsByIdIfMethod(entityType, domainType, idType, tableType));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(deleteByIdMethod(domainType, idType, tableType));
        }

        if (trash.restorable(ops)) {

            builder.addMethod(trash.restoreMethod(idType))
                .addMethod(
                    trash.findAllDeletedMethod(entityType, domainType, relationshipEmitter.hasOwnedRelationships()))
                .addMethod(trash.snapshotMethod(entityType, idType));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(queries.findAll(entityType, domainType));
        }

        if (countEnabled) {

            queries.addCounts(builder);
        }

        if (aggregateEnabled) {

            builder.addMethod(queries.aggregate());
        }
    }

    private MethodSpec saveMethod(
        final ClassName entityType, final ClassName domainType, final ClassName tableType, final boolean versioned) {

        final boolean mapped = mapped(entityType, domainType);
        final CodeBlock.Builder code = CodeBlock.builder();
        code.add(JooqAuditColumns.mark(metadata));
        code.addStatement("final $T " + NEW_ID_LOCAL + " = $N.getId() == null ? $T.randomUUID() : $N.getId()",
            metadata.boxedIdType(), MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM);

        if (mapped) {

            // jOOQ writes the entity's columns, so the domain model crosses the mapper on the way in.
            code.addStatement(MAP_TO_ENTITY_STATEMENT, entityType, ENTITY_LOCAL, MAPPER_FIELD, MODEL_PARAM);
        }
        final String source = mappedOr(mapped, ENTITY_LOCAL, MODEL_PARAM);

        relationshipEmitter.appendReadableReferenceChecks(code, references, MODEL_PARAM);
        code.add("$L$N.insertInto($T.$L)\n", writtenCount(), DSL_FIELD, tableType, tableConstantName());
        code.add(columnAssignment(tableType, ID_COLUMN, NEW_ID_LOCAL));
        code.add(tenancy.insertSet());
        appendScalarSets(code, tableType, source);
        JooqAuditColumns.appendCreatedSets(code, metadata, tableType, tableConstantName());
        code.add(trash.insertFlag());
        code.add("    .onConflict($T.$L.$L)\n", tableType, tableConstantName(), JooqColumns.member(ID_COLUMN));
        code.add("    .doUpdate()\n");
        appendScalarSets(code, tableType, source);
        JooqAuditColumns.appendModifiedSets(code, metadata, tableType, tableConstantName());

        final CodeBlock row = rowCondition();

        if (!row.isEmpty()) {

            code.add("    .where($L)\n", row);
        }
        code.addStatement("    .execute()");
        appendUnwrittenGate(code, domainType, NEW_ID_LOCAL);
        relationshipEmitter.appendJoinTableWrites(code, NEW_ID_LOCAL, MODEL_PARAM, references);
        JooqAuditColumns.appendReturn(code, versioned, "$N.toBuilder().id(" + NEW_ID_LOCAL + ").build()", MODEL_PARAM);

        return MethodSpec.methodBuilder(EntitySnapshot.versionedName("save", versioned))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(EntitySnapshot.writeResult(domainType, versioned))
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(code.build())
            .build();
    }

    private MethodSpec updateByIdMethod(
        final ClassName entityType, final ClassName domainType, final TypeName idType, final ClassName tableType,
        final boolean versioned) {

        final boolean mapped = mapped(entityType, domainType);
        final CodeBlock.Builder code = CodeBlock.builder();
        code.add(JooqAuditColumns.mark(metadata));

        if (mapped) {

            code.addStatement(MAP_TO_ENTITY_STATEMENT, entityType, ENTITY_LOCAL, MAPPER_FIELD, MODEL_PARAM);
        }
        relationshipEmitter.appendReadableReferenceChecks(code, references, MODEL_PARAM);
        code.add("$L$N.update($T.$L)\n", writtenCount(), DSL_FIELD, tableType, tableConstantName());
        appendScalarSets(code, tableType, mappedOr(mapped, ENTITY_LOCAL, MODEL_PARAM));
        JooqAuditColumns.appendModifiedSets(code, metadata, tableType, tableConstantName());
        code.addStatement("    .where($L$L)\n    .execute()", idEq(tableType), writableScope());
        appendUnwrittenGate(code, domainType, ID_PARAM);
        relationshipEmitter.appendJoinTableWrites(code, ID_PARAM, MODEL_PARAM, references);
        JooqAuditColumns.appendReturn(code, versioned, "$N.toBuilder().id(id).build()", MODEL_PARAM);

        return MethodSpec.methodBuilder(EntitySnapshot.versionedName("updateById", versioned))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(EntitySnapshot.writeResult(domainType, versioned))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(code.build())
            .build();
    }

    // One UPDATE carries the id, the caller's condition and, for an owned entity, the writable scope, so the
    // database decides all three together; the affected-row count is the answer, and the join tables are
    // written only once the row is known to have matched.
    private MethodSpec updateByIdIfMethod(
        final ClassName entityType, final ClassName domainType, final TypeName idType, final ClassName tableType) {

        final boolean mapped = mapped(entityType, domainType);
        final CodeBlock.Builder code = CodeBlock.builder();
        code.add(JooqAuditColumns.mark(metadata));

        if (mapped) {

            code.addStatement(MAP_TO_ENTITY_STATEMENT, entityType, ENTITY_LOCAL, MAPPER_FIELD, MODEL_PARAM);
        }
        relationshipEmitter.appendReadableReferenceChecks(code, references, MODEL_PARAM);
        code.add("final int $N = $N.update($T.$L)\n", WRITTEN_LOCAL, DSL_FIELD, tableType, tableConstantName());
        appendScalarSets(code, tableType, mappedOr(mapped, ENTITY_LOCAL, MODEL_PARAM));
        JooqAuditColumns.appendModifiedSets(code, metadata, tableType, tableConstantName());
        code.addStatement(WHERE_EXECUTE, idEq(tableType), JooqClassNames.JOOQ_CONDITION_FACTORY, tableType,
            tableConstantName(), CompareAndSetSurface.EXPECTED_PARAM, writableScope())
            .beginControlFlow(NONE_WRITTEN, WRITTEN_LOCAL)
            .addStatement(RETURN_EMPTY, SpringClassNames.OPTIONAL)
            .endControlFlow();
        relationshipEmitter.appendJoinTableWrites(code, ID_PARAM, MODEL_PARAM, references);
        code.addStatement("return $T.of($N.toBuilder().id($N).build())", SpringClassNames.OPTIONAL, MODEL_PARAM,
            ID_PARAM);

        return MethodSpec.methodBuilder(CompareAndSetSurface.METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(code.build())
            .build();
    }

    // The same statement as the replacement, setting only the columns the caller named: a column that is not
    // named is not in the UPDATE, so a concurrent change to it survives. The name is matched against the
    // entity's own plain columns at run time; anything else (the id, a relationship) is refused before the
    // statement is built, so nothing is written for a selection that cannot be honoured.
    private MethodSpec updateFieldsByIdIfMethod(
        final ClassName entityType, final ClassName domainType, final TypeName idType, final ClassName tableType) {

        final boolean mapped = mapped(entityType, domainType);
        final String source = mappedOr(mapped, ENTITY_LOCAL, MODEL_PARAM);
        final ParameterizedTypeName changes = ParameterizedTypeName.get(SpringClassNames.MAP,
            ParameterizedTypeName.get(JooqClassNames.FIELD, WildcardTypeName.subtypeOf(Object.class)),
            ClassName.get(Object.class));
        final CodeBlock.Builder code = CodeBlock.builder();
        code.add(JooqAuditColumns.mark(metadata));

        if (mapped) {

            code.addStatement(MAP_TO_ENTITY_STATEMENT, entityType, ENTITY_LOCAL, MAPPER_FIELD, MODEL_PARAM);
        }
        code.beginControlFlow("if ($N.isEmpty())", FIELDS_PARAM)
            .addStatement("throw new $T($S)", IllegalArgumentException.class,
                "A write by field name needs at least one field")
            .endControlFlow()
            .addStatement("final $T $N = new $T<>()", changes, CHANGES_LOCAL,
                ClassName.get("java.util", "LinkedHashMap"))
            .beginControlFlow("for (final $T $N: $N)", String.class, FIELD_LOCAL, FIELDS_PARAM)
            .beginControlFlow("switch ($N)", FIELD_LOCAL);

        for (final PropertyDescriptor property: scalarProperties()) {

            code.add("case $S -> $N.put($T.$L.$L, $L);\n", property.fieldName(), CHANGES_LOCAL, tableType,
                tableConstantName(), JooqColumns.member(JooqColumns.column(property)),
                JooqColumns.value(property, source));
        }
        code.add("default -> throw new $T($S + $N + $S);\n", IllegalArgumentException.class, "'", FIELD_LOCAL,
            "' cannot be written by field name: it is not a plain column of " + metadata.entitySimpleName())
            .endControlFlow()
            .endControlFlow();
        JooqAuditColumns.appendModifiedChanges(code, metadata, tableType, tableConstantName(), CHANGES_LOCAL);
        code.add("final int $N = $N.update($T.$L)\n    .set($N)\n", WRITTEN_LOCAL, DSL_FIELD, tableType,
            tableConstantName(), CHANGES_LOCAL);
        code.addStatement(WHERE_EXECUTE, idEq(tableType), JooqClassNames.JOOQ_CONDITION_FACTORY, tableType,
            tableConstantName(), CompareAndSetSurface.EXPECTED_PARAM, writableScope())
            .beginControlFlow(NONE_WRITTEN, WRITTEN_LOCAL)
            .addStatement(RETURN_EMPTY, SpringClassNames.OPTIONAL)
            .endControlFlow()
            .addStatement("return $L", queries.writtenRow(entityType, domainType, idEq(tableType)));

        return MethodSpec.methodBuilder(CompareAndSetSurface.FIELDS_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)), FIELDS_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addCode(code.build())
            .build();
    }

    // What a write may touch beyond its id: the writable scope of an owned entity, the visible rows of a
    // soft-deleting one. A row hidden by the soft delete is matched by nothing, so a write cannot reach into the
    // trash.
    private CodeBlock rowCondition() {

        CodeBlock condition = CodeBlock.of("");

        if (ownership.applies()) {

            condition = ownership.writable();
        } else if (trash.applies()) {

            condition = trash.visible();
        }

        if (condition.isEmpty()) {

            return tenancy.condition();
        }
        return CodeBlock.of("$L$L", condition, tenancy.and());
    }

    private CodeBlock writableScope() {

        final CodeBlock row = rowCondition();

        if (row.isEmpty()) {

            return row;
        }
        return CodeBlock.of(".and($L)", row);
    }

    private MethodSpec deleteByIdMethod(final ClassName domainType, final TypeName idType, final ClassName tableType) {

        final MethodSpec.Builder builder = MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build());

        if (trash.applies()) {

            return builder.addCode(trash.deleteBody()).build();
        }
        final CodeBlock.Builder code = CodeBlock.builder()
            .addStatement("$L$N.deleteFrom($T.$L).where($L$L).execute()", writtenCount(), DSL_FIELD, tableType,
                tableConstantName(), idEq(tableType), writableScope());
        appendUnwrittenGate(code, domainType, ID_PARAM);

        return builder.addCode(code.build()).build();
    }

    // An owned write carries the writable scope in its own statement, so its affected-row count is what tells
    // a changed row from one outside the scope; an entity declaring no ownership has no such count to read.
    private CodeBlock writtenCount() {

        if (!rowCondition().isEmpty()) {

            return CodeBlock.of("final int $N = ", WRITTEN_LOCAL);
        }
        return CodeBlock.of("");
    }

    private void appendUnwrittenGate(final CodeBlock.Builder code, final ClassName domainType, final String id) {

        if (!rowCondition().isEmpty()) {

            code.add(ownership.unwrittenGate(domainType, id, WRITTEN_LOCAL));
        }
    }

    private void appendScalarSets(final CodeBlock.Builder code, final ClassName tableType, final String source) {

        for (final PropertyDescriptor property: scalarProperties()) {

            code.add(SET_COLUMN, tableType, tableConstantName(), JooqColumns.member(JooqColumns.column(property)),
                JooqColumns.value(property, source));
        }
        relationshipEmitter.appendForeignKeySets(code, tableType, MODEL_PARAM);
    }

    private CodeBlock columnAssignment(final ClassName tableType, final String column, final String valueExpression) {

        return CodeBlock.of(SET_COLUMN, tableType, tableConstantName(), JooqColumns.member(column), valueExpression);
    }

    private CodeBlock idEq(final ClassName tableType) {

        return CodeBlock.of("$T.$L.$L.eq(id)", tableType, tableConstantName(), JooqColumns.member(ID_COLUMN));
    }

    /**
     * Returns {@code whenMapped} when the domain model and the entity
     * differ, and {@code otherwise} when they are the same type.
     *
     * @param  mapped     whether the two types differ.
     * @param  whenMapped the value used when they differ.
     * @param  otherwise  the value used when they are the same.
     * @return            the selected value.
     */
    private static String mappedOr(final boolean mapped, final String whenMapped, final String otherwise) {

        if (mapped) {

            return whenMapped;
        }
        return otherwise;
    }

    private ClassName findAllSuperInterface() {

        if (filterEnabled) {

            return SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED;
        }
        return SpringClassNames.OUTPUT_PORT_FIND_ALL;
    }

    /**
     * Returns whether the domain model and the persisted entity are
     * distinct types, so reads and writes cross a mapper.
     *
     * @param  entityType the persisted entity type.
     * @param  domainType the domain model type the ports speak.
     * @return            whether the two differ.
     */
    private boolean mapped(final ClassName entityType, final ClassName domainType) {

        return !entityType.equals(domainType);
    }

    /**
     * Returns the generated entity mapper's type, falling back to the
     * conventional {@code {Entity}EntityMapper} beside the entity.
     *
     * @return the mapper type.
     */
    private ClassName mapperTypeName() {

        final ClassName mapper = metadata.naming().dtoTypology().entityMapperType();

        if (mapper != null) {

            return mapper;
        }
        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + ENTITY_MAPPER_SUFFIX);
    }

    private MethodSpec constructor(
        final TypeSpec.Builder adapter, final ClassName entityType, final ClassName domainType,
        final ClassName tableType) {

        final ParameterizedTypeName tableOfRecord
            = ParameterizedTypeName.get(JooqClassNames.TABLE, WildcardTypeName.subtypeOf(JooqClassNames.RECORD));
        final MethodSpec.Builder builder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(JooqClassNames.DSL_CONTEXT, tenancy.dslParameter(DSL_FIELD))
                .addModifiers(Modifier.FINAL)
                .build());

        if (mapped(entityType, domainType)) {

            builder.addParameter(
                ParameterSpec.builder(mapperTypeName(), MAPPER_FIELD).addModifiers(Modifier.FINAL).build());
        }
        tenancy.assignDsl(adapter, builder, DSL_FIELD);

        if (mapped(entityType, domainType)) {

            builder.addStatement(FIELD_ASSIGN, MAPPER_FIELD, MAPPER_FIELD);
        }

        if (ownership.applies()) {

            ownership.inject(adapter, builder);
        }

        tenancy.inject(adapter, builder);
        references.inject(adapter, builder);
        JooqAuditColumns.inject(builder, metadata);
        return builder.addStatement("final $T table = $T.$L", tableOfRecord, tableType, tableConstantName())
            .addStatement("this.$N = new $T<>($N, table, $T.class$L)$L$L", EXECUTOR_FIELD,
                JooqClassNames.JOOQ_QUERY_EXECUTOR, DSL_FIELD, entityType, trash.standing(), tenancy.confinedTo(),
                RelationalResolution.jooq(relationships, builder, DSL_FIELD))
            .build();
    }

    private ClassName tableConstant() {

        return ClassName.get(tablesPackage, TABLES_CLASS);
    }

    private String tableConstantName() {

        return NamingConventions.toSnakeCase(metadata.entitySimpleName()).toUpperCase(Locale.ROOT);
    }

    private List<PropertyDescriptor> scalarProperties() {

        return metadata.properties().stream().filter(p -> !p.isRelationship()).toList();
    }
}
