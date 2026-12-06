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

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates a Spring {@code @Component} persistence-adapter class
 * for entities whose {@code @GenerateDto} mode is
 * {@code SINGLE} — the application-layer-facing output-port
 * implementation that bridges between the domain type and the
 * persistence-layer JPA entity through a MapStruct mapper.
 *
 * <p>
 * The generated class:
 * </p>
 * <ul>
 * <li>Holds two constructor-injected fields: the
 * Spring Data repository (entity-typed) and the
 * {@code {Entity}EntityMapper} (Domain ↔ Entity).</li>
 * <li>Implements the framework's {@code OutputPort*} interfaces
 * parameterised on the application-layer domain type so the
 * service layer never sees the JPA entity.</li>
 * <li>Weaves the mapper at the persistence boundary:
 * {@code save(domain)} invokes
 * {@code mapper.toDomain(repo.save(mapper.toEntity(domain)))},
 * {@code findById(id)} invokes
 * {@code repo.findById(id).map(mapper::toDomain)}, and
 * {@code updateById(id, domain)} loads the existing entity, calls
 * {@code mapper.updateEntityFromDomain(domain, existing)}, and
 * saves — preserving Hibernate dirty-checking, {@code @Version}
 * increment, and audit-column auto-population.</li>
 * </ul>
 *
 * <p>
 * The legacy {@link OutputPortClassGenerator} continues to emit
 * the same-package output port for entities whose typology is
 * {@link DtoTypology#SAME} (mode {@code NONE}), so the existing
 * generated output is unchanged for non-DTO consumers.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceAdapterClassGenerator gen = new PersistenceAdapterClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class PersistenceAdapterClassGenerator {

    /** The suffix for the generated persistence-adapter (impl) class name. */
    private static final String SUFFIX = "PersistenceAdapter";

    /** The suffix for the generated composed port-interface class name — the type the service injects. */
    private static final String PORT_SUFFIX = "OutputPort";

    /** The suffix for the generated repository class name. */
    private static final String REPO_SUFFIX = "Repository";

    /** The suffix for the generated entity-mapper class name. */
    private static final String ENTITY_MAPPER_SUFFIX = "EntityMapper";

    /** Mapper field name. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The constructor-body assignment template emitted for every injected dependency. */
    private static final String CONSTRUCTOR_ASSIGNMENT = "this.$N = $N";

    /** Method parameter name for the domain model in save/update bodies. */
    private static final String MODEL_PARAM = "model";

    /** Injected JPA entity-manager field used to flush write lifecycle callbacks before mapping back to the domain. */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** Local variable name for the managed entity in the save / update bodies. */
    private static final String MANAGED_LOCAL = "managed";

    /** Statement flushing the persistence context so write lifecycle callbacks run before mapping back. */
    private static final String FLUSH_STATEMENT = "$T.flush($N)";

    /** Statement mapping the managed entity back to the domain for the write-method return. */
    private static final String RETURN_MANAGED_DOMAIN = "return $N.toDomain($N)";

    /** Local variable name for the captured freshness snapshot in the {@code *Versioned} bodies. */
    private static final String SNAPSHOT_LOCAL = "snapshot";

    /** Statement loading the managed entity by id for the update / update-versioned bodies. */
    private static final String LOAD_MANAGED_STATEMENT = "final $T $N = $L.orElseThrow(() -> new $T($T.class, $L))";

    /** Statement applying the mapper patch onto the managed entity in the update bodies. */
    private static final String PATCH_MANAGED_STATEMENT = "$N.patch($N, $N)";

    /** Statement declaring the captured snapshot local in the {@code *Versioned} bodies. */
    private static final String DECLARE_SNAPSHOT_STATEMENT = "final $T $N = ";

    /** Statement returning a {@code VersionedResult} of the mapped domain and the captured snapshot. */
    private static final String RETURN_VERSIONED_STATEMENT = "return new $T<>($N.toDomain($N), $N)";

    /** Statement saving the mapped entity into a managed local for the save / save-versioned bodies. */
    private static final String SAVE_MANAGED_STATEMENT = "final $T $N = $N.save($L)";

    /** Source-literal for an absent snapshot component when a validator flag is off. */
    private static final String NULL_EXPR = "null";

    /** Lambda parameter name for the managed entity inside the {@code findById*} map bodies. */
    private static final String ENTITY_VAR = "entity";

    /** Statement prefix opening a {@code findById(id).map(entity -> } body. */
    private static final String FIND_MAP_PREFIX = "return $L.map(" + ENTITY_VAR + " -> ";

    /** Local variable name for the existing managed entity in the id-bearing save upsert branch. */
    private static final String EXISTING_LOCAL = "existing";

    /** Control-flow header opening the id-bearing branch of the save / save-versioned bodies. */
    private static final String IF_ID_PRESENT = "if ($N.getId() != null)";

    /** Statement loading the existing managed entity by the model's id inside the id-bearing branch. */
    private static final String LOAD_EXISTING_STATEMENT = "final $T " + EXISTING_LOCAL + " = $L.orElse(null)";

    /** Control-flow header opening the row-exists branch of the id-bearing save upsert. */
    private static final String IF_EXISTING_NOT_NULL = "if (" + EXISTING_LOCAL + " != null)";

    /** The by-id methods' identifier parameter. */
    private static final String ID_PARAM = "id";

    /** The model's identifier, read in the id-bearing save branch. */
    private static final String MODEL_ID = MODEL_PARAM + ".getId()";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor. */
    private final String processorName;

    /** Whether the filter chain (filtered findAll / count / delete-write) is active for this entity. */
    private final boolean filterEnabled;

    /** Whether the count surface is active for this entity. */
    private final boolean countEnabled;

    /** Whether the aggregate surface is active for this entity. */
    private final boolean aggregateEnabled;

    /** The resolved bulk configuration driving the envelope-bulk and filtered-write surfaces. */
    private final BulkConfig bulkConfig;

    /**
     * Helper emitting the filtered/bulk output-port superinterfaces
     * and boundary-mapping delegations — kept separate so this
     * class stays under the method-count budget.
     */
    private final PersistenceAdapterBulkSupport bulkSupport;

    /** Writes the to-one references a domain model carries onto the stored row. */
    private final JpaReferenceWrites references;

    /** Addresses an owned entity's rows by id within the caller's scope. */
    private final JpaOwnedRows ownedRows;

    /**
     * Creates a new persistence-adapter class generator with no
     * filter, count, aggregate, or bulk surface.
     *
     * @param metadata      the entity metadata; must carry a
     *                      non-{@code SAME} {@link DtoTypology}
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public PersistenceAdapterClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new persistence-adapter class generator.
     *
     * @param metadata         the entity metadata; must carry a
     *                         non-{@code SAME} {@link DtoTypology}
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the filter chain is active
     * @param countEnabled     whether the count surface is active
     * @param aggregateEnabled whether the aggregate surface is
     *                         active
     * @param bulkConfig       the resolved bulk configuration
     */
    public PersistenceAdapterClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        if (metadata.naming().dtoTypology().isSame()) {

            throw new IllegalArgumentException(
                "PersistenceAdapterClassGenerator requires a SINGLE-mode DtoTypology (got SAME)");
        }
        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.countEnabled = countEnabled;
        this.aggregateEnabled = aggregateEnabled;
        this.bulkConfig = bulkConfig;
        this.bulkSupport = new PersistenceAdapterBulkSupport(metadata, MAPPER_FIELD);
        this.references = new JpaReferenceWrites(metadata);
        this.ownedRows = new JpaOwnedRows(metadata);
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and
     * its backing {@code {Entity}PersistenceAdapter} {@code @Component} as a
     * pair of {@link JavaFile}s, in that order.
     *
     * <p>
     * The interface {@code extends} the à-la-carte framework output-port
     * interfaces — over the application-layer domain type — that the entity's
     * operation set requires; the adapter implements that single composed
     * interface and weaves the entity mapper at the persistence boundary. The
     * service injects the interface, so a persistence behavior can wrap the
     * port with a plain interface proxy.
     * </p>
     *
     * @return the generated port interface and adapter, in that order
     */
    public List<JavaFile> generate() {

        final CrudOperationSet ops = metadata.operations();
        final ClassName repoType = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + REPO_SUFFIX);
        final String repoField = NamingConventions.decapitalize(metadata.entitySimpleName()) + REPO_SUFFIX;

        final ClassName mapperType = mapperTypeName();
        final ClassName entityType = metadata.entityTypeName();
        final ClassName domainType = metadata.naming().dtoTypology().domainTypeOr(entityType);

        final String generatedName = metadata.entitySimpleName() + SUFFIX;

        final List<TypeName> superInterfaces = new ArrayList<>();
        addSuperInterfaces(superInterfaces, ops, domainType);
        bulkSupport.collectSuperInterfaces(superInterfaces, domainType, filterEnabled, countEnabled, aggregateEnabled,
            bulkConfig);

        final JavaFile portInterface = PortInterfaceEmitter.emit(metadata.packageName(),
            metadata.entitySimpleName() + PORT_SUFFIX, superInterfaces, processorName);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build());

        builder.addSuperinterface(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + PORT_SUFFIX));

        builder.addField(FieldSpec.builder(repoType, repoField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(mapperType, MAPPER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());

        if (needsEntityManager(ops)
            || references.applies()
            || ownedRows.locksThroughEntityManager(ops)
            || ownedRows.asksParent()) {

            builder.addField(FieldSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringClassNames.PERSISTENCE_CONTEXT)
                .build());
        }

        if (references.applies()) {

            builder.addMethod(references.resolver(ENTITY_MANAGER_FIELD))
                .addMethod(references.helper(entityType, domainType));
        }

        if (references.checksReadScope()) {

            builder.addMethod(references.ownedResolver());
        }

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(repoType, repoField).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(mapperType, MAPPER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(CONSTRUCTOR_ASSIGNMENT, repoField, repoField)
            .addStatement(CONSTRUCTOR_ASSIGNMENT, MAPPER_FIELD, MAPPER_FIELD);
        ownedRows.inject(builder, constructor, CONSTRUCTOR_ASSIGNMENT);
        references.injectTargets(builder, constructor, CONSTRUCTOR_ASSIGNMENT);
        builder.addMethod(constructor.build());

        addDelegationMethods(builder, ops, repoField, entityType, domainType);
        ownedRows.addParentWritable(builder, ENTITY_MANAGER_FIELD);
        bulkSupport.addDelegationMethods(builder, repoField, domainType, filterEnabled, countEnabled, aggregateEnabled,
            bulkConfig);

        final JavaFile adapter = JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
        return List.of(portInterface, adapter);
    }

    private ClassName mapperTypeName() {

        final ClassName mapper = metadata.naming().dtoTypology().entityMapperType();

        if (mapper != null) {

            return mapper;
        }
        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + ENTITY_MAPPER_SUFFIX);
    }

    private void addSuperInterfaces(
        final List<TypeName> superInterfaces, final CrudOperationSet ops, final ClassName domainType) {

        addReadSuperInterfaces(superInterfaces, ops, domainType);
        addWriteSuperInterfaces(superInterfaces, ops, domainType);
    }

    private void addReadSuperInterfaces(
        final List<TypeName> superInterfaces, final CrudOperationSet ops, final ClassName domainType) {

        if (servesFindById(ops)) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, metadata.boxedIdType(), domainType));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_EXISTS_BY_ID, metadata.boxedIdType()));
        }

        if (needsVersionSnapshot(ops)) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, metadata.boxedIdType()));
        }

        if (metadata.hasBusinessKey()) {

            superInterfaces.add(ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY,
                metadata.businessKey().keyType(), domainType));
        }
    }

    private void addWriteSuperInterfaces(
        final List<TypeName> superInterfaces, final CrudOperationSet ops, final ClassName domainType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, domainType));
        }

        if (ops.hasDeleteById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_BY_ID, metadata.boxedIdType()));
        }

        if (ops.hasUpdateById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID,
                metadata.boxedIdType(), domainType));
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID_IF,
                metadata.boxedIdType(), domainType));
        }

        if (ownedRows.asksParent()) {

            superInterfaces.add(SpringClassNames.OUTPUT_PORT_WRITABLE_PARENT);
        }
    }

    private void addDelegationMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        addCrudDelegationMethods(builder, ops, repoField, entityType, domainType);
        addSnapshotDelegationMethods(builder, ops, repoField, entityType, domainType);

        if (metadata.hasBusinessKey()) {

            builder.addMethod(BusinessKeyDelegation.findByBusinessKey(metadata, repoField, MAPPER_FIELD, domainType));
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            addCompareAndSetMethod(builder, entityType, domainType);
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private void addCrudDelegationMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            addSaveMethod(builder, repoField, entityType, domainType);
        }

        if (servesFindById(ops)) {

            addFindByIdMethod(builder, repoField, domainType);
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            addExistsByIdMethod(builder, repoField);
        }

        if (ops.hasDeleteById()) {

            addDeleteByIdMethod(builder, repoField, domainType);
        }

        if (ops.hasUpdateById()) {

            addUpdateByIdMethod(builder, repoField, entityType, domainType);
        }
    }

    // An owned entity's bulk services load every addressed row through the narrowed lookup before writing.
    private boolean servesFindById(final CrudOperationSet ops) {

        return ops.hasFindById()
            || ops.hasPatchById()
            || ServiceOwnedWritesWeave.writesOwnedRowsInBulk(metadata, bulkConfig);
    }

    private void addSnapshotDelegationMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        if (capturesSnapshot()) {

            addVersionedOverrides(builder, ops, repoField, entityType, domainType);
        }

        if (needsVersionSnapshot(ops)) {

            addLoadVersionSnapshotMethod(builder, repoField);
        }
    }

    private boolean needsVersionSnapshot(final CrudOperationSet ops) {

        return (metadata.versioned() || metadata.auditable())
            && (ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById());
    }

    private void addLoadVersionSnapshotMethod(final TypeSpec.Builder builder, final String repoField) {

        builder.addMethod(MethodSpec.methodBuilder("loadVersionSnapshot")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(FIND_MAP_PREFIX + snapshotExpr(ENTITY_VAR) + ")",
                ownedRows.writable(repoField, repoId(ID_PARAM)), SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    private boolean capturesSnapshot() {

        return metadata.versioned() || metadata.auditable();
    }

    private String versionComponentExpr(final String entityVar) {

        if (metadata.versioned()) {

            return entityVar + ".getVersion()";
        }

        return NULL_EXPR;
    }

    private String lastModifiedComponentExpr(final String entityVar) {

        if (metadata.auditable()) {

            return entityVar + ".getLastModifiedAt()";
        }

        return NULL_EXPR;
    }

    private String snapshotExpr(final String entityVar) {

        return "new $T(" + versionComponentExpr(entityVar) + ", " + lastModifiedComponentExpr(entityVar) + ")";
    }

    private void addVersionedOverrides(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            addSaveVersionedMethod(builder, repoField, entityType, domainType);
        }

        if (ops.hasFindById() || ops.hasPatchById()) {

            addFindByIdVersionedMethod(builder, repoField, domainType);
        }

        if (ops.hasUpdateById()) {

            addUpdateByIdVersionedMethod(builder, repoField, entityType, domainType);
        }
    }

    private ParameterizedTypeName versionedResultOf(final ClassName domainType) {

        return ParameterizedTypeName.get(SpringClassNames.VERSIONED_RESULT, domainType);
    }

    private void addSaveVersionedMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("saveVersioned")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versionedResultOf(domainType))
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build());

        emitUpsertWhenIdPresent(method, repoField, entityType, domainType, true);

        method.addStatement(SAVE_MANAGED_STATEMENT, entityType, MANAGED_LOCAL, repoField, mappedForWrite())
            .addStatement(FLUSH_STATEMENT, SpringClassNames.JPA_FLUSH, ENTITY_MANAGER_FIELD)
            .addStatement(DECLARE_SNAPSHOT_STATEMENT + snapshotExpr(MANAGED_LOCAL), SpringClassNames.VERSION_SNAPSHOT,
                SNAPSHOT_LOCAL, SpringClassNames.VERSION_SNAPSHOT)
            .addStatement(RETURN_VERSIONED_STATEMENT, SpringClassNames.VERSIONED_RESULT, MAPPER_FIELD, MANAGED_LOCAL,
                SNAPSHOT_LOCAL);
        builder.addMethod(method.build());
    }

    private void addFindByIdVersionedMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName domainType) {

        builder.addMethod(MethodSpec.methodBuilder("findByIdVersioned")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, versionedResultOf(domainType)))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(
                FIND_MAP_PREFIX + "new $T<>($N.toDomain(" + ENTITY_VAR + "), " + snapshotExpr(ENTITY_VAR) + "))",
                ownedRows.readable(repoField, repoId(ID_PARAM)), SpringClassNames.VERSIONED_RESULT, MAPPER_FIELD,
                SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    private void addUpdateByIdVersionedMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        builder.addMethod(MethodSpec.methodBuilder("updateByIdVersioned")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versionedResultOf(domainType))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(LOAD_MANAGED_STATEMENT, entityType, MANAGED_LOCAL,
                ownedRows.locked(repoField, ENTITY_MANAGER_FIELD, repoId(ID_PARAM)),
                OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, ID_PARAM)
            .addStatement(PATCH_MANAGED_STATEMENT, MAPPER_FIELD, MODEL_PARAM, MANAGED_LOCAL)
            .addCode(ownedRows.ownerOnto(MANAGED_LOCAL, MODEL_PARAM))
            .addCode(references.onto(MANAGED_LOCAL, MODEL_PARAM))
            .addStatement(FLUSH_STATEMENT, SpringClassNames.JPA_FLUSH, ENTITY_MANAGER_FIELD)
            .addStatement(DECLARE_SNAPSHOT_STATEMENT + snapshotExpr(MANAGED_LOCAL), SpringClassNames.VERSION_SNAPSHOT,
                SNAPSHOT_LOCAL, SpringClassNames.VERSION_SNAPSHOT)
            .addStatement(RETURN_VERSIONED_STATEMENT, SpringClassNames.VERSIONED_RESULT, MAPPER_FIELD, MANAGED_LOCAL,
                SNAPSHOT_LOCAL)
            .build());
    }

    private void addSaveMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build());

        emitUpsertWhenIdPresent(method, repoField, entityType, domainType, false);

        method.addStatement(SAVE_MANAGED_STATEMENT, entityType, MANAGED_LOCAL, repoField, mappedForWrite())
            .addStatement(FLUSH_STATEMENT, SpringClassNames.JPA_FLUSH, ENTITY_MANAGER_FIELD)
            .addStatement(RETURN_MANAGED_DOMAIN, MAPPER_FIELD, MANAGED_LOCAL);
        builder.addMethod(method.build());
    }

    /**
     * Emits the id-bearing upsert branch for {@code save}/{@code saveVersioned}
     * in non-SAME topologies: when the model carries an id and the row
     * already exists, route through the managed-entity patch flow so
     * Hibernate sees a managed entity (not a fresh detached one with
     * null {@code @Version} that would trip the
     * {@code PropertyValueException} guard).
     *
     * <p>
     * In SAME mode the entity IS the domain — the existing
     * {@code repo.save} call already does a {@code merge}, so no
     * upsert branch is needed; this method is a no-op there.
     * </p>
     *
     * @param method     the method-spec builder receiving the branch
     * @param repoField  the repository-field name to query
     * @param entityType the JPA entity type for the local declaration
     * @param domainType the domain type a refusal names
     * @param versioned  when {@code true}, returns a
     *                   {@code VersionedResult}; otherwise the
     *                   mapped domain directly
     */
    private void emitUpsertWhenIdPresent(
        final MethodSpec.Builder method, final String repoField, final ClassName entityType, final ClassName domainType,
        final boolean versioned) {

        if (metadata.naming().dtoTypology().isSame()) {

            return;
        }
        method.beginControlFlow(IF_ID_PRESENT, MODEL_PARAM)
            .addStatement(LOAD_EXISTING_STATEMENT, entityType,
                ownedRows.locked(repoField, ENTITY_MANAGER_FIELD, repoId(MODEL_ID)))
            .beginControlFlow(IF_EXISTING_NOT_NULL)
            .addStatement(PATCH_MANAGED_STATEMENT, MAPPER_FIELD, MODEL_PARAM, EXISTING_LOCAL)
            .addCode(ownedRows.ownerOnto(EXISTING_LOCAL, MODEL_PARAM))
            .addCode(references.onto(EXISTING_LOCAL, MODEL_PARAM))
            .addStatement(FLUSH_STATEMENT, SpringClassNames.JPA_FLUSH, ENTITY_MANAGER_FIELD);

        if (versioned) {

            method
                .addStatement(DECLARE_SNAPSHOT_STATEMENT + snapshotExpr(EXISTING_LOCAL),
                    SpringClassNames.VERSION_SNAPSHOT, SNAPSHOT_LOCAL, SpringClassNames.VERSION_SNAPSHOT)
                .addStatement(RETURN_VERSIONED_STATEMENT, SpringClassNames.VERSIONED_RESULT, MAPPER_FIELD,
                    EXISTING_LOCAL, SNAPSHOT_LOCAL);
        } else {

            method.addStatement(RETURN_MANAGED_DOMAIN, MAPPER_FIELD, EXISTING_LOCAL);
        }
        method.endControlFlow();

        ownedRows.refuseForeignRow(method, ENTITY_MANAGER_FIELD, entityType, repoId(MODEL_ID),
            CodeBlock.of("throw new $T($T.class, $L)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, MODEL_ID));
        method.endControlFlow();
    }

    private void addFindByIdMethod(final TypeSpec.Builder builder, final String repoField, final ClassName domainType) {

        builder.addMethod(MethodSpec.methodBuilder("findById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L.map($N::toDomain)", ownedRows.readable(repoField, repoId(ID_PARAM)), MAPPER_FIELD)
            .build());
    }

    private void addExistsByIdMethod(final TypeSpec.Builder builder, final String repoField) {

        builder.addMethod(MethodSpec.methodBuilder("existsById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", ownedRows.exists(repoField, repoId(ID_PARAM)))
            .build());
    }

    private
        void addDeleteByIdMethod(final TypeSpec.Builder builder, final String repoField, final ClassName domainType) {

        builder.addMethod(MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(ownedRows.delete(repoField, ENTITY_MANAGER_FIELD, repoId(ID_PARAM), domainType, ID_PARAM))
            .build());
    }

    /**
     * Returns the expression to pass to a repository call for the given
     * in-scope id expression. For a strongly-typed id under a SPLIT /
     * SINGLE topology the wire-facing id ({@code UUID}) is wrapped into
     * the {@code @EmbeddedId} type via the entity mapper's bridge method;
     * otherwise it is the id expression unchanged.
     *
     * @param  idExpr the in-scope id expression (e.g. {@code "id"})
     * @return        the repository-facing id expression
     */
    private CodeBlock repoId(final String idExpr) {

        if (metadata.idBridge() == null) {

            return CodeBlock.of("$L", idExpr);
        }
        return CodeBlock.of("$N.map($L)", MAPPER_FIELD, idExpr);
    }

    private void addUpdateByIdMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName entityType,
        final ClassName domainType) {

        builder.addMethod(MethodSpec.methodBuilder("updateById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(LOAD_MANAGED_STATEMENT, entityType, MANAGED_LOCAL,
                ownedRows.locked(repoField, ENTITY_MANAGER_FIELD, repoId(ID_PARAM)),
                OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, ID_PARAM)
            .addStatement(PATCH_MANAGED_STATEMENT, MAPPER_FIELD, MODEL_PARAM, MANAGED_LOCAL)
            .addCode(ownedRows.ownerOnto(MANAGED_LOCAL, MODEL_PARAM))
            .addCode(references.onto(MANAGED_LOCAL, MODEL_PARAM))
            .addStatement(FLUSH_STATEMENT, SpringClassNames.JPA_FLUSH, ENTITY_MANAGER_FIELD)
            .addStatement(RETURN_MANAGED_DOMAIN, MAPPER_FIELD, MANAGED_LOCAL)
            .build());
    }

    // The locked row is patched in place, exactly as a replacement by id is, so dirty checking writes it; the
    // mapped model only lends the writer the version the replacement carries, when the domain has one.
    private void addCompareAndSetMethod(
        final TypeSpec.Builder builder, final ClassName entityType, final ClassName domainType) {

        final CodeBlock write = CodeBlock.builder()
            .add("return $T.updateIf($N, $T.class, $L, $N, $N.toEntity($N), $N -> {\n",
                SpringClassNames.JPA_CONDITIONAL_WRITER, ENTITY_MANAGER_FIELD, entityType,
                ownedRows.conditionalRow(repoId(ID_PARAM)), CompareAndSetSurface.EXPECTED_PARAM, MAPPER_FIELD,
                MODEL_PARAM, MANAGED_LOCAL)
            .indent()
            .addStatement(PATCH_MANAGED_STATEMENT, MAPPER_FIELD, MODEL_PARAM, MANAGED_LOCAL)
            .add(ownedRows.ownerOnto(MANAGED_LOCAL, MODEL_PARAM))
            .add(references.onto(MANAGED_LOCAL, MODEL_PARAM))
            .addStatement("return $N", MANAGED_LOCAL)
            .unindent()
            .add("}).map($N::toDomain);\n", MAPPER_FIELD)
            .build();

        builder.addMethod(JpaCompareAndSetEmitter.signature(metadata.boxedIdType(), ID_PARAM, domainType, MODEL_PARAM)
            .addCode(write)
            .build());
        builder.addMethod(
            JpaCompareAndSetEmitter.fieldsSignature(metadata.boxedIdType(), ID_PARAM, domainType, MODEL_PARAM)
                .addStatement("return $T.updateFieldsIf($N, $T.class, $L, $N, $N.toEntity($N), $N).map($N::toDomain)",
                    SpringClassNames.JPA_CONDITIONAL_WRITER, ENTITY_MANAGER_FIELD, entityType,
                    ownedRows.conditionalRow(repoId(ID_PARAM)), CompareAndSetSurface.EXPECTED_PARAM, MAPPER_FIELD,
                    MODEL_PARAM, CompareAndSetSurface.FIELDS_PARAM, MAPPER_FIELD)
                .build());
    }

    private CodeBlock mappedForWrite() {

        return references.wrap(CodeBlock.of("$N.toEntity($N)", MAPPER_FIELD, MODEL_PARAM),
            CodeBlock.of("$N", MODEL_PARAM));
    }

    private static boolean needsEntityManager(final CrudOperationSet ops) {

        return ops.hasSave() || ops.hasUpdateById() || ops.hasPatchById();
    }
}
