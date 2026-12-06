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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PortInterfaceEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}PersistenceAdapter} {@code @Repository} and
 * its composed {@code {Entity}OutputPort} interface — a driven output
 * adapter that fulfils the entity's blocking output ports over Spring
 * Data's {@code JdbcAggregateTemplate}, proving the persistence ports are
 * not ORM-shaped.
 *
 * <p>
 * Emitted when the entity's adapter plan carries the JDBC output adapter
 * (see {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasJdbcOutput()}).
 * Spring Data JDBC is a relational store, so like the JPA and jOOQ adapters
 * it keeps the full read-and-write surface and fulfils the blocking
 * {@code OutputPort*} interfaces — never the reactive ones.
 * </p>
 *
 * <p>
 * The write path is an explicit upsert rather than a bare {@code save}:
 * Spring Data JDBC decides insert-versus-update from whether the aggregate
 * looks new, and an entity carrying a caller-assigned id would otherwise be
 * treated as an update of a row that does not exist. The adapter therefore
 * assigns a fresh id when absent and chooses {@code insert} or
 * {@code update} from an explicit existence check, matching the
 * create-or-update contract the blocking {@code save} port carries. The
 * filtered {@code findAll} and {@code count} surfaces delegate to the
 * runtime {@link JdbcStackClassNames#JDBC_QUERY_EXECUTOR}, and the
 * compare-and-set write {@code updateByIdIf} to
 * {@link JdbcStackClassNames#JDBC_CONDITIONAL_WRITER}.
 * </p>
 *
 * <p>
 * For an entity declaring row ownership every read and write is narrowed to
 * the caller's rows; {@code JdbcOwnershipEmitter} decides how.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> files = new JdbcOutputAdapterGenerator(metadata, "proc.Name", true, true, false).generate();
 *
 * // Produces the AccountOutputPort interface plus:
 * // @Repository
 * // public class AccountPersistenceAdapter implements AccountOutputPort {
 * // public Account save(Account model) {
 * // AccountEntity withId = ...;
 * // return template.existsById(newId, AccountEntity.class)
 * // ? template.update(withId) : template.insert(withId);
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @see    JdbcStackClassNames
 * @since  0.9.0
 */
// The adapter is composed from one emitter per concern (reads, writes, snapshots, soft delete, ownership, tenancy,
// references); the coupling is the composition's, each concern being split out already.
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class JdbcOutputAdapterGenerator {

    /** The injected aggregate-template field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The injected named-parameter operations field name. */
    private static final String JDBC_FIELD = "jdbcOperations";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The injected aggregate-executor field name. */
    private static final String AGGREGATE_EXECUTOR_FIELD = "aggregateExecutor";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The suffix of the conventional generated entity mapper. */
    private static final String ENTITY_MAPPER_SUFFIX = "EntityMapper";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** Field-assignment statement shared by the constructor's assignments. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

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

    /** The resolved bulk configuration driving the batch-write surface. */
    private final BulkConfig bulkConfig;

    /** Emits the row-ownership narrowing of an owned entity's reads and writes. */
    private final JdbcOwnershipEmitter ownership;

    /** Emits the read-scope check of a reference to an owned entity. */
    private final JdbcReferenceScope references;

    /** Emits the read methods, narrowed for an owned entity. */
    private final JdbcQueryMethodsEmitter queries;

    /** Emits the reads reporting the version and audit instants of a versioned or auditable entity. */
    private final JdbcSnapshotMethodsEmitter snapshots;

    /** Emits the create-or-update and the replacement of an entity, with the snapshot variants of a versioned one. */
    private final JdbcWriteMethodsEmitter writes;

    /** Emits the compare-and-set write an updatable entity offers. */
    private final JdbcConditionalWriteEmitter conditional;

    /** Emits the soft delete, the restore and the visibility restriction of a soft-deleting entity. */
    private final JdbcSoftDeleteEmitter trash;

    /** Emits the confinement of every statement to the current tenant's rows. */
    private final JdbcTenantScope tenancy;

    /** Emits the write of the collections stored outside the aggregate. */
    private final JdbcCollectionLinks collections;

    /** The relationships a filter path may start at, resolved by looking the related rows up. */
    private final RelationalRelationships relationships;

    /** Emits the statements building the query and aggregate executors. */
    private final JdbcExecutorInitializers executors;

    /** Emits the lookup by business key. */
    private final JdbcBusinessKeyEmitter businessKey;

    /**
     * Creates a generator for the entity's Spring Data JDBC output adapter.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to
     *                         {@code @Generated}.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateFindAll whether the aggregate surface is enabled.
     * @param bulk             the resolved bulk configuration.
     */
    public JdbcOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean filterFindAll,
        final boolean countSurface, final boolean aggregateFindAll, final BulkConfig bulk) {

        this(entityMetadata, processor, filterFindAll, countSurface, aggregateFindAll, bulk,
            RelationalRelationships.none());
    }

    /**
     * Creates a generator for the entity's Spring Data JDBC output adapter whose filter paths may start at
     * relationships.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to {@code @Generated}.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateFindAll whether the aggregate surface is enabled.
     * @param bulk             the resolved bulk configuration.
     * @param related          the relationships a filter path may start at.
     */
    JdbcOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean filterFindAll,
        final boolean countSurface, final boolean aggregateFindAll, final BulkConfig bulk,
        final RelationalRelationships related) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.filterEnabled = filterFindAll;
        this.countEnabled = countSurface;
        this.aggregateEnabled = aggregateFindAll;
        this.bulkConfig = bulk;
        this.ownership = new JdbcOwnershipEmitter(entityMetadata);
        this.tenancy = new JdbcTenantScope(entityMetadata);
        this.relationships = related;
        this.trash = new JdbcSoftDeleteEmitter(entityMetadata);
        this.executors = new JdbcExecutorInitializers(trash, tenancy, related);
        this.references = new JdbcReferenceScope(entityMetadata, TEMPLATE_FIELD, tenancy);
        this.queries = new JdbcQueryMethodsEmitter(ownership, trash, entityMetadata, filterFindAll);
        this.snapshots = new JdbcSnapshotMethodsEmitter(queries, entityMetadata);
        this.collections = new JdbcCollectionLinks(entityMetadata, DomainTypes.domainOf(entityMetadata));
        this.writes = new JdbcWriteMethodsEmitter(entityMetadata, ownership, references, trash, collections);
        this.conditional = new JdbcConditionalWriteEmitter(ownership, references, entityMetadata.entityTypeName(),
            writes.auditStamp(), collections);
        this.businessKey = new JdbcBusinessKeyEmitter(entityMetadata, ownership, trash);
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} JDBC {@code @Repository} as a
     * pair of {@link JavaFile}s, in that order.
     *
     * @return the generated port interface and adapter, in that order.
     */
    public List<JavaFile> generate() {

        final CrudOperationSet ops = metadata.persistenceOperations();
        final ClassName entityType = metadata.entityTypeName();
        final ClassName domainType = metadata.naming().dtoTypology().domainTypeOr(entityType);
        final TypeName idType = metadata.boxedIdType();

        final List<TypeName> superInterfaces = portSuperInterfaces(ops, domainType, idType);

        final JavaFile portInterface
            = PortInterfaceEmitter.emit(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata),
                superInterfaces, trash.interfaceMethods(ops), processorName);

        // Non-final: as a @Repository, Spring's persistence-exception-translation
        // post-processor proxies this bean by subclassing (CGLIB), which a final
        // class forbids. The persistence-behavior wrap still uses the composed
        // interface, so the port stays interface-injected either way.
        final TypeSpec.Builder builder = TypeSpec.classBuilder(DomainTypes.persistenceAdapterSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)))
            .addField(templateField())
            .addField(executorField(entityType));

        if (aggregateEnabled) {

            builder.addField(
                FieldSpec
                    .builder(JdbcStackClassNames.JDBC_AGGREGATE_EXECUTOR, AGGREGATE_EXECUTOR_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
        }

        if (mapped(entityType, domainType)) {

            builder
                .addField(FieldSpec.builder(mapperTypeName(), MAPPER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        }

        if (writesThroughWriter()) {

            builder.addField(conditional.field());
        }
        trash.addField(builder);
        writes.addAuditField(builder);
        businessKey.addField(builder, entityType);
        builder.addMethod(constructor(builder, entityType, domainType));

        addMethods(builder, ops, entityType, domainType, idType);

        if (collections.applies()) {

            builder.addMethod(collections.method());
        }

        if (ownership.derived()) {

            builder.addMethod(ownership.parentWritable());
        }

        final JavaFile adapter = JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
        return List.of(portInterface, adapter);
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

        superInterfaces.addAll(snapshots.ports(ops, idType));
        superInterfaces.addAll(businessKey.ports(domainType));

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

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE_ALL, domainType));
        }

        superInterfaces.addAll(trash.ports(ops, domainType, idType));

        if (ownership.derived()) {

            superInterfaces.add(SpringClassNames.OUTPUT_PORT_WRITABLE_PARENT);
        }
        return superInterfaces;
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private void addMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType,
        final ClassName domainType, final TypeName idType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            writes.addSave(builder, entityType, domainType);
        }

        if (ops.hasFindById() || ops.hasPatchById()) {

            builder.addMethod(queries.findById(entityType, domainType, idType));
            snapshots.addFindByIdVersioned(builder, entityType, domainType, idType);
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            builder.addMethod(queries.existsById(entityType, idType));
        }

        snapshots.add(builder, ops, entityType, idType);
        businessKey.addMethod(builder, domainType, mapperFieldOf(entityType, domainType));

        if (ops.hasUpdateById()) {

            writes.addUpdateById(builder, entityType, domainType, idType);
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            builder.addMethod(conditional.method(idType, domainType, mapperFieldOf(entityType, domainType)))
                .addMethod(conditional.fieldsMethod(idType, domainType, mapperFieldOf(entityType, domainType)));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(deleteByIdMethod(entityType, domainType, idType));
        }

        if (trash.restorable(ops)) {

            builder.addMethod(trash.restoreMethod(idType))
                .addMethod(trash.findAllDeletedMethod(domainType, mapperFieldOf(entityType, domainType)))
                .addMethod(trash.snapshotMethod(idType));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(queries.findAll(domainType, mapped(entityType, domainType)));
        }

        if (countEnabled) {

            queries.addCounts(builder);
        }

        if (aggregateEnabled) {

            builder.addMethod(queries.aggregate());
        }

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addMethod(writes.saveAllMethod(domainType));
        }
    }

    private MethodSpec deleteByIdMethod(final ClassName entityType, final ClassName domainType, final TypeName idType) {

        final MethodSpec.Builder builder = MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build());

        if (ownership.applies()) {

            builder.addCode(ownership.writableGate(domainType, ID_PARAM));
        }

        if (trash.applies()) {

            return builder.addCode(trash.deleteBody()).build();
        }
        return builder.addStatement("$N.deleteById($N, $T.class)", TEMPLATE_FIELD, ID_PARAM, entityType).build();
    }

    private ClassName findAllSuperInterface() {

        if (filterEnabled) {

            return SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED;
        }
        return SpringClassNames.OUTPUT_PORT_FIND_ALL;
    }

    private boolean mapped(final ClassName entityType, final ClassName domainType) {

        return !entityType.equals(domainType);
    }

    private ClassName mapperTypeName() {

        final ClassName mapper = metadata.naming().dtoTypology().entityMapperType();

        if (mapper != null) {

            return mapper;
        }
        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + ENTITY_MAPPER_SUFFIX);
    }

    private static FieldSpec templateField() {

        return FieldSpec
            .builder(JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, TEMPLATE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    private static FieldSpec executorField(final ClassName entityType) {

        return FieldSpec
            .builder(ParameterizedTypeName.get(JdbcStackClassNames.JDBC_QUERY_EXECUTOR, entityType), EXECUTOR_FIELD,
                Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    private
        MethodSpec constructor(final TypeSpec.Builder adapter, final ClassName entityType, final ClassName domainType) {

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec
                .builder(JdbcStackClassNames.JDBC_AGGREGATE_TEMPLATE, tenancy.templateParameter(TEMPLATE_FIELD))
                .addModifiers(Modifier.FINAL)
                .build());

        builder.addParameter(
            ParameterSpec.builder(JdbcStackClassNames.NAMED_JDBC_OPERATIONS, tenancy.sqlParameter(JDBC_FIELD))
                .addModifiers(Modifier.FINAL)
                .build());

        if (mapped(entityType, domainType)) {

            builder.addParameter(
                ParameterSpec.builder(mapperTypeName(), MAPPER_FIELD).addModifiers(Modifier.FINAL).build());
        }
        // The template is assigned first: from here on every initializer reads the field, which holds the confined
        // operations when the adapter reaches tenant-scoped rows.
        tenancy.assignTemplate(adapter, builder, TEMPLATE_FIELD);
        tenancy.guardSql(builder, JDBC_FIELD);

        if (mapped(entityType, domainType)) {

            builder.addStatement(FIELD_ASSIGN, MAPPER_FIELD, MAPPER_FIELD);
        }
        relationships.addProviders(builder);
        builder.addStatement(executors.query(entityType));
        trash.addInitializer(builder, TEMPLATE_FIELD, JDBC_FIELD, tenancy.confinedTo());
        businessKey.addInitializer(builder, TEMPLATE_FIELD, entityType);

        if (aggregateEnabled) {

            builder.addStatement(executors.aggregate(entityType));
        }

        if (ownership.applies()) {

            ownership.inject(adapter, builder, TEMPLATE_FIELD, JDBC_FIELD, tenancy.confinedTo());
        }

        references.inject(adapter, builder);
        writes.injectAudit(builder);
        collections.addMembers(adapter, builder, JDBC_FIELD);

        if (writesThroughWriter()) {

            builder.addStatement(
                conditional.initializer(TEMPLATE_FIELD, JDBC_FIELD, trash.applies(), tenancy.confinedTo()));
        }
        return builder.build();
    }

    // The writer carries the compare-and-set write, and it is also how a soft-deleting entity is replaced: its
    // locking read leaves a hidden row unmatched, which a plain template update would write over. A versioned entity
    // needs it to complete a replacement with the version its row holds.
    private boolean writesThroughWriter() {

        return CompareAndSetSurface.persistsConditionally(metadata) || trash.applies() || metadata.versioned();
    }

    private @Nullable String mapperFieldOf(final ClassName entityType, final ClassName domainType) {

        if (mapped(entityType, domainType)) {

            return MAPPER_FIELD;
        }
        return null;
    }
}
