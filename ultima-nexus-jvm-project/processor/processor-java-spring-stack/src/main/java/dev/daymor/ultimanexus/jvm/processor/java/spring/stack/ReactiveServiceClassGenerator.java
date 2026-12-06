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

import java.util.Set;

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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.GuardWiring;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ServiceStateMachineWeave;

/**
 * Generates the reactive {@code {Entity}Service} {@code @Service} — the
 * reactive application service that fulfils the entity's reactive input
 * ports by supplying the reactive output adapter through the
 * {@code getReactiveOutputPort*} accessors the reactive service interfaces
 * declare.
 *
 * <p>
 * Emitted in place of the blocking {@code {Entity}Service} when the entity's
 * adapter plan is reactive (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#isReactive()}).
 * The service constructor-injects the generated reactive
 * {@code {Entity}OutputPort} — which implements every {@code Reactive*}
 * output port — and every accessor returns it, so the {@code Reactive*}
 * service default methods delegate to it and return
 * {@link java.util.concurrent.Flow.Publisher} results with reactive
 * transaction demarcation.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveServiceClassGenerator(metadata, "proc.Name", true, false).generate();
 *
 * // Produces:
 * // @Service
 * // public class AccountService implements ReactiveServiceSave<UUID, AccountEntity>, ... {
 * //     public ReactiveOutputPortSave<AccountEntity> getReactiveOutputPortSave() { return outputPort; }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveStackClassNames
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
public final class ReactiveServiceClassGenerator {

    /** The injected reactive output-port field name. */
    private static final String OUTPUT_PORT_FIELD = "outputPort";

    /** The model parameter name on the generated owner accessors. */
    private static final String MODEL_PARAM = "model";

    /** The method naming the entity a refusal reports. */
    private static final String GET_MODEL_NAME = "getModelName";

    /** Returns a literal. */
    private static final String RETURN_LITERAL = "return $S";

    /** The owner parameter name on the generated owner replacement. */
    private static final String OWNER_PARAM = "owner";

    /** The injected reactive event-publisher field name. */
    private static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

    /** The injected seam that opens a transaction the write's own chain observes. */
    private static final String WRITE_TRANSACTION_FIELD = "writeTransaction";

    /** Returns a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The service interfaces whose writes open a transaction, and so need the seam. */
    private static final Set<ClassName> TRANSACTIONAL_WRITES = Set.of(ReactiveStackClassNames.REACTIVE_SERVICE_SAVE,
        ReactiveStackClassNames.REACTIVE_SERVICE_SAVE_OWNED, ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID,
        ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_BY_ID, ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID,
        ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID_OWNED,
        ReactiveStackClassNames.REACTIVE_SERVICE_WRITE_BY_ID_OWNED,
        ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF,
        ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF_OWNED);

    /** JavaPoet statement assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** Entity metadata supplying names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether the count surface is enabled. */
    private final boolean countEnabled;

    /** Whether the grouped aggregate surface is enabled. */
    private final boolean aggregateEnabled;

    /** The resolved {@code @Bulk} block; decides whether the bulk create mixin is implemented. */
    private final BulkConfig bulkConfig;

    /**
     * Creates a generator for the entity's reactive application service.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to
     *                         {@code @Generated}.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateSurface whether the grouped aggregate surface is
     *                         enabled.
     */
    public ReactiveServiceClassGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean countSurface,
        final boolean aggregateSurface) {

        this(entityMetadata, processor, countSurface, aggregateSurface, BulkConfig.disabled());
    }

    /**
     * Creates a generator that also implements the bulk create when {@code @Bulk} asks for it.
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to {@code @Generated}.
     * @param countSurface     whether the count surface is enabled.
     * @param aggregateSurface whether the grouped aggregate surface is enabled.
     * @param bulk             the resolved {@code @Bulk} block.
     */
    public ReactiveServiceClassGenerator(
        final EntityMetadata entityMetadata, final String processor, final boolean countSurface,
        final boolean aggregateSurface, final BulkConfig bulk) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.countEnabled = countSurface;
        this.aggregateEnabled = aggregateSurface;
        this.bulkConfig = bulk;
    }

    /**
     * Generates the reactive application-service class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final CrudOperationSet ops = metadata.operations();
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();
        final ClassName outputPortType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "OutputPort");
        final ReactiveServiceEventWeave eventWeave = new ReactiveServiceEventWeave(metadata);
        final boolean publishesEvents = eventWeave.needsPublisher();

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + "Service")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(generatedAnnotation())
            .addField(FieldSpec.builder(outputPortType, OUTPUT_PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());

        addSuperInterfaces(builder, ops, entityType, idType);

        // Decided from the interfaces actually implemented, so the seam follows whichever write surface the
        // entity exposes rather than a second copy of the rules that chose it.
        final boolean writes = builder.superinterfaces.stream()
            .map(ReactiveServiceClassGenerator::rawType)
            .anyMatch(TRANSACTIONAL_WRITES::contains);

        // First among the members, where a reader looks for it, although it is decided last.
        final GuardWiring guards = GuardWiring.reactiveWrites(idType, entityType);

        final ReactiveServiceOwnershipWeave ownership = new ReactiveServiceOwnershipWeave(metadata);

        builder.methodSpecs.addFirst(constructor(outputPortType, publishesEvents, writes, guards, ownership));

        if (ownership.applies()) {

            builder.addSuperinterface(ReactiveStackClassNames.REACTIVE_SERVICE_ACTING_SCOPE)
                .addField(ownership.field())
                .addField(ownership.policyField())
                .addMethods(ownership.mixinAccessors());
        }

        if (publishesEvents) {

            builder.addField(
                FieldSpec
                    .builder(ReactiveStackClassNames.REACTIVE_EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }

        if (writes) {

            builder.addField(
                FieldSpec
                    .builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
            builder.addMethod(MethodSpec.methodBuilder("getWriteTransaction")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ReactorClassNames.REACTIVE_WRITE_TRANSACTION)
                .addStatement(RETURN_FIELD, WRITE_TRANSACTION_FIELD)
                .build());
            guards.addMembers(builder);
        }
        eventWeave.addEventOverrides(builder);
        addAccessors(builder, ops, entityType, idType);
        new ReactiveServiceQueryWeave(metadata, OUTPUT_PORT_FIELD,
            new ReactiveServiceQueryWeave.Surfaces(countEnabled, aggregateEnabled)).addTo(builder);
        ServiceStateMachineWeave.addReactiveHooks(builder, metadata, entityType, OUTPUT_PORT_FIELD);
        ReactiveVersionHooks.addServiceHooks(builder, metadata);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addSuperInterfaces(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        if (ops.hasSave() || ops.hasPatchById()) {

            // The owned create decides the owner instead of accepting one. Narrowing reads alone left
            // the create endpoint able to store a row under any owner the body named, or under none --
            // which is the shared row every caller reads.
            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_SAVE_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_SAVE), idType, entityType));
        }

        if (ReactiveBulkSaveAll.offered(metadata, bulkConfig)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_SAVE_ALL_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_SAVE_ALL), idType, entityType));
        }
        ReactiveBulkOperations.addServiceSuperInterfaces(builder, metadata, bulkConfig, idType, entityType);

        if (ReactiveBulkOperations.anyOffered(metadata, bulkConfig)) {

            builder.addMethod(MethodSpec.methodBuilder("defaultBulkStrategy")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(SpringClassNames.BULK_STRATEGY)
                .addStatement("return $T.$L", SpringClassNames.BULK_STRATEGY, bulkConfig.defaultStrategy().name())
                .build());
        }

        // An owned entity implements the scope-taking service interfaces. The two shapes cannot be
        // mixed on one class: their accessors have the same name and differ only in return type, which
        // Java rejects -- and that is the right signal, because a service either narrows every path or
        // leaves a way round the narrowing.
        if (ops.hasFindById() || ops.hasPatchById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_BY_ID_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_FIND_BY_ID), idType, entityType));
        }

        ReactiveBusinessKeySurface.addToService(builder, metadata, ops, entityType);
        addWriteSuperInterfaces(builder, ops, entityType, idType);
        ReactiveRestoreSurface.addToService(builder, metadata);

        if (ops.hasPatchById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID), idType, entityType));
        }

        if (ops.hasFindAll()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_ALL_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_FIND_ALL_FILTERED), idType, entityType));
            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_ALL_PAGED, idType, entityType));
            ReactiveKeysetAccessorEmitter.append(builder, metadata);
        }
    }

    // The write surface separately from the read one: an owned entity takes ONE interface covering
    // update, delete and exists, because the three must narrow on the same scope, while an unowned
    // entity takes them individually. Splitting the two shapes keeps each readable.
    private void addWriteSuperInterfaces(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        final boolean anyByIdWrite
            = ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById();

        if (!anyByIdWrite) {

            return;
        }

        if (offersCompareAndSet(ops)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF), idType, entityType));
        }

        if (metadata.owned()) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_SERVICE_WRITE_BY_ID_OWNED, idType, entityType));

            return;
        }
        builder.addSuperinterface(
            ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_EXISTS_BY_ID, idType));

        if (ops.hasUpdateById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID, idType, entityType));
        }

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_BY_ID, idType, entityType));
        }
    }

    private void addAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        // The owned find-by-id interface declares no model class: only the by-id write and patch interfaces do.
        boolean declaresModelClass = ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById();

        if (metadata.owned()) {

            declaresModelClass |= ops.hasExistsById();
        } else {

            declaresModelClass |= ops.hasFindById();
        }

        if (declaresModelClass) {

            // The services signal NotFoundException for an id the store does not hold, and name the
            // entity in it.
            builder.addMethod(MethodSpec.methodBuilder("getModelClass")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(Class.class), entityType))
                .addStatement("return $T.class", entityType)
                .build());
        }

        if (ops.hasSave()) {

            builder.addMethod(accessor("getReactiveOutputPortSave",
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_SAVE, entityType)));
        }
        addOwnerAccessMethods(builder, entityType, ops);

        // An owned entity's adapter fulfils the scope-taking ports, so the accessors have to name
        // those types: the narrowed operations are overridden to pass the scope explicitly, and the
        // plain port types have no method accepting one.
        // The conditional update and delete load the stored row, which only the R2DBC port set offers: the messaging
        // and HTTP-client output adapters have no read port, so their services keep the interface's refusing default
        // (a typed 501 for a request that carries a precondition).
        if (ops.hasFindById() || ops.hasPatchById() || ReactiveVersionHooks.readsStoredRow(metadata)) {

            builder
                .addMethod(accessor(forOwnership("getReactiveOutputPortFindByIdOwned", "getReactiveOutputPortFindById"),
                    ParameterizedTypeName.get(forOwnership(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID_OWNED,
                        R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID), idType, entityType)));
        }

        addWriteAccessors(builder, ops, entityType, idType);

        if (ops.hasFindAll()) {

            builder.addMethod(
                accessor(forOwnership("getReactiveOutputPortFindAllOwned", "getReactiveOutputPortFindAllFiltered"),
                    ParameterizedTypeName.get(forOwnership(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_OWNED,
                        R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_FILTERED), idType, entityType)));
        }
    }

    // An owned entity takes ONE write accessor covering update, delete and exists, because the three
    // must narrow on the same scope; an unowned entity takes them individually. Separate from the read
    // accessors so neither shape has to be read through the other's conditions.
    private void addWriteAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        final boolean anyByIdWrite
            = ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById();

        if (!anyByIdWrite) {

            return;
        }

        if (offersCompareAndSet(ops)) {

            builder.addMethod(
                accessor(forOwnership("getReactiveOutputPortUpdateByIdIfOwned", "getReactiveOutputPortUpdateByIdIf"),
                    ParameterizedTypeName.get(forOwnership(R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF_OWNED,
                        R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF), idType, entityType)));
        }

        if (metadata.owned()) {

            builder.addMethod(accessor("getReactiveOutputPortWriteByIdOwned",
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_WRITE_BY_ID_OWNED, idType, entityType)));

            return;
        }
        builder.addMethod(accessor("getReactiveOutputPortExistsById",
            ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_EXISTS_BY_ID, idType)));

        if (ops.hasUpdateById() || ops.hasPatchById()) {

            builder.addMethod(accessor("getReactiveOutputPortUpdateById",
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID, idType, entityType)));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(accessor("getReactiveOutputPortDeleteById",
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_DELETE_BY_ID, idType)));
        }
    }

    // Only the R2DBC adapter can decide a condition in the statement that writes; the reactive HTTP and
    // messaging adapters have no row to compare against, so their entities offer no compare-and-set.
    private boolean offersCompareAndSet(final CrudOperationSet ops) {

        return ops.hasUpdateById() && metadata.adapterPlan().hasR2dbcOutput();
    }

    // One place choosing between an owned and an unowned counterpart. Written as a method rather than
    // a conditional at each of the ten sites because those conditionals all read the same field and
    // Checkstyle's ceiling on them named the right abstraction: the choice is one rule, not ten.
    private ClassName forOwnership(final ClassName ownedType, final ClassName plainType) {

        if (metadata.owned()) {

            return ownedType;
        }

        return plainType;
    }

    private String forOwnership(final String ownedName, final String plainName) {

        if (metadata.owned()) {

            return ownedName;
        }

        return plainName;
    }

    private static MethodSpec accessor(final String name, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, OUTPUT_PORT_FIELD)
            .build();
    }

    private static TypeName rawType(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterized.rawType;
        }
        return type;
    }

    private static MethodSpec constructor(
        final ClassName outputPortType, final boolean publishesEvents, final boolean writes, final GuardWiring guards,
        final ReactiveServiceOwnershipWeave ownership) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(outputPortType, OUTPUT_PORT_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, OUTPUT_PORT_FIELD, OUTPUT_PORT_FIELD);

        if (publishesEvents) {

            constructor
                .addParameter(
                    ParameterSpec.builder(ReactiveStackClassNames.REACTIVE_EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement(ASSIGN_FIELD, EVENT_PUBLISHER_FIELD, EVENT_PUBLISHER_FIELD);
        }

        if (writes) {

            constructor
                .addParameter(
                    ParameterSpec.builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addStatement(ASSIGN_FIELD, WRITE_TRANSACTION_FIELD, WRITE_TRANSACTION_FIELD);
            guards.addConstructorParameter(constructor);
        }

        if (ownership.applies()) {

            constructor.addParameter(ownership.parameter())
                .addParameter(ownership.registryParameter())
                .addStatement(ASSIGN_FIELD, ReactiveServiceOwnershipWeave.FIELD_NAME,
                    ReactiveServiceOwnershipWeave.FIELD_NAME)
                .addStatement(ownership.policyAssignment());
        }

        return constructor.build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember("value", "$S", processorName).build();
    }

    // The owner is read and re-stamped through the entity's own accessor and builder rather than
    // reflectively: the property name is known at generation time, so a wrong one is a compile error
    // in the generated source instead of a runtime failure on the first write. The bean getter is
    // right here because the reactive service works on the GENERATED entity, which is always a class;
    // the blocking peer works on the author's own type and has to ask whether it is a record.
    private void addOwnerAccessMethods(
        final TypeSpec.Builder builder, final ClassName entityType, final CrudOperationSet ops) {

        final boolean writesRows
            = ops.hasSave() || ops.hasPatchById() || ops.hasExistsById() || ops.hasUpdateById() || ops.hasDeleteById();

        if (!metadata.owned() || !writesRows) {

            return;
        }

        if (metadata.ownership().derived()) {

            addParentClaimMethods(builder, entityType);
            return;
        }
        builder.addSuperinterface(
            ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_OWNER_CLAIMS, entityType));
        final String property = metadata.ownership().ownerProperty();
        final String getter = "get" + Character.toUpperCase(property.charAt(0)) + property.substring(1);

        builder.addMethod(MethodSpec.methodBuilder("ownerOf")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Object.class)
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$N()", MODEL_PARAM, getter)
            .build());

        builder.addMethod(MethodSpec.methodBuilder("withOwner")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, OWNER_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.toBuilder().$N(($T) $N).build()", MODEL_PARAM, property, ownerType(), OWNER_PARAM)
            .build());

        builder.addMethod(MethodSpec.methodBuilder(GET_MODEL_NAME)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, metadata.entitySimpleName())
            .build());
    }

    // The row decides nothing about its own owner: it is writable when the parent it names is, and the
    // parent is asked of the store rather than taken from the body, which can name any parent at all.
    private void addParentClaimMethods(final TypeSpec.Builder builder, final ClassName entityType) {

        final String reference = metadata.ownership().through();
        final String getter = "get" + Character.toUpperCase(reference.charAt(0)) + reference.substring(1);
        final String parentName = metadata.ownerParentReference()
            .map(property -> property.relationship().targetAccess().entityName())
            .orElse("");

        builder.addSuperinterface(
            ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_PARENT_CLAIMS, entityType));
        builder.addMethod(MethodSpec.methodBuilder("parentIdOf")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Object.class)
            .addParameter(ParameterSpec.builder(entityType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final var parent = $N.$N()", MODEL_PARAM, getter)
            .addStatement("return parent == null ? null : parent.getId()")
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getParentName")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, parentName)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(GET_MODEL_NAME)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, metadata.entitySimpleName())
            .build());
        builder.addMethod(
            accessor("getReactiveOutputPortWritableParent", R2dbcClassNames.REACTIVE_OUTPUT_PORT_WRITABLE_PARENT));
    }

    // The scope carries the owner as an Object, because one resolver serves every owned entity and
    // their owner columns are not one type. The cast back is to the property's own declared type, so
    // a resolver returning something else fails here rather than being written to the column.
    private TypeName ownerType() {

        final String property = metadata.ownership().ownerProperty();

        for (final PropertyDescriptor descriptor: metadata.properties()) {

            if (descriptor.fieldName().equals(property)) {

                return descriptor.type();
            }
        }

        return ClassName.get(String.class);
    }
}
