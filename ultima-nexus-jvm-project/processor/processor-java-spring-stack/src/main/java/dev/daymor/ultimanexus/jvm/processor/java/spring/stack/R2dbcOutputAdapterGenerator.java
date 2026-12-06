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
import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PortInterfaceEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the reactive {@code {Entity}PersistenceAdapter} {@code @Repository}
 * and its composed {@code {Entity}OutputPort} interface — a driven output
 * adapter that fulfils the entity's reactive output ports over Spring Data's
 * {@code R2dbcEntityTemplate}, proving the reactive persistence ports are no
 * more ORM-shaped than the blocking ones.
 *
 * <p>
 * Emitted when the entity's adapter plan carries the R2DBC output adapter
 * (see {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasR2dbcOutput()}).
 * R2DBC is a relational store, so the adapter keeps the full read-and-write
 * surface — but every method returns a
 * {@link java.util.concurrent.Flow.Publisher} rather than a blocking value,
 * fulfilling the {@code Reactive*} output ports instead of the blocking
 * ones.
 * </p>
 *
 * <p>
 * Each body builds a Reactor {@code Mono} / {@code Flux} over the template
 * and converts it to the vendor-neutral {@code Flow.Publisher} at the
 * boundary with {@code ReactorFlow.toFlow} — Reactor
 * stays confined to the generated adapter, never reaching the application's
 * reactive ports. The {@code save} inserts and {@code updateById} updates;
 * each writes a row's to-one foreign keys in the same statement as the row,
 * because the generated entity maps them as columns. Reads attach those
 * references with one query per reference for a whole page. The filtered
 * {@code findAll} and {@code count} surfaces delegate to the runtime
 * {@link R2dbcClassNames#R2DBC_QUERY_EXECUTOR}, and the grouped
 * {@code aggregate} surface to {@link R2dbcClassNames#R2DBC_AGGREGATE_EXECUTOR}.
 * An updatable entity also gets {@code updateByIdIf}, the compare-and-set
 * write, delegated to {@link R2dbcClassNames#R2DBC_CONDITIONAL_WRITER}.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> files = new R2dbcOutputAdapterGenerator(metadata, "proc.Name", true, true, false).generate();
 *
 * // Produces the AccountOutputPort interface plus:
 * // @Repository
 * // public final class AccountPersistenceAdapter implements AccountOutputPort {
 * //     public Flow.Publisher<AccountEntity> save(AccountEntity model) {
 * //         AccountEntity withId = model.getId() == null
 * //             ? model.toBuilder().id(UUID.randomUUID()).build() : model;
 * //         return ReactorFlow.toFlow(template.insert(withId));
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @see    R2dbcClassNames
 * @since  0.9.0
 */
// The adapter is composed from one emitter per concern (by-id bodies, reads, soft delete, ownership, references,
// writes, relationships, the business-key lookup); the coupling is the composition's, each concern being split out
// already.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
public final class R2dbcOutputAdapterGenerator {

    /** The injected {@code R2dbcEntityTemplate} field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The injected query-executor field name. */
    private static final String EXECUTOR_FIELD = "queryExecutor";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The parent id parameter name. */
    private static final String PARENT_ID_PARAM = "parentId";

    /** Returns a publisher as a flow. */
    private static final String RETURN_FLOW = "return $T.$N($L)";

    /** The filter parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The query parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The {@code findById} method name. */
    private static final String FIND_BY_ID = "findById";

    /** The {@code findAll} method name. */
    private static final String FIND_ALL = "findAll";

    /** The {@code count} method name. */
    private static final String COUNT = "count";

    /** The emitted field assignment, shared by the constructor's parameters. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The {@code publisherToFlowPublisher} adapter method name. */
    private static final String TO_FLOW = "toFlow";

    /** Entity metadata supplying names, id type, columns, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether the filtered find surface is enabled. */
    private final boolean filterEnabled;

    /** Whether the count surface is enabled. */
    private final boolean countEnabled;

    /** Whether the grouped aggregate surface is enabled. */
    private final boolean aggregateEnabled;

    /** Emits the row-ownership narrowing every read applies. */
    private final R2dbcOwnershipEmitter ownership;

    /** Emits the soft delete, the restore and the visibility restriction of a soft-deleting entity. */
    private final R2dbcSoftDeleteEmitter trash;

    /** Emits the bodies of the lookups and the delete that address one row by its identifier. */
    private final R2dbcByIdBodies byId;

    /** Emits the grouped aggregate surface, when enabled. */
    private final R2dbcAggregateEmitter aggregate;

    /** Emits the batched loading of every to-one reference a read returns. */
    private final R2dbcReferenceLoaders references;

    /** Emits the lookup by business key. */
    private final R2dbcBusinessKeyEmitter businessKey;

    /** Checks that a reference to an owned entity names a row the caller may read. */
    private final R2dbcReferenceScope readScope;

    /**
     * Emits the bodies of the create and the replacement, and the audit stamping they share with the conditional
     * writes.
     */
    private final R2dbcWriteBodies writes;

    /** Emits the compare-and-set write an updatable entity offers. */
    private final R2dbcConditionalWriteEmitter conditional;

    /** The relationships a filter path may start at, resolved by looking the related rows up. */
    private final RelationalRelationships relationships;

    /** Emits the confinement of the adapter's statements to the request's tenant. */
    private final R2dbcTenantScope tenancy;

    /**
     * Creates a generator for the entity's reactive R2DBC output adapter.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to
     *                         {@code @Generated}.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateSurface whether the grouped aggregate surface is
     *                         enabled.
     */
    public R2dbcOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean filterFindAll,
        final boolean countSurface, final boolean aggregateSurface) {

        this(entityMetadata, processor, filterFindAll, countSurface, aggregateSurface, RelationalRelationships.none());
    }

    /**
     * Creates a generator for the entity's reactive R2DBC output adapter whose filter paths may start at
     * relationships.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to {@code @Generated}.
     * @param filterFindAll    whether the filtered find surface is enabled.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateSurface whether the grouped aggregate surface is enabled.
     * @param related          the relationships a filter path may start at.
     */
    R2dbcOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean filterFindAll,
        final boolean countSurface, final boolean aggregateSurface, final RelationalRelationships related) {

        this.relationships = related;
        this.metadata = entityMetadata;
        this.processorName = processor;
        this.filterEnabled = filterFindAll;
        this.aggregateEnabled = aggregateSurface;
        this.ownership = new R2dbcOwnershipEmitter(entityMetadata);
        this.trash = new R2dbcSoftDeleteEmitter(entityMetadata, ownership);
        this.aggregate = new R2dbcAggregateEmitter(ownership);
        this.readScope = new R2dbcReferenceScope(entityMetadata);
        this.writes = new R2dbcWriteBodies(entityMetadata, ownership, readScope, trash,
            new R2dbcAuditStampEmitter(entityMetadata), TEMPLATE_FIELD);
        this.conditional
            = new R2dbcConditionalWriteEmitter(ownership, readScope, writes.auditStamp(), writes.collections());
        this.references = new R2dbcReferenceLoaders(entityMetadata, TEMPLATE_FIELD);
        this.byId = new R2dbcByIdBodies(ownership, trash, references, TEMPLATE_FIELD);
        this.businessKey = new R2dbcBusinessKeyEmitter(entityMetadata, ownership, trash, references, TEMPLATE_FIELD);
        this.countEnabled = countSurface;
        this.tenancy = new R2dbcTenantScope(entityMetadata);
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} reactive R2DBC
     * {@code @Repository} as a pair of {@link JavaFile}s, in that order.
     *
     * @return the generated port interface and adapter, in that order.
     */
    public List<JavaFile> generate() {

        CrudOperationSet ops = metadata.persistenceOperations();

        if (ownership.applies()) {

            ops = ops.withOwnedWritePort();
        }
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();

        final List<TypeName> superInterfaces = portSuperInterfaces(ops, entityType, idType);

        final JavaFile portInterface = PortInterfaceEmitter.emit(metadata.packageName(),
            DomainTypes.writeOutputPortSimpleName(metadata), superInterfaces, processorName);

        // Non-final: as a @Repository, Spring's persistence-exception-translation
        // post-processor proxies this bean by subclassing (CGLIB), which a final
        // class forbids. The persistence-behavior wrap still uses the composed
        // interface, so the port stays interface-injected either way.
        final TypeSpec.Builder builder = TypeSpec.classBuilder(DomainTypes.persistenceAdapterSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REPOSITORY)
            .addAnnotation(R2dbcAdapterParts.generated(processorName))
            .addSuperinterface(ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)))
            .addField(R2dbcAdapterParts.template(TEMPLATE_FIELD))
            .addField(R2dbcAdapterParts.executor(EXECUTOR_FIELD, entityType));

        if (ownership.applies() && !ownership.derived()) {

            builder.addField(ownership.field());
        }
        readScope.addFields(builder);

        trash.addField(builder);
        writes.addAuditField(builder);

        if (ownership.derived()) {

            builder.addField(ownership.reachField());
        }

        if (aggregateEnabled) {

            builder.addField(aggregate.field());
        }

        if (ops.hasUpdateById()) {

            builder.addField(conditional.field());
        }
        builder.addMethod(constructor(builder, entityType, ops));

        addMethods(builder, ops, entityType, idType);

        if (ownership.derived()) {

            builder.addMethod(parentWritableMethod());
        }

        if (aggregateEnabled) {

            builder.addMethod(aggregate.method());
        }
        references.addTo(builder);
        readScope.addTo(builder, entityType);
        writes.collections().addMethodTo(builder);

        final JavaFile adapter = JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
        return List.of(portInterface, adapter);
    }

    // The update loads the stored row to test a conditional request against it, so it needs the read port as well.
    private static boolean readsStoredRow(final CrudOperationSet ops) {

        return ops.hasFindById() || ops.hasPatchById() || ops.hasUpdateById();
    }

    private List<TypeName> portSuperInterfaces(
        final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        final List<TypeName> superInterfaces = new ArrayList<>();

        if (ops.hasSave() || ops.hasPatchById()) {

            superInterfaces.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_SAVE, entityType));
        }

        // An owned entity fulfils the scope-taking ports instead: the caller passes the rows it may
        // reach as an argument, because nothing the adapter could read at query time still knows who
        // asked. The unowned ports stay exactly as they were.
        if (readsStoredRow(ops)) {

            superInterfaces
                .add(ParameterizedTypeName.get(ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID_OWNED,
                    R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID), idType, entityType));
        }

        superInterfaces.addAll(businessKey.ports(entityType));
        superInterfaces.addAll(ownership.writePorts(ops, entityType, idType));
        superInterfaces.addAll(trash.ports(ops, idType));

        if (ownership.derived()) {

            superInterfaces.add(R2dbcClassNames.REACTIVE_OUTPUT_PORT_WRITABLE_PARENT);
        }

        if (ops.hasFindAll()) {

            superInterfaces.add(ParameterizedTypeName.get(findAllSuperInterface(), idType, entityType));
        }

        if (countEnabled) {

            superInterfaces
                .add(ParameterizedTypeName.get(ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_COUNT_OWNED,
                    R2dbcClassNames.REACTIVE_OUTPUT_PORT_COUNT_FILTERED), idType));
        }

        if (aggregateEnabled) {

            superInterfaces.add(aggregate.port(idType));
        }
        return superInterfaces;
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private void addMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            builder.addMethod(saveMethod(entityType));
        }

        if (readsStoredRow(ops)) {

            builder.addMethod(findByIdMethod(entityType, idType));
        }

        builder.addMethods(businessKey.methods(entityType));

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            builder.addMethod(existsByIdMethod(entityType, idType));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(updateByIdMethod(entityType, idType))
                .addMethod(conditional.method(idType))
                .addMethod(conditional.fieldsMethod(idType));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(deleteByIdMethod(entityType, idType));
        }

        if (trash.restorable(ops)) {

            builder.addMethod(trash.restoreMethod(entityType, idType))
                .addMethod(trash.findAllDeletedMethod(entityType, references.ofPage()));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(findAllMethod(entityType));
        }

        if (countEnabled) {

            addCountMethods(builder);
        }
    }

    // The scope is the same value every narrowed read takes: a child's scope is its parent's, so the parent is
    // asked for within it, and only the part of it the caller may change decides.
    private MethodSpec parentWritableMethod() {

        return MethodSpec.methodBuilder("parentWritable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Boolean.class)))
            .addParameter(ownership.scopeParameter())
            .addParameter(ParameterSpec.builder(Object.class, PARENT_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.$N($N.writable($N, $N))", ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                R2dbcOwnershipEmitter.REACH_FIELD, R2dbcOwnershipEmitter.SCOPE_PARAM, PARENT_ID_PARAM)
            .build();
    }

    private MethodSpec saveMethod(final ClassName entityType) {

        return MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(entityType))
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(writes.saveBody(entityType))
            .build();
    }

    // The scope leads the signature on every narrowed method, matching the owned ports: it is what
    // the lookup is narrowed by, so it reads before what is being looked up.
    private MethodSpec.Builder narrowed(final String name) {

        final MethodSpec.Builder builder
            = MethodSpec.methodBuilder(name).addAnnotation(Override.class).addModifiers(Modifier.PUBLIC);

        if (ownership.applies()) {

            builder.addParameter(ownership.scopeParameter());
        }

        return builder;
    }

    private MethodSpec findByIdMethod(final ClassName entityType, final TypeName idType) {

        return narrowed(FIND_BY_ID).returns(flowOf(entityType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(byId.findBody(entityType))
            .build();
    }

    private MethodSpec existsByIdMethod(final ClassName entityType, final TypeName idType) {

        return narrowed("existsById").returns(flowOf(ClassName.get(Boolean.class)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(byId.existsBody(entityType))
            .build();
    }

    private MethodSpec updateByIdMethod(final ClassName entityType, final TypeName idType) {

        return narrowed("updateById").returns(flowOf(entityType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(writes.updateBody(entityType))
            .build();
    }

    private MethodSpec deleteByIdMethod(final ClassName entityType, final TypeName idType) {

        return narrowed("deleteById").returns(flowOf(ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(byId.deleteBody(entityType))
            .build();
    }

    private MethodSpec findAllMethod(final ClassName entityType) {

        final ParameterizedTypeName queryOfEntity
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType);

        if (filterEnabled || ownership.applies()) {

            return narrowed(FIND_ALL).returns(flowOf(entityType))
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(queryOfEntity, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
                .addCode(findAllBody(true))
                .build();
        }
        return narrowed(FIND_ALL).returns(flowOf(entityType))
            .addParameter(ParameterSpec.builder(queryOfEntity, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(findAllBody(false))
            .build();
    }

    private void addCountMethods(final TypeSpec.Builder builder) {

        builder.addMethod(narrowed(COUNT).returns(flowOf(ClassName.get(Long.class))).addCode(countBody(false)).build());
        builder.addMethod(narrowed(COUNT).returns(flowOf(ClassName.get(Long.class)))
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addCode(countBody(true))
            .build());
    }

    private CodeBlock findAllBody(final boolean filtered) {

        if (!ownership.applies() && filtered) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.findAll($N, $N)$L)", ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                    EXECUTOR_FIELD, FILTER_PARAM, QUERY_PARAM, references.ofPage())
                .build();
        }

        if (!ownership.applies()) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.findAll($N)$L)", ReactorClassNames.REACTOR_FLOW, TO_FLOW, EXECUTOR_FIELD,
                    QUERY_PARAM, references.ofPage())
                .build();
        }
        final CodeBlock criteria = ownership.criteriaFor(filtered, FILTER_PARAM);

        // Composed synchronously from the scope the caller handed in, not resolved here: the subscriber
        // is the database client's own pipeline, which carries neither the request's Reactor context nor
        // any thread-local, so anything resolved at this point comes back anonymous.
        final CodeBlock found
            = CodeBlock.of("$N.findAllMatching($L, $N)$L", EXECUTOR_FIELD, criteria, QUERY_PARAM, references.ofPage());

        return CodeBlock.builder()
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                ownership.reach(reachFilter(filtered), found, true))
            .build();
    }

    private CodeBlock countBody(final boolean filtered) {

        if (!ownership.applies() && filtered) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.count($N))", ReactorClassNames.REACTOR_FLOW, TO_FLOW, EXECUTOR_FIELD,
                    FILTER_PARAM)
                .build();
        }

        if (!ownership.applies()) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.count())", ReactorClassNames.REACTOR_FLOW, TO_FLOW, EXECUTOR_FIELD)
                .build();
        }
        final CodeBlock criteria = ownership.criteriaFor(filtered, FILTER_PARAM);

        // A total that counted rows the caller cannot read would disagree with the page it describes.
        final CodeBlock counted = CodeBlock.of("$N.countMatching($L)", EXECUTOR_FIELD, criteria);

        return CodeBlock.builder()
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                ownership.reach(reachFilter(filtered), counted, false))
            .build();
    }

    private static @Nullable String reachFilter(final boolean filtered) {

        if (filtered) {

            return FILTER_PARAM;
        }

        return null;
    }

    // The owned find-all port is filtered by definition: a narrowing is itself a filter, so there is
    // no unfiltered owned variant to choose between.
    private ClassName findAllSuperInterface() {

        if (ownership.applies()) {

            return R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_OWNED;
        }

        if (filterEnabled) {

            return R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_FILTERED;
        }
        return R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL;
    }

    private static ParameterizedTypeName flowOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }

    private MethodSpec constructor(
        final TypeSpec.Builder adapterBuilder, final ClassName entityType, final CrudOperationSet ops) {

        final MethodSpec.Builder builder
            = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec
                    .builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, tenancy.templateParameter(TEMPLATE_FIELD))
                    .addModifiers(Modifier.FINAL)
                    .build());

        // The first assignment: every initializer below reads the template field, which must be the confined one.
        tenancy.assignTemplate(builder, TEMPLATE_FIELD);

        if (ownership.applies() || readScope.applies()) {

            builder.addParameter(ownership.parameter());
        }

        if (ownership.applies() && !ownership.derived()) {

            builder.addStatement(ASSIGN_FIELD, R2dbcOwnershipEmitter.FIELD_NAME, R2dbcOwnershipEmitter.FIELD_NAME);
        }
        readScope.addConstructorParameters(builder, TEMPLATE_FIELD);

        final CodeBlock arguments = RelationalResolution.r2dbc(relationships, builder, trash.standing());
        builder.addStatement("this.$N = new $T<>($N, $T.class$L)", EXECUTOR_FIELD, R2dbcClassNames.R2DBC_QUERY_EXECUTOR,
            TEMPLATE_FIELD, entityType, arguments);

        trash.addInitializer(builder, TEMPLATE_FIELD);

        if (ownership.derived()) {

            builder.addStatement(ownership.reachInitializer(TEMPLATE_FIELD));
        }

        if (aggregateEnabled) {

            builder.addStatement(aggregate.initializer(TEMPLATE_FIELD, arguments));
        }

        if (ops.hasUpdateById()) {

            builder.addStatement(conditional.initializer(TEMPLATE_FIELD, trash.standing()));
        }
        writes.injectAuditor(builder);
        writes.collections().addMembers(adapterBuilder, builder);
        return builder.build();
    }
}
