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
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * Generates a Spring Data JPA repository interface from entity
 * metadata.
 *
 * <p>
 * The generated interface is annotated with {@code @Repository}
 * and extends the appropriate Ultima Nexus repository fragments
 * based on the selected CRUD operations.
 * </p>
 *
 * {@snippet :
 *
 * RepositoryClassGenerator gen = new RepositoryClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * // Produces: @Repository public interface CompanyRepository
 * // extends RepositorySave<UUID, CompanyEntity>, ...
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class RepositoryClassGenerator {

    /**
     * The suffix for custom base type implementations.
     */
    private static final String IMPL_SUFFIX = "Impl";

    /** The annotation {@code value} member name. */
    private static final String VALUE_MEMBER = "value";

    /** The {@code @Query} {@code nativeQuery} member name. */
    private static final String NATIVE_QUERY_MEMBER = "nativeQuery";

    /** The {@code true} literal for the {@code nativeQuery} member. */
    private static final String TRUE_LITERAL = "true";

    /** The id parameter / query-binding name. */
    private static final String ID_NAME = "id";

    /** Native soft-delete-bypass {@code SELECT *} prefix (up to the table name). */
    private static final String SELECT_ALL_FROM = "select * from ";

    /**
     * Confines a native statement to the current tenant. Hibernate's tenant filter never reaches native SQL, so the
     * statement binds the tenant itself, through the query extension the tenancy runtime registers; with no tenant
     * bound the extension refuses the statement.
     */
    private static final String TENANT_CONDITION
        = " and " + RelationalTenantColumn.COLUMN_NAME + " = ?#{requireTenantId()}";

    /** Spring Data JPA repository annotation package. */
    private static final String SPRING_DATA_JPA_REPOSITORY = "org.springframework.data.jpa.repository";

    /** Spring Data {@code @Modifying} — marks the generated native restore update. */
    private static final ClassName MODIFYING = ClassName.get(SPRING_DATA_JPA_REPOSITORY, "Modifying");

    /** Spring Data {@code @Query} — carries the native restore / load-deleted SQL. */
    private static final ClassName QUERY = ClassName.get(SPRING_DATA_JPA_REPOSITORY, "Query");

    /**
     * The entity metadata.
     */
    private final EntityMetadata metadata;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /**
     * Whether filtering is enabled for the entity (so the
     * repository extends {@code RepositoryFindAllFiltered} instead
     * of {@code RepositoryFindAll}).
     */
    private final boolean filterEnabled;

    /**
     * Whether the count surface is enabled. When {@code true}, the
     * repository extends {@code RepositoryCountFiltered} so the
     * {@code GET /count} and
     * {@code GET /count?...filter...} endpoints have a backing
     * query. The chain is uniformly filter-aware: entities with
     * count enabled but no {@code @Queryable(filterable = true)}
     * still bind an empty typed filter record.
     */
    private final boolean countEnabled;

    /**
     * Whether the aggregate surface is enabled. When {@code true},
     * the repository extends {@code RepositoryAggregateFiltered}
     * so the {@code GET /aggregate} endpoint has a backing query.
     */
    private final boolean aggregateEnabled;

    /**
     * The per-entity baseline list of relationship paths to
     * eagerly fetch on every paginated read; empty when no
     * baseline is configured. Generated as a {@code defaultFetchPlan()}
     * override on the repository when non-empty.
     */
    private final List<String> defaultExpand;

    /**
     * The resolved bulk configuration. When it lists a
     * {@code *_FILTERED} operation, the repository also extends the
     * matching {@code Repository*Filtered} fragment and emits the
     * fragment's required overrides ({@code entityClass()},
     * {@code rebuildWithIdentity(...)}, {@code patchApplier()},
     * {@code cascadingRelationships()}).
     */
    private final BulkConfig bulkConfig;

    /**
     * Which slice of the persistence surface this repository carries:
     * the unified single repository, or one half of the CQRS split.
     */
    private final RepositoryMode mode;

    /**
     * Creates a new repository class generator with filtering,
     * count, and the bulk surface disabled.
     *
     * {@snippet :
     *
     * RepositoryClassGenerator gen = new RepositoryClassGenerator(metadata, "proc.Name");
     * }
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public RepositoryClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, List.of(), BulkConfig.disabled());
    }

    /**
     * Creates a new repository class generator with filter-mode
     * selection but no fetch-plan baseline, no count surface, and
     * no bulk surface.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param filterEnabled whether the entity supports filtering;
     *                      when {@code true} the repository extends
     *                      {@code RepositoryFindAllFiltered} instead
     *                      of {@code RepositoryFindAll}.
     */
    public RepositoryClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled) {

        this(metadata, processorName, filterEnabled, false, false, List.of(), BulkConfig.disabled());
    }

    /**
     * Creates a new repository class generator.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering;
     *                         when {@code true} the repository extends
     *                         {@code RepositoryFindAllFiltered} instead
     *                         of {@code RepositoryFindAll}.
     * @param countEnabled     whether the count surface is enabled;
     *                         when {@code true} the repository extends
     *                         {@code RepositoryCountFiltered}.
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled; when {@code true} the
     *                         repository extends
     *                         {@code RepositoryAggregateFiltered}.
     * @param defaultExpand    the per-entity baseline list of
     *                         relationship paths to eagerly fetch on
     *                         every paginated read; emitted as a
     *                         {@code defaultFetchPlan()} override
     *                         when non-empty.
     * @param bulkConfig       the resolved bulk configuration; drives
     *                         the {@code Repository*Filtered}
     *                         fragments and their required overrides.
     */
    public RepositoryClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final List<String> defaultExpand,
        final BulkConfig bulkConfig) {

        this(metadata, processorName, new QuerySurface(filterEnabled, countEnabled, aggregateEnabled), defaultExpand,
            bulkConfig, RepositoryMode.UNIFIED);
    }

    /**
     * Creates a new repository class generator for a specific
     * {@link RepositoryMode} — the unified single repository, or one
     * half of the CQRS read/write split.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param surface       the resolved query surface (filter / count /
     *                      aggregate toggles)
     * @param defaultExpand the per-entity baseline list of relationship
     *                      paths to eagerly fetch on every paginated read
     * @param bulkConfig    the resolved bulk configuration
     * @param mode          which slice of the persistence surface the
     *                      repository carries
     */
    public RepositoryClassGenerator(
        final EntityMetadata metadata, final String processorName, final QuerySurface surface,
        final List<String> defaultExpand, final BulkConfig bulkConfig, final RepositoryMode mode) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = surface.filterEnabled();
        this.countEnabled = surface.countEnabled();
        this.aggregateEnabled = surface.aggregateEnabled();
        this.defaultExpand = List.copyOf(defaultExpand);
        this.bulkConfig = bulkConfig;
        this.mode = mode;
    }

    /**
     * Generates the repository interface as a {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */

    public JavaFile generate() {

        final CrudOperationSet ops = metadata.persistenceOperations();

        final String generatedName;

        if (metadata.hasBaseType()) {

            generatedName = metadata.entitySimpleName() + mode.suffix() + IMPL_SUFFIX;
        } else {

            generatedName = metadata.entitySimpleName() + mode.suffix();
        }

        final TypeSpec.Builder builder = TypeSpec.interfaceBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build());

        if (metadata.hasBaseType()) {

            builder.addSuperinterface(metadata.baseType());
        }
        addSuperInterfaces(builder, ops);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        addCrudSuperInterfaces(builder, ops);
        emitFilterCompanions(builder, ops);

        new JpaOwnedRows(metadata).addSpecificationExecutor(builder, mode, ops);

        if (mode.emitsRead() && ops.hasFindAll()) {

            builder.addSuperinterface(findAllSuperType());

            if (!defaultExpand.isEmpty()) {

                addDefaultFetchPlanMethod(builder);
            }
        }

        if (mode.emitsRead() && countEnabled) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_COUNT_FILTERED,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (mode.emitsRead() && aggregateEnabled) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_AGGREGATE_FILTERED,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (mode.emitsWrite()) {

            addEnvelopeBulkSuperInterfaces(builder);
            addFilteredWriteSuperInterfaces(builder);
            addCascadingRelationshipsMethodIfNeeded(builder);
        }
    }

    private void addEnvelopeBulkSuperInterfaces(final TypeSpec.Builder builder) {

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_SAVE_ALL,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_UPDATE_ALL,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_PATCH_ALL,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_DELETE_ALL_BY_ID,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }
    }

    private void addFilteredWriteSuperInterfaces(final TypeSpec.Builder builder) {

        final boolean updateFiltered = bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED);
        final boolean patchFiltered = bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED);
        final boolean deleteFiltered = bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED);

        if (!updateFiltered && !patchFiltered && !deleteFiltered) {

            return;
        }
        addFilteredWriteEntityClassMethod(builder);

        if (updateFiltered) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_UPDATE_FILTERED,
                metadata.persistenceIdType(), metadata.entityTypeName()));
            builder.addMethod(FilteredUpdateMethods.rebuildWithIdentity(metadata));
            builder.addMethod(FilteredUpdateMethods.mergeKeepingMissing(metadata));
        }

        if (patchFiltered) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_PATCH_FILTERED,
                metadata.persistenceIdType(), metadata.entityTypeName()));

            if (metadata.naming().dtoTypology().isSame()) {

                addPatchApplierMethod(builder);
            }
        }

        if (deleteFiltered) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_DELETE_FILTERED,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }
    }

    private void addCascadingRelationshipsMethodIfNeeded(final TypeSpec.Builder builder) {

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED) && bulkConfig.cascadingRelationships()) {

            addCascadingRelationshipsMethod(builder);
        }
    }

    private void addFilteredWriteEntityClassMethod(final TypeSpec.Builder builder) {

        if (entityClassMethodEmitted()) {

            return;
        }
        addEntityClassMethod(builder);
    }

    private boolean entityClassMethodEmitted() {

        final CrudOperationSet ops = metadata.persistenceOperations();
        return ops.hasFindAll() || aggregateEnabled || naturalIdLookup();
    }

    // The natural-id lookup fragments ask for the entity class; the tenant-filtered lookup names its entity in JPQL.
    private boolean naturalIdLookup() {

        return metadata.hasBusinessKey() && !TenantBusinessKeyLookup.applies(metadata);
    }

    private void addPatchApplierMethod(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("patchApplier")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, metadata.entityTypeName()))
            .addStatement("return $T.forEntity($T.class)", SpringClassNames.PATCH_APPLIER_HOLDER,
                metadata.entityTypeName())
            .build());
    }

    private void addCascadingRelationshipsMethod(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("cascadingRelationships")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(boolean.class)
            .addStatement("return true")
            .build());
    }

    private ParameterizedTypeName findAllSuperType() {

        final ClassName findAllSuper;

        if (filterEnabled) {

            findAllSuper = SpringClassNames.REPOSITORY_FIND_ALL_FILTERED;
        } else {

            findAllSuper = SpringClassNames.REPOSITORY_FIND_ALL;
        }
        return ParameterizedTypeName.get(findAllSuper, metadata.persistenceIdType(), metadata.entityTypeName());
    }

    private void emitFilterCompanions(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (!mode.emitsRead()) {

            return;
        }
        final boolean needsEntityClass = ops.hasFindAll() || aggregateEnabled || naturalIdLookup();
        final boolean needsFilterCompanions = (ops.hasFindAll() && filterEnabled) || countEnabled || aggregateEnabled;

        if (needsEntityClass) {

            addEntityClassMethod(builder);
        }

        if (needsFilterCompanions) {

            addCustomSpecMethod(builder);
            addInverseRegistryMethod(builder);
        }
    }

    /**
     * Returns whether the CQRS write repository must extend
     * {@code RepositoryFindById} to support its load-modify-save path.
     *
     * <p>
     * A command may read the current row before writing it; that does
     * not violate the read/write split. The versioned {@code updateById}
     * delegation reads the current version before persisting, so the
     * write repository carries {@code findById} in that case.
     * </p>
     *
     * @param  ops the entity's CRUD operation set.
     * @return     {@code true} when this is the write repository and a
     *             versioned {@code updateById} needs to read first.
     */
    private boolean writeNeedsFindById(final CrudOperationSet ops) {

        return mode == RepositoryMode.WRITE && ops.hasUpdateById() && metadata.versioned();
    }

    private void addCrudSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        final boolean findById = (mode.emitsRead() && ops.needsRepositoryFindById()) || writeNeedsFindById(ops);

        if (findById) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_FIND_BY_ID,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (mode.emitsRead() && ops.needsRepositoryExistsById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_EXISTS_BY_ID,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (mode.emitsRead() && metadata.hasBusinessKey()) {

            addBusinessKeyLookup(builder);
        }

        if (mode.emitsWrite()) {

            addWriteCrudSuperInterfaces(builder, ops);
        }
    }

    private void addBusinessKeyLookup(final TypeSpec.Builder builder) {

        if (TenantBusinessKeyLookup.applies(metadata)) {

            TenantBusinessKeyLookup.addTo(builder, metadata);
        } else if (metadata.businessKey().isCompound()) {

            builder.addSuperinterface(ParameterizedTypeName.get(BusinessKeyClassNames.REPOSITORY_FIND_BY_BUSINESS_KEYS,
                metadata.entityTypeName()));
        } else {

            builder.addSuperinterface(ParameterizedTypeName.get(BusinessKeyClassNames.REPOSITORY_FIND_BY_BUSINESS_KEY,
                metadata.businessKey().keyType(), metadata.entityTypeName()));
        }
    }

    private void addWriteCrudSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.hasSave() || ops.hasPatchById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_SAVE,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_DELETE_BY_ID,
                metadata.persistenceIdType(), metadata.entityTypeName()));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.REPOSITORY_RESTORE_BY_ID,
                metadata.persistenceIdType(), metadata.entityTypeName()));
            builder.addSuperinterface(ParameterizedTypeName.get(SpringSoftDeleteClassNames.REPOSITORY_FIND_ALL_DELETED,
                metadata.persistenceIdType(), metadata.entityTypeName()));
            addRestoreMethods(builder);
            addFindAllDeletedMethod(builder);
        }
    }

    private void addFindAllDeletedMethod(final TypeSpec.Builder builder) {

        final String listDeletedSql
            = SELECT_ALL_FROM + metadata.tableName() + " where deleted = true" + tenantCondition();
        builder.addMethod(MethodSpec.methodBuilder("findAllDeleted")
            .addAnnotation(Override.class)
            .addAnnotation(nativeQuery(listDeletedSql))
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(ParameterizedTypeName.get(SpringClassNames.LIST, metadata.entityTypeName()))
            .build());
    }

    private void addRestoreMethods(final TypeSpec.Builder builder) {

        final String table = metadata.tableName();
        String restoreSet = "deleted = false";

        if (metadata.versioned()) {

            restoreSet = "deleted = false, version = version + 1";
        }
        final String restoreSql = "update " + table + " set " + restoreSet + " where id = ?1" + tenantCondition();
        final String loadSql = SELECT_ALL_FROM + table + " where id = ?1 and deleted = true" + tenantCondition();
        final ParameterSpec idParam
            = ParameterSpec.builder(metadata.persistenceIdType(), ID_NAME, Modifier.FINAL).build();
        builder.addMethod(MethodSpec.methodBuilder("restoreById")
            .addAnnotation(Override.class)
            .addAnnotation(AnnotationSpec.builder(MODIFYING)
                .addMember("flushAutomatically", TRUE_LITERAL)
                .addMember("clearAutomatically", TRUE_LITERAL)
                .build())
            .addAnnotation(nativeQuery(restoreSql))
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .addParameter(idParam)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("findByIdIncludingDeleted")
            .addAnnotation(Override.class)
            .addAnnotation(nativeQuery(loadSql))
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, metadata.entityTypeName()))
            .addParameter(idParam)
            .build());
    }

    private String tenantCondition() {

        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            return TENANT_CONDITION;
        }
        return "";
    }

    private static AnnotationSpec nativeQuery(final String sql) {

        return AnnotationSpec.builder(QUERY)
            .addMember(VALUE_MEMBER, "$S", sql)
            .addMember(NATIVE_QUERY_MEMBER, TRUE_LITERAL)
            .build();
    }

    private void addCustomSpecMethod(final TypeSpec.Builder builder) {

        final ClassName resolverType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "CustomSpecResolver");
        final ParameterizedTypeName specType
            = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, metadata.entityTypeName());
        final MethodSpec.Builder method = MethodSpec.methodBuilder("customSpec")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(specType.annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()));

        if (!metadata.owned()) {

            builder.addMethod(method.addStatement("return $T.resolveCustomSpec()", resolverType).build());
            return;
        }
        final ClassName ownershipType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "OwnershipSpec");

        // The owner predicate is mandatory and the hand-written one optional, so they are AND-ed
        // rather than one replacing the other: a custom spec must never be able to widen the rows
        // an owned entity exposes.
        builder.addMethod(method.addStatement("final $T owned = $T.resolveOwnershipSpec()", specType, ownershipType)
            .addStatement("final $T custom = $T.resolveCustomSpec()", specType, resolverType)
            .beginControlFlow("if (owned == null)")
            .addStatement("return custom")
            .endControlFlow()
            .beginControlFlow("if (custom == null)")
            .addStatement("return owned")
            .endControlFlow()
            .addStatement("return owned.and(custom)")
            .build());
    }

    private void addInverseRegistryMethod(final TypeSpec.Builder builder) {

        final ClassName registryType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "InverseRegistry");
        builder.addMethod(MethodSpec.methodBuilder("inverseRegistry")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(SpringClassNames.INVERSE_RELATIONSHIP_REGISTRY)
            .addStatement("return $T.INSTANCE", registryType)
            .build());
    }

    private void addEntityClassMethod(final TypeSpec.Builder builder) {

        final ParameterizedTypeName classType
            = ParameterizedTypeName.get(ClassName.get(Class.class), metadata.entityTypeName());
        builder.addMethod(MethodSpec.methodBuilder("entityClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(classType)
            .addStatement("return $T.class", metadata.entityTypeName())
            .build());
    }

    private void addDefaultFetchPlanMethod(final TypeSpec.Builder builder) {

        final CodeBlock.Builder args = CodeBlock.builder();

        for (int idx = 0; idx < defaultExpand.size(); idx++) {

            if (idx > 0) {

                args.add(", ");
            }
            args.add("$S", defaultExpand.get(idx));
        }
        builder.addMethod(MethodSpec.methodBuilder("defaultFetchPlan")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(SpringClassNames.FETCH_PLAN)
            .addStatement("return $T.of($L)", SpringClassNames.FETCH_PLAN, args.build())
            .build());
    }

    /**
     * Selects which slice of the persistence surface a generated
     * repository carries.
     *
     * <p>
     * {@link #UNIFIED} is the default single-repository shape extending
     * both the query and command fragments. {@link #READ} and
     * {@link #WRITE} are the CQRS split: {@code READ} carries only the
     * query fragments (find, exists, count, aggregate) and {@code WRITE}
     * only the command fragments (save, update, delete, bulk,
     * filtered-write).
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum RepositoryMode {

        /** A single repository extending both query and command fragments. */
        UNIFIED("Repository"),

        /** The CQRS read repository — query fragments only. */
        READ("ReadRepository"),

        /** The CQRS write repository — command fragments only. */
        WRITE("WriteRepository");

        /** The generated-class name suffix for this mode. */
        private final String classSuffix;

        RepositoryMode(final String classSuffix) {

            this.classSuffix = classSuffix;
        }

        /**
         * Returns the generated-class name suffix for this mode.
         *
         * @return the suffix (e.g. {@code "ReadRepository"}).
         */
        String suffix() {

            return classSuffix;
        }

        /**
         * Returns whether this mode carries the query (read) fragments.
         *
         * @return {@code true} for {@link #UNIFIED} and {@link #READ}.
         */
        boolean emitsRead() {

            return this != WRITE;
        }

        /**
         * Returns whether this mode carries the command (write) fragments.
         *
         * @return {@code true} for {@link #UNIFIED} and {@link #WRITE}.
         */
        boolean emitsWrite() {

            return this != READ;
        }
    }

    /**
     * The resolved query surface toggles bundled to keep the
     * mode-aware constructor within the parameter ceiling.
     *
     * @param  filterEnabled    whether the entity supports filtering.
     * @param  countEnabled     whether the count surface is enabled.
     * @param  aggregateEnabled whether the aggregate surface is enabled.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record QuerySurface(boolean filterEnabled, boolean countEnabled, boolean aggregateEnabled) {}
}
