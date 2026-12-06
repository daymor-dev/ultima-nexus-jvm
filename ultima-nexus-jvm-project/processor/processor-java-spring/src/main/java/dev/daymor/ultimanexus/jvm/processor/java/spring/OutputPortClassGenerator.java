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
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates a Spring {@code @Component} output port class from
 * entity metadata.
 *
 * <p>
 * The generated class implements the appropriate Ultima Nexus
 * output port interfaces and delegates persistence operations to
 * the generated repository. PATCH semantics live in the generated
 * {@code *Service} (which uses the per-entity {@code PatchApplier})
 * — the output port only exposes the underlying {@code save} /
 * {@code findById} primitives.
 * </p>
 *
 * {@snippet :
 *
 * OutputPortClassGenerator gen = new OutputPortClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class OutputPortClassGenerator {

    /**
     * The suffix for custom base type implementations.
     */
    private static final String IMPL_SUFFIX = "Impl";

    /**
     * The parameter name for the model in output port methods.
     */
    private static final String MODEL_PARAM = "model";

    /** The statement saving one entity through the repository. */
    private static final String RETURN_SAVED = "return $N.save($L)";

    /** The adapter's entity-manager field, which resolves the references a write names by id. */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** Source-literal for an absent snapshot component when a validator flag is off. */
    private static final String NULL_SNAPSHOT_COMPONENT = "null";

    /** Source-expression for the version component of a snapshot when the entity is versioned. */
    private static final String VERSION_EXPR = "entity.getVersion()";

    /** Source-expression for the last-modified component of a snapshot when the entity is auditable. */
    private static final String LAST_MODIFIED_EXPR = "entity.getLastModifiedAt()";

    /**
     * The constructor-body assignment template emitted for every
     * injected dependency.
     */
    private static final String CONSTRUCTOR_ASSIGNMENT = "this.$N = $N";

    /** The parameter name for the FindAllQuery argument on findAll signatures. */
    private static final String QUERY_PARAM = "query";

    /**
     * The generated findAll method name.
     */
    private static final String FIND_ALL_METHOD = "findAll";

    /** The generated findById method name — the read-side version-snapshot source. */
    private static final String FIND_BY_ID_METHOD = "findById";

    /** Prefix for delegation statements that return the result of calling a method on the repository field. */
    private static final String RETURN_FIELD_DOT_PREFIX = "return $N.";

    /** Delegation statement format for the unfiltered findAll(FindAllQuery) overload. */
    private static final String RETURN_QUERY_FIND_ALL = RETURN_FIELD_DOT_PREFIX + FIND_ALL_METHOD + "(query)";

    /** Parameter name for the filter argument on filter / count delegation. */
    private static final String FILTER_PARAM = "filter";

    /** Delegation statement format for the filtered findAll overload. */
    private static final String RETURN_FILTER_QUERY_FIND_ALL
        = RETURN_FIELD_DOT_PREFIX + FIND_ALL_METHOD + "(" + FILTER_PARAM + ", query)";

    /** The generated count method name. */
    private static final String COUNT_METHOD = "count";

    /** The generated aggregate method name. */
    private static final String AGGREGATE_METHOD = "aggregate";

    /** The by-id methods' identifier parameter. */
    private static final String ID_PARAM = "id";

    /**
     * The entity metadata.
     */
    private final EntityMetadata metadata;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /**
     * Whether filtering is enabled for the entity (so the output
     * port implements {@code OutputPortFindAllFiltered} instead of
     * {@code OutputPortFindAll}).
     */
    private final boolean filterEnabled;

    /**
     * Whether the count surface is enabled. When {@code true}, the
     * output port also implements {@code OutputPortCountFiltered}
     * and delegates {@code count()} / {@code count(filter)} to the
     * repository. The chain is uniformly filter-aware: entities
     * with count enabled but no
     * {@code @Queryable(filterable = true)} still go through the
     * filter-aware count path with {@code FilterRequest.empty()}.
     */
    private final boolean countEnabled;

    /**
     * Whether the aggregate surface is enabled. When {@code true},
     * the output port also implements
     * {@code OutputPortAggregateFiltered} and delegates
     * {@code aggregate(...)} to the repository.
     */
    private final boolean aggregateEnabled;

    /**
     * Which slice of the persistence surface this output port carries:
     * the unified single port, or one half of the CQRS split.
     */
    private final Mode mode;

    /** Resolves the to-one references a written entity names by id to the managed rows. */
    private final JpaReferenceWrites references;

    /** The bulk and filtered-write surface the port adds and delegates. */
    private final OutputPortBulkDelegation bulkDelegation;

    /**
     * Creates a new output port class generator with filtering,
     * count, and the bulk surface disabled.
     *
     * {@snippet :
     *
     * OutputPortClassGenerator gen = new OutputPortClassGenerator(metadata, "proc.Name");
     * }
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public OutputPortClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new output port class generator.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     * @param bulkConfig       the resolved bulk configuration; drives
     *                         the {@code OutputPort*Filtered}
     *                         delegations.
     */
    public OutputPortClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        this(metadata, processorName, filterEnabled, countEnabled, aggregateEnabled, bulkConfig, Mode.UNIFIED);
    }

    /**
     * Creates a new output port class generator for a specific
     * {@link Mode} — the unified single output port, or one half of the
     * CQRS read/write split.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is enabled
     * @param bulkConfig       the resolved bulk configuration
     * @param mode             which slice of the persistence surface the
     *                         output port carries
     */
    public OutputPortClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig, final Mode mode) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.countEnabled = countEnabled;
        this.aggregateEnabled = aggregateEnabled;
        this.mode = mode;
        this.references = JpaReferenceWrites.forEntityModel(metadata);
        this.bulkDelegation = new OutputPortBulkDelegation(metadata, bulkConfig, references);
    }

    /**
     * Generates the composed port interface and its backing adapter as a
     * pair of {@link JavaFile}s.
     *
     * <p>
     * The first file is the composed {@code {Entity}OutputPort} port
     * interface — the hexagonal contract the generated service injects —
     * which {@code extends} the à-la-carte framework output-port interfaces
     * the entity's operation set requires. The second is the
     * {@code {Entity}PersistenceAdapter} {@code @Component} that implements
     * that single composed interface and delegates to the generated
     * repository. Building both from one surface list keeps the interface's
     * {@code extends} clause and the adapter's port surface in lockstep.
     * </p>
     *
     * {@snippet :
     * List<JavaFile> files = gen.generate();
     * files.forEach(file -> file.writeTo(filer));
     * }
     *
     * @return the generated port interface and adapter, in that order
     */
    public List<JavaFile> generate() {

        final CrudOperationSet ops = metadata.persistenceOperations();
        final ClassName repoType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + mode.repoSuffix());
        final String repoField = NamingConventions.decapitalize(metadata.entitySimpleName()) + mode.repoSuffix();

        final List<JavaFile> files = new ArrayList<>(2);

        final String generatedName;

        if (metadata.hasBaseType()) {

            generatedName = metadata.entitySimpleName() + mode.portSuffix() + IMPL_SUFFIX;
        } else {

            files.add(PortInterfaceEmitter.emit(metadata.packageName(), metadata.entitySimpleName() + mode.portSuffix(),
                portSuperInterfaces(ops), portExtraInterfaceMethods(ops), processorName));
            generatedName = metadata.entitySimpleName() + mode.adapterSuffix();
        }

        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build());

        addPortSuperType(builder);

        builder.addField(FieldSpec.builder(repoType, repoField, Modifier.PRIVATE, Modifier.FINAL).build());

        if (resolvesReferences() || writesConditionally()) {

            builder.addField(FieldSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringClassNames.PERSISTENCE_CONTEXT)
                .build());
        }

        if (resolvesReferences()) {

            builder.addMethod(references.resolver(ENTITY_MANAGER_FIELD))
                .addMethod(references.entityHelper(metadata.entityTypeName()));
        }

        final MethodSpec.Builder constructorBuilder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(repoType, repoField).addModifiers(Modifier.FINAL).build())
            .addStatement(CONSTRUCTOR_ASSIGNMENT, repoField, repoField);

        CustomDependencySupport.addCustomDependencies(builder, constructorBuilder, metadata, repoField);
        builder.addMethod(constructorBuilder.build());

        addDelegationMethods(builder, ops, repoField);

        files.add(
            JavaFile.builder(metadata.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build());
        return files;
    }

    /**
     * Adds the adapter's single port super-type: the user's custom base type
     * when present (which already extends the framework output-port
     * interfaces), otherwise the generated composed {@code {Entity}OutputPort}
     * interface.
     *
     * @param builder the adapter type builder.
     */
    private void addPortSuperType(final TypeSpec.Builder builder) {

        if (metadata.hasBaseType()) {

            if (metadata.baseTypeIsInterface()) {

                builder.addSuperinterface(metadata.baseType());
            } else {

                builder.superclass(metadata.baseType());
            }
            return;
        }
        builder
            .addSuperinterface(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + mode.portSuffix()));
    }

    private List<TypeName> portSuperInterfaces(final CrudOperationSet ops) {

        final List<TypeName> superInterfaces = new ArrayList<>();

        if (mode.emitsRead()) {

            addReadSuperInterfaces(superInterfaces, ops);
        }

        if (mode.emitsWrite()) {

            addWriteSuperInterfaces(superInterfaces, ops);
        }
        return superInterfaces;
    }

    private List<MethodSpec> portExtraInterfaceMethods(final CrudOperationSet ops) {

        if (mode.emitsWrite() && ops.hasDeleteById() && metadata.restorable()) {

            return List.of(RestoreOutputPortSupport.includingDeletedInterfaceMethod(metadata));
        }
        return List.of();
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private void addReadSuperInterfaces(final List<TypeName> superInterfaces, final CrudOperationSet ops) {

        if (ops.hasFindById() || ops.hasPatchById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_EXISTS_BY_ID, metadata.boxedIdType()));
        }

        if (metadata.hasBusinessKey()) {

            superInterfaces.add(ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY,
                metadata.businessKey().keyType(), metadata.entityTypeName()));
        }

        if (needsVersionSnapshot(ops)) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, metadata.boxedIdType()));
        }

        if (ops.hasFindAll()) {

            superInterfaces.add(findAllSuperInterface());
        }

        if (countEnabled) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_COUNT_FILTERED, metadata.boxedIdType()));
        }

        if (aggregateEnabled) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_AGGREGATE_FILTERED, metadata.boxedIdType()));
        }
    }

    private void addWriteSuperInterfaces(final List<TypeName> superInterfaces, final CrudOperationSet ops) {

        if (ops.hasSave() || ops.hasPatchById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, metadata.entityTypeName()));
        }

        if (ops.hasDeleteById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_BY_ID, metadata.boxedIdType()));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_RESTORE_BY_ID, metadata.boxedIdType()));
            superInterfaces.add(ParameterizedTypeName.get(SpringSoftDeleteClassNames.OUTPUT_PORT_FIND_ALL_DELETED,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (ops.hasUpdateById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID_IF,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }
        bulkDelegation.addSuperInterfaces(superInterfaces);
    }

    private TypeName findAllSuperInterface() {

        final ClassName findAllSuper;

        if (filterEnabled) {

            findAllSuper = SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED;
        } else {

            findAllSuper = SpringClassNames.OUTPUT_PORT_FIND_ALL;
        }
        return ParameterizedTypeName.get(findAllSuper, metadata.boxedIdType(), metadata.entityTypeName());
    }

    private boolean needsVersionSnapshot(final CrudOperationSet ops) {

        return (metadata.versioned() || metadata.auditable())
            && (ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById());
    }

    private void addLoadVersionSnapshotMethod(final TypeSpec.Builder builder, final String repoField) {

        final String mapper
            = RETURN_FIELD_DOT_PREFIX + FIND_BY_ID_METHOD + "(id).map(entity -> new $T(" + snapshotComponents() + "))";
        builder.addMethod(MethodSpec.methodBuilder("loadVersionSnapshot")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(idParameter())
            .addStatement(mapper, repoField, SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    private String snapshotComponents() {

        String versionExpr = NULL_SNAPSHOT_COMPONENT;

        if (metadata.versioned()) {

            versionExpr = VERSION_EXPR;
        }

        String lastModifiedExpr = NULL_SNAPSHOT_COMPONENT;

        if (metadata.auditable()) {

            lastModifiedExpr = LAST_MODIFIED_EXPR;
        }
        return versionExpr + ", " + lastModifiedExpr;
    }

    private
        void addDelegationMethods(final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField) {

        if (mode.emitsRead()) {

            addReadDelegationMethods(builder, ops, repoField);
        }

        if (mode.emitsWrite()) {

            addWriteDelegationMethods(builder, ops, repoField);
        }
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private void addReadDelegationMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField) {

        if (ops.hasFindById() || ops.hasPatchById()) {

            builder.addMethod(MethodSpec.methodBuilder(FIND_BY_ID_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, metadata.entityTypeName()))
                .addParameter(idParameter())
                .addStatement(RETURN_FIELD_DOT_PREFIX + FIND_BY_ID_METHOD + "(id)", repoField)
                .build());
        }

        if (metadata.hasBusinessKey()) {

            builder.addMethod(MethodSpec.methodBuilder("findByBusinessKey")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, metadata.entityTypeName()))
                .addParameter(ParameterSpec.builder(metadata.businessKey().keyType(), "businessKey")
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement(RETURN_FIELD_DOT_PREFIX + "findByBusinessKey(businessKey)", repoField)
                .build());
        }

        if (needsVersionSnapshot(ops)) {

            addLoadVersionSnapshotMethod(builder, repoField);
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            builder.addMethod(MethodSpec.methodBuilder("existsById")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(boolean.class)
                .addParameter(idParameter())
                .addStatement("return $N.existsById(id)", repoField)
                .build());
        }

        if (ops.hasFindAll()) {

            addFindAllMethod(builder, repoField);
        }

        if (countEnabled) {

            addCountMethods(builder, repoField);
        }

        if (aggregateEnabled) {

            addAggregateMethods(builder, repoField);
        }
    }

    private void addWriteDelegationMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String repoField) {

        if (ops.hasSave() || ops.hasPatchById()) {

            builder.addMethod(MethodSpec.methodBuilder("save")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(metadata.entityTypeName())
                .addParameter(
                    ParameterSpec.builder(metadata.entityTypeName(), MODEL_PARAM).addModifiers(Modifier.FINAL).build())
                .addStatement(RETURN_SAVED, repoField, references.wrap(CodeBlock.of("$N", MODEL_PARAM)))
                .build());
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(MethodSpec.methodBuilder("deleteById")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(void.class)
                .addParameter(idParameter())
                .addStatement("$N.deleteById(id)", repoField)
                .build());
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            RestoreOutputPortSupport.addRestoreDelegationMethods(builder, metadata, repoField);
        }

        if (ops.hasUpdateById()) {

            addUpdateByIdMethod(builder, repoField);
        }

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            builder.addMethod(JpaCompareAndSetEmitter.entityModel(metadata, references, ENTITY_MANAGER_FIELD))
                .addMethod(JpaCompareAndSetEmitter.fieldsEntityModel(metadata, ENTITY_MANAGER_FIELD));
        }
        bulkDelegation.addDelegationMethods(builder, repoField);
    }

    private void addAggregateMethods(final TypeSpec.Builder builder, final String repoField) {

        final ParameterizedTypeName mapStringObject
            = ParameterizedTypeName.get(SpringClassNames.MAP, ClassName.get(String.class), ClassName.get(Object.class));
        final ParameterizedTypeName listOfRows = ParameterizedTypeName.get(SpringClassNames.LIST, mapStringObject);
        builder.addMethod(MethodSpec.methodBuilder(AGGREGATE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfRows)
            .addParameter(ParameterSpec.builder(SpringClassNames.AGGREGATE_REQUEST, AGGREGATE_METHOD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $N.$N($N, $N)", repoField, AGGREGATE_METHOD, AGGREGATE_METHOD, FILTER_PARAM)
            .build());
    }

    private void addCountMethods(final TypeSpec.Builder builder, final String repoField) {

        builder.addMethod(MethodSpec.methodBuilder(COUNT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addStatement("return $N.count()", repoField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(COUNT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $N.count($N)", repoField, FILTER_PARAM)
            .build());
    }

    private void addFindAllMethod(final TypeSpec.Builder builder, final String repoField) {

        final ParameterizedTypeName pageOfEntity
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, metadata.entityTypeName());
        final ParameterizedTypeName queryOfEntity
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, metadata.entityTypeName());

        if (filterEnabled) {

            builder.addMethod(MethodSpec.methodBuilder(FIND_ALL_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(pageOfEntity)
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(queryOfEntity, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
                .addStatement(RETURN_FILTER_QUERY_FIND_ALL, repoField)
                .build());
            return;
        }
        builder.addMethod(MethodSpec.methodBuilder(FIND_ALL_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(pageOfEntity)
            .addParameter(ParameterSpec.builder(queryOfEntity, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_QUERY_FIND_ALL, repoField)
            .build());
    }

    private void addUpdateByIdMethod(final TypeSpec.Builder builder, final String repoField) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("updateById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(metadata.entityTypeName())
            .addParameter(idParameter())
            .addParameter(
                ParameterSpec.builder(metadata.entityTypeName(), MODEL_PARAM).addModifiers(Modifier.FINAL).build());

        method.addCode("final var b = model.toBuilder();\n");

        if (metadata.versioned()) {

            method
                .addStatement("final $T existing = $N.findById(id).orElseThrow()", metadata.entityTypeName(), repoField)
                .addStatement(RETURN_SAVED, repoField,
                    references.wrap(CodeBlock.of("b.id(id).version(existing.getVersion()).build()")));
        } else {

            method.addStatement(RETURN_SAVED, repoField, references.wrap(CodeBlock.of("b.id(id).build()")));
        }
        builder.addMethod(method.build());
    }

    private ParameterSpec idParameter() {

        return ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build();
    }

    // Only a save or a replacement writes a reference; an adapter whose writes are deletes alone
    // would carry a resolver nothing calls.
    private boolean resolvesReferences() {

        final CrudOperationSet ops = metadata.persistenceOperations();
        return mode != Mode.READ
            && references.applies()
            && (ops.hasSave() || ops.hasPatchById() || ops.hasUpdateById());
    }

    private boolean writesConditionally() {

        return mode.emitsWrite() && CompareAndSetSurface.persistsConditionally(metadata);
    }

    /**
     * Selects which slice of the persistence surface a generated output
     * port carries, and which repository it delegates to.
     *
     * <p>
     * {@link #UNIFIED} is the default single output port over the single
     * {@code {Entity}Repository}. {@link #READ} and {@link #WRITE} are the
     * CQRS split: {@code READ} exposes only the query delegations over
     * {@code {Entity}ReadRepository} and {@code WRITE} only the command
     * delegations over {@code {Entity}WriteRepository}.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Mode {

        /** A single output port over the unified repository. */
        UNIFIED("OutputPort", "PersistenceAdapter", "Repository"),

        /** The CQRS read output port over the read repository. */
        READ("ReadOutputPort", "ReadPersistenceAdapter", "ReadRepository"),

        /** The CQRS write output port over the write repository. */
        WRITE("WriteOutputPort", "WritePersistenceAdapter", "WriteRepository");

        /** The generated port-interface class name suffix for this mode. */
        private final String portSuffixValue;

        /** The generated adapter (impl) class name suffix for this mode. */
        private final String adapterSuffixValue;

        /** The repository class name suffix this mode delegates to. */
        private final String repoSuffixValue;

        Mode(final String portSuffixValue, final String adapterSuffixValue, final String repoSuffixValue) {

            this.portSuffixValue = portSuffixValue;
            this.adapterSuffixValue = adapterSuffixValue;
            this.repoSuffixValue = repoSuffixValue;
        }

        /**
         * Returns the generated port-interface class name suffix.
         *
         * @return the port-interface suffix (e.g. {@code "ReadOutputPort"}).
         */
        String portSuffix() {

            return portSuffixValue;
        }

        /**
         * Returns the generated adapter (impl) class name suffix.
         *
         * @return the adapter suffix (e.g. {@code "ReadPersistenceAdapter"}).
         */
        String adapterSuffix() {

            return adapterSuffixValue;
        }

        /**
         * Returns the repository class name suffix this mode delegates to.
         *
         * @return the repository suffix (e.g. {@code "ReadRepository"}).
         */
        String repoSuffix() {

            return repoSuffixValue;
        }

        /**
         * Returns whether this mode carries the query (read) delegations.
         *
         * @return {@code true} for {@link #UNIFIED} and {@link #READ}.
         */
        boolean emitsRead() {

            return this != WRITE;
        }

        /**
         * Returns whether this mode carries the command (write) delegations.
         *
         * @return {@code true} for {@link #UNIFIED} and {@link #WRITE}.
         */
        boolean emitsWrite() {

            return this != READ;
        }
    }
}
