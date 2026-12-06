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

import java.util.LinkedHashSet;
import java.util.Set;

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

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.caching.ServiceCacheDependencies;
import dev.daymor.ultimanexus.jvm.processor.java.spring.caching.ServiceCacheWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.ServiceEventWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.observation.ServiceObservedWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect.ServiceSideEffectWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ServiceStateMachineWeave;

/**
 * Generates a Spring {@code @Service} class from entity metadata.
 *
 * <p>
 * The generated class implements the appropriate Ultima Nexus
 * service interfaces and provides {@code getOutputPort*()} and
 * {@code getModelClass()} accessor methods that delegate to the
 * injected output port.
 * </p>
 *
 * {@snippet :
 *
 * ServiceClassGenerator gen = new ServiceClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CyclomaticComplexity"
})
public final class ServiceClassGenerator {

    /**
     * The suffix for the generated service class name.
     */
    private static final String SUFFIX = "Service";

    /**
     * The suffix for custom base type implementations.
     */
    private static final String IMPL_SUFFIX = "Impl";

    /** JavaPoet format for an enum-constant reference. */
    private static final String ENUM_CONSTANT_FORMAT = "$T.$L";

    /** The suffix for the CQRS read output-port class name and field. */
    private static final String READ_OUTPUT_PORT_SUFFIX = "ReadOutputPort";

    /** The suffix for the CQRS write output-port class name and field. */
    private static final String WRITE_OUTPUT_PORT_SUFFIX = "WriteOutputPort";

    /** The suffix for the per-entity {@code PatchApplier} dependency (when {@code PATCH_ALL} is enabled). */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /** Field / parameter name of the injected {@code BulkTransactionExecutor} (when an envelope bulk op is enabled). */
    private static final String BULK_EXECUTOR_FIELD = "bulkTransactionExecutor";

    /** Constructor-body assignment template. */
    private static final String ASSIGN_TEMPLATE = "this.$N = $N";

    /** Accessor-body field-return template. */
    private static final String RETURN_FIELD_TEMPLATE = "return $N";

    /**
     * The entity metadata.
     */
    private final EntityMetadata metadata;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /**
     * Whether filtering is enabled for the entity (so the service
     * implements {@code ServiceFindAllFiltered} instead of
     * {@code ServiceFindAll}).
     */
    private final boolean filterEnabled;

    /**
     * Whether the count surface is enabled. When {@code true}, the
     * service implements {@code ServiceCountFiltered} and exposes
     * {@code getOutputPortCountFiltered()}. The chain is uniformly
     * filter-aware: entities with count enabled but no
     * {@code @Queryable(filterable = true)} still bind an empty
     * typed filter record.
     */
    private final boolean countEnabled;

    /**
     * Whether the aggregate surface is enabled. When {@code true},
     * the service implements {@code ServiceAggregateFiltered} and
     * exposes {@code getOutputPortAggregateFiltered()}.
     */
    private final boolean aggregateEnabled;

    /**
     * The resolved bulk configuration. Drives the predicate-driven
     * filtered-write service contracts ({@code ServiceUpdateFiltered},
     * {@code ServicePatchFiltered}, {@code ServiceDeleteFiltered})
     * and their {@code getOutputPort*Filtered()} accessors.
     */
    private final BulkConfig bulkConfig;

    /**
     * Whether the persistence stack is split into a CQRS read model
     * and write model. When {@code true}, the service injects two
     * output ports — {@code {Entity}ReadOutputPort} for the query
     * accessors and {@code {Entity}WriteOutputPort} for the command
     * accessors — instead of a single unified output port.
     */
    private final boolean cqrs;

    /**
     * Creates a new service class generator with filtering and
     * count disabled.
     *
     * {@snippet :
     *
     * ServiceClassGenerator gen = new ServiceClassGenerator(metadata, "proc.Name");
     * }
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public ServiceClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new service class generator with filtering
     * selection but no count surface.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param filterEnabled whether the entity supports filtering
     */
    public ServiceClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled) {

        this(metadata, processorName, filterEnabled, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new service class generator without a bulk surface.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     */
    public ServiceClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled) {

        this(metadata, processorName, filterEnabled, countEnabled, aggregateEnabled, BulkConfig.disabled());
    }

    /**
     * Creates a new service class generator.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     * @param bulkConfig       the resolved bulk configuration
     */
    public ServiceClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        this(metadata, processorName, filterEnabled, countEnabled, aggregateEnabled, bulkConfig, false);
    }

    /**
     * Creates a new service class generator, optionally splitting the
     * injected persistence into a CQRS read model and write model.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is enabled
     * @param bulkConfig       the resolved bulk configuration
     * @param cqrs             whether to inject split read and write
     *                         output ports instead of a single port
     */
    public ServiceClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig, final boolean cqrs) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.countEnabled = countEnabled;
        this.aggregateEnabled = aggregateEnabled;
        this.bulkConfig = bulkConfig;
        this.cqrs = cqrs;
    }

    /**
     * Generates the service class as a {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final CrudOperationSet ops = metadata.operations();
        final String outPortField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(metadata));
        final PortFields portFields = portFields(outPortField);

        final String generatedName;

        if (metadata.hasBaseType()) {

            generatedName = metadata.entitySimpleName() + SUFFIX + IMPL_SUFFIX;
        } else {

            generatedName = metadata.entitySimpleName() + SUFFIX;
        }

        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build());

        addObservedAnnotation(builder);
        addLoggedAnnotation(builder);

        if (metadata.hasBaseType()) {

            if (metadata.baseTypeIsInterface()) {

                builder.addSuperinterface(metadata.baseType());
            } else {

                builder.superclass(metadata.baseType());
            }
        }

        addSuperInterfaces(builder, ops);

        final MethodSpec.Builder constructorBuilder = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        addPortDependencies(builder, constructorBuilder, portFields);

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            addPatchApplierDependency(builder, constructorBuilder);
        }

        if (hasEnvelopeBulkOperation()) {

            addBulkTransactionExecutorDependency(builder, constructorBuilder);
        }

        addWeaveDependencies(builder, constructorBuilder);

        if (ops.hasSave()
            || ops.hasUpdateById()
            || ops.hasPatchById()
            || ops.hasDeleteById()
            || hasEnvelopeBulkOperation()) {

            GuardWiring.blockingWrites(metadata.boxedIdType(), DomainTypes.domainOf(metadata))
                .addTo(builder, constructorBuilder);
        }

        CustomDependencySupport.addCustomDependencies(builder, constructorBuilder, metadata, portFields.write());
        builder.addMethod(constructorBuilder.build());

        addAccessorMethods(builder, ops, portFields);
        ServiceStateMachineWeave.addHooks(builder, metadata, DomainTypes.domainOf(metadata), bulkConfig);
        applyServiceWeaves(builder, ops);

        builder.addMethod(MethodSpec.methodBuilder("getModelClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), DomainTypes.domainOf(metadata)))
            .addStatement("return $T.class", DomainTypes.domainOf(metadata))
            .build());

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addWeaveDependencies(final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder) {

        ServiceCacheDependencies.add(builder, constructorBuilder, metadata, bulkConfig);

        if (ServiceEventWeave.willNeedPublisher(metadata)) {

            builder.addField(
                FieldSpec
                    .builder(SpringEventClassNames.EVENT_PUBLISHER_PORT, ServiceEventWeave.EVENT_PUBLISHER_FIELD,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructorBuilder
                .addParameter(ParameterSpec
                    .builder(SpringEventClassNames.EVENT_PUBLISHER_PORT, ServiceEventWeave.EVENT_PUBLISHER_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement(ASSIGN_TEMPLATE, ServiceEventWeave.EVENT_PUBLISHER_FIELD,
                    ServiceEventWeave.EVENT_PUBLISHER_FIELD);
        }
        ServiceSideEffectWeave.addSideEffectDependencies(builder, constructorBuilder, metadata);
    }

    private void applyServiceWeaves(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        final ServiceCacheWeave.ReadSurfaceFlags cacheSurfaces
            = new ServiceCacheWeave.ReadSurfaceFlags(filterEnabled, countEnabled);
        final Set<String> writeOverridden = new LinkedHashSet<>();

        if (ServiceSideEffectWeave.isPresent(metadata)) {

            writeOverridden.addAll(ServiceSideEffectWeave.weave(builder, metadata,
                method -> ServiceCacheWeave.writeCacheAnnotation(metadata, ops, cacheSurfaces, method)));
        } else {

            final ServiceEventWeave eventWeave = new ServiceEventWeave();
            eventWeave.addEventOverrides(builder, metadata,
                method -> ServiceCacheWeave.writeCacheAnnotation(metadata, ops, cacheSurfaces, method));
            writeOverridden.addAll(eventWeave.overriddenMethods());
        }
        final ServiceCacheWeave cacheWeave = new ServiceCacheWeave();
        cacheWeave.addCacheOverridesIfNeeded(builder, metadata, ops, bulkConfig, cacheSurfaces, writeOverridden);
        writeOverridden.addAll(cacheWeave.overriddenMethods());
        ServiceObservedWeave.addObservedOverridesIfNeeded(builder, metadata, ops,
            new ServiceObservedWeave.ReadSurfaceFlags(filterEnabled, countEnabled, aggregateEnabled), bulkConfig,
            writeOverridden);
    }

    private void addObservedAnnotation(final TypeSpec.Builder builder) {

        final ObservedConfig observed = metadata.dtoContext().observedConfig();

        if (!observed.enabled()) {

            return;
        }
        final String prefix;

        if (observed.spanName().isBlank()) {

            prefix = NamingConventions.decapitalize(metadata.entitySimpleName());
        } else {

            prefix = observed.spanName();
        }
        builder.addAnnotation(
            AnnotationSpec.builder(ProcessorClassNames.MICROMETER_OBSERVED).addMember("name", "$S", prefix).build());
    }

    private void addLoggedAnnotation(final TypeSpec.Builder builder) {

        final LoggedConfig logged = metadata.dtoContext().loggedConfig();

        if (!logged.enabled()) {

            return;
        }
        final AnnotationSpec.Builder spec = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_LOGGED);

        if (logged.levelSet()) {

            spec.addMember("level", ENUM_CONSTANT_FORMAT, ProcessorClassNames.FRAMEWORK_LOG_LEVEL,
                logged.level().name());
        }

        if (logged.argumentsSet()) {

            spec.addMember("arguments", "$L", logged.arguments());
        }

        if (logged.entrySet()) {

            spec.addMember("entry", "$L", logged.entry());
        }

        if (logged.exitSet()) {

            spec.addMember("exit", "$L", logged.exit());
        }

        if (logged.operationsSet()) {

            spec.addMember("operations", "{$L}", operationsBlock(logged));
        }
        builder.addAnnotation(spec.build());
    }

    private static CodeBlock operationsBlock(final LoggedConfig logged) {

        final CodeBlock.Builder block = CodeBlock.builder();
        boolean first = true;

        for (final String method: logged.operations()) {

            if (!first) {

                block.add(", ");
            }
            first = false;
            block.add(ENUM_CONSTANT_FORMAT, ProcessorClassNames.FRAMEWORK_LOGGED_OPERATION, toEnumConstant(method));
        }
        return block.build();
    }

    private static String toEnumConstant(final String method) {

        return switch (method) {

            case "save" -> "SAVE";
            case "findById" -> "FIND_BY_ID";
            case "findAll" -> "FIND_ALL";
            case "count" -> "COUNT";
            case "aggregate" -> "AGGREGATE";
            case "existsById" -> "EXISTS_BY_ID";
            case "updateById" -> "UPDATE_BY_ID";
            case "applyPatchById" -> "PATCH_BY_ID";
            case "deleteById" -> "DELETE_BY_ID";
            case "saveAll" -> "SAVE_ALL";
            case "updateAll" -> "UPDATE_ALL";
            case "patchAll" -> "PATCH_ALL";
            case "deleteAllById" -> "DELETE_ALL_BY_ID";
            case "updateAllFiltered" -> "UPDATE_FILTERED";
            case "patchAllFiltered" -> "PATCH_FILTERED";
            case "deleteAllFiltered" -> "DELETE_FILTERED";
            default -> method;
        };
    }

    private void addSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        addReadByIdSuperInterfaces(builder, ops);
        addWriteSuperInterfaces(builder, ops);

        if (ops.hasFindAll()) {

            addFindAllSuperInterface(builder);
        }

        if (countEnabled) {

            addCountSuperInterface(builder);
        }

        if (aggregateEnabled) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.SERVICE_AGGREGATE_FILTERED, metadata.boxedIdType()));
        }
        addEnvelopeBulkSuperInterfaces(builder);
        addFilteredWriteSuperInterfaces(builder);
    }

    private void addEnvelopeBulkSuperInterfaces(final TypeSpec.Builder builder) {

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_SAVE_ALL),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_UPDATE_ALL),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_PATCH_ALL),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_DELETE_ALL_BY_ID),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
    }

    // An owned entity implements the owner-deciding peer of every write service that has one.
    private ClassName ownedPeer(final ClassName plain) {

        return OwnedRowClassNames.serviceOf(metadata, plain);
    }

    private void addFilteredWriteSuperInterfaces(final TypeSpec.Builder builder) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.SERVICE_UPDATE_FILTERED,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.SERVICE_PATCH_FILTERED,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.SERVICE_DELETE_FILTERED, metadata.boxedIdType()));
        }
    }

    private void addReadByIdSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.hasFindById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.SERVICE_FIND_BY_ID,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (metadata.hasBusinessKey()) {

            builder.addSuperinterface(ParameterizedTypeName.get(BusinessKeyClassNames.SERVICE_FIND_BY_BUSINESS_KEY,
                metadata.businessKey().keyType(), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasExistsById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.SERVICE_EXISTS_BY_ID, metadata.boxedIdType()));
        }
    }

    private void addWriteSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.hasSave()) {

            // The owned create decides the owner. Narrowing reads alone left this endpoint able to
            // store a row under any owner the body named, or under none -- the shared row every
            // permitted reader sees.
            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_SAVE),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        // A replacement and a patch store a whole row, so an owned entity decides their owner as on a create.
        if (ops.hasUpdateById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_UPDATE_BY_ID),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasPatchById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_PATCH_BY_ID),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (CompareAndSetSurface.offeredBy(metadata)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ownedPeer(SpringClassNames.SERVICE_UPDATE_BY_ID_IF),
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
        ServiceOwnedWritesWeave.addTo(builder, metadata, ops, bulkConfig);

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.SERVICE_DELETE_BY_ID,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.SERVICE_RESTORE_BY_ID,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
            builder.addSuperinterface(ParameterizedTypeName.get(SpringSoftDeleteClassNames.SERVICE_FIND_ALL_DELETED,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
    }

    private void addFindAllSuperInterface(final TypeSpec.Builder builder) {

        final ClassName findAllSuper;

        if (filterEnabled) {

            findAllSuper = SpringClassNames.SERVICE_FIND_ALL_FILTERED;
        } else {

            findAllSuper = SpringClassNames.SERVICE_FIND_ALL;
        }
        builder.addSuperinterface(
            ParameterizedTypeName.get(findAllSuper, metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
    }

    private void addCountSuperInterface(final TypeSpec.Builder builder) {

        builder.addSuperinterface(
            ParameterizedTypeName.get(SpringClassNames.SERVICE_COUNT_FILTERED, metadata.boxedIdType()));
    }

    /**
     * Returns the output-port field names for the generated service.
     * In the unified stack both names are {@code unifiedField}; in the
     * CQRS split the read accessors bind {@code {entity}ReadOutputPort}
     * and the write accessors {@code {entity}WriteOutputPort}.
     *
     * @param  unifiedField the single unified output-port field name.
     * @return              the resolved read and write field names.
     */
    private PortFields portFields(final String unifiedField) {

        if (!cqrs) {

            return new PortFields(unifiedField, unifiedField);
        }
        final String base = NamingConventions.decapitalize(metadata.entitySimpleName());
        return new PortFields(base + READ_OUTPUT_PORT_SUFFIX, base + WRITE_OUTPUT_PORT_SUFFIX);
    }

    /**
     * Declares the injected output-port field(s) and adds the matching
     * constructor parameter(s): a single unified port, or the split
     * read and write ports in CQRS mode.
     *
     * @param builder            the service type builder.
     * @param constructorBuilder the service constructor builder.
     * @param portFields         the resolved port field names.
     */
    private void addPortDependencies(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder, final PortFields portFields) {

        if (cqrs) {

            final ClassName readType
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + READ_OUTPUT_PORT_SUFFIX);
            final ClassName writeType
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + WRITE_OUTPUT_PORT_SUFFIX);
            addPortField(builder, constructorBuilder, readType, portFields.read());
            addPortField(builder, constructorBuilder, writeType, portFields.write());
            return;
        }
        addPortField(builder, constructorBuilder,
            ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)), portFields.write());
    }

    private static void addPortField(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder, final ClassName portType,
        final String fieldName) {

        builder.addField(FieldSpec.builder(portType, fieldName, Modifier.PRIVATE, Modifier.FINAL).build());
        constructorBuilder.addParameter(ParameterSpec.builder(portType, fieldName).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_TEMPLATE, fieldName, fieldName);
    }

    @SuppressWarnings({
        "PMD.CyclomaticComplexity", "PMD.NPathComplexity", "PMD.CognitiveComplexity"
    })
    private
        void addAccessorMethods(final TypeSpec.Builder builder, final CrudOperationSet ops, final PortFields ports) {

        final boolean saveAll = bulkConfig.operations().contains(BulkOperation.SAVE_ALL);
        final boolean updateAll = bulkConfig.operations().contains(BulkOperation.UPDATE_ALL);
        final boolean patchAll = bulkConfig.operations().contains(BulkOperation.PATCH_ALL);
        final boolean deleteAllById = bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID);

        if (ops.hasSave() || ops.hasPatchById() || saveAll || patchAll) {

            builder.addMethod(buildOutputPortGetter("getOutputPortSave",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, DomainTypes.domainOf(metadata)),
                ports.write()));
        }

        if (ops.hasSave() && metadata.userSuppliedId()) {

            UserSuppliedIdServiceSupport.addStoreAssignsIdOverride(builder);
        }

        // An owned entity's bulk writes load every addressed row to decide it before the first write.
        final boolean loadsTargets = patchAll || ServiceOwnedWritesWeave.writesOwnedRowsInBulk(metadata, bulkConfig);

        if (ops.hasFindById() || ops.hasPatchById() || loadsTargets) {

            builder.addMethod(buildOutputPortGetter("getOutputPortFindById", ParameterizedTypeName
                .get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
                ports.read()));
        }

        if (metadata.hasBusinessKey()) {

            builder.addMethod(buildOutputPortGetter("getOutputPortFindByBusinessKey",
                ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY,
                    metadata.businessKey().keyType(), DomainTypes.domainOf(metadata)),
                ports.read()));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById() || deleteAllById) {

            builder.addMethod(buildOutputPortGetter("getOutputPortExistsById",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_EXISTS_BY_ID, metadata.boxedIdType()),
                ports.read()));
        }

        final boolean writesRows
            = ops.hasSave() || ops.hasUpdateById() || ops.hasPatchById() || saveAll || updateAll || patchAll;

        if (metadata.ownership().derived() && (writesRows || deleteAllById)) {

            builder.addMethod(buildOutputPortGetter("getOutputPortWritableParent",
                SpringClassNames.OUTPUT_PORT_WRITABLE_PARENT, ports.write()));
        }

        if (ops.hasDeleteById() || deleteAllById) {

            builder.addMethod(buildOutputPortGetter("getOutputPortDeleteById",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_BY_ID, metadata.boxedIdType()),
                ports.write()));
        }

        addRestoreGetters(builder, ops, ports.write());

        if (ops.hasUpdateById() || updateAll) {

            builder.addMethod(buildOutputPortGetter("getOutputPortUpdateById", ParameterizedTypeName
                .get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
                ports.write()));
        }

        if (CompareAndSetSurface.offeredBy(metadata)) {

            builder.addMethod(buildOutputPortGetter("getOutputPortUpdateByIdIf",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID_IF, metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata)),
                ports.write()));
        }

        ServiceVersionSnapshotGetters.add(builder, metadata, ops, ports.read());

        if (ops.hasFindAll()) {

            addFindAllOutputPortGetter(builder, ports.read());
        }

        if (countEnabled) {

            addCountOutputPortGetter(builder, ports.read());
        }

        if (aggregateEnabled) {

            addAggregateOutputPortGetter(builder, ports.read());
        }
        addFilteredWriteOutputPortGetters(builder, ports.write());
        addEnvelopeBulkAccessors(builder, saveAll, updateAll, patchAll, deleteAllById);
    }

    private void addEnvelopeBulkAccessors(
        final TypeSpec.Builder builder, final boolean saveAll, final boolean updateAll, final boolean patchAll,
        final boolean deleteAllById) {

        if (!saveAll && !updateAll && !patchAll && !deleteAllById) {

            return;
        }

        if (patchAll) {

            builder.addMethod(buildOutputPortGetter("getPatchApplier",
                ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, DomainTypes.domainOf(metadata)),
                patchApplierField()));
        }
        builder.addMethod(MethodSpec.methodBuilder("getBulkTransactionExecutor")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringBulkClassNames.BULK_TRANSACTION_EXECUTOR)
            .addStatement(RETURN_FIELD_TEMPLATE, BULK_EXECUTOR_FIELD)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("defaultBulkStrategy")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringClassNames.BULK_STRATEGY)
            .addStatement("return $T.$L", SpringClassNames.BULK_STRATEGY, bulkConfig.defaultStrategy().name())
            .build());
    }

    private boolean hasEnvelopeBulkOperation() {

        return bulkConfig.operations().contains(BulkOperation.SAVE_ALL)
            || bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)
            || bulkConfig.operations().contains(BulkOperation.PATCH_ALL)
            || bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID);
    }

    private
        void addPatchApplierDependency(final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder) {

        final ParameterizedTypeName applierType
            = ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, DomainTypes.domainOf(metadata));
        final String applierField = patchApplierField();
        builder.addField(FieldSpec.builder(applierType, applierField, Modifier.PRIVATE, Modifier.FINAL).build());
        constructorBuilder
            .addParameter(ParameterSpec.builder(applierType, applierField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_TEMPLATE, applierField, applierField);
    }

    private static void addBulkTransactionExecutorDependency(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder) {

        builder.addField(
            FieldSpec
                .builder(SpringBulkClassNames.BULK_TRANSACTION_EXECUTOR, BULK_EXECUTOR_FIELD, Modifier.PRIVATE,
                    Modifier.FINAL)
                .build());
        constructorBuilder
            .addParameter(ParameterSpec.builder(SpringBulkClassNames.BULK_TRANSACTION_EXECUTOR, BULK_EXECUTOR_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN_TEMPLATE, BULK_EXECUTOR_FIELD, BULK_EXECUTOR_FIELD);
    }

    private String patchApplierField() {

        return NamingConventions.decapitalize(metadata.entitySimpleName()) + PATCH_APPLIER_SUFFIX;
    }

    private void addFilteredWriteOutputPortGetters(final TypeSpec.Builder builder, final String outPortField) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(buildOutputPortGetter("getOutputPortUpdateFiltered",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_FILTERED, metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata)),
                outPortField));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addMethod(buildOutputPortGetter("getOutputPortPatchFiltered",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_PATCH_FILTERED, metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata)),
                outPortField));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(buildOutputPortGetter("getOutputPortDeleteFiltered",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_FILTERED, metadata.boxedIdType()),
                outPortField));
        }
    }

    private void addAggregateOutputPortGetter(final TypeSpec.Builder builder, final String outPortField) {

        builder.addMethod(buildOutputPortGetter("getOutputPortAggregateFiltered",
            ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_AGGREGATE_FILTERED, metadata.boxedIdType()),
            outPortField));
    }

    private void addFindAllOutputPortGetter(final TypeSpec.Builder builder, final String outPortField) {

        if (filterEnabled) {

            builder.addMethod(buildOutputPortGetter("getOutputPortFindAllFiltered",
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED, metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata)),
                outPortField));
        } else {

            builder.addMethod(buildOutputPortGetter("getOutputPortFindAll", ParameterizedTypeName
                .get(SpringClassNames.OUTPUT_PORT_FIND_ALL, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
                outPortField));
        }
    }

    private void addCountOutputPortGetter(final TypeSpec.Builder builder, final String outPortField) {

        builder.addMethod(buildOutputPortGetter("getOutputPortCountFiltered",
            ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_COUNT_FILTERED, metadata.boxedIdType()),
            outPortField));
    }

    static
        MethodSpec buildOutputPortGetter(final String methodName, final TypeName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD_TEMPLATE, fieldName)
            .build();
    }

    private
        void addRestoreGetters(final TypeSpec.Builder builder, final CrudOperationSet ops, final String outPortField) {

        if (!ops.hasDeleteById() || !metadata.restorable()) {

            return;
        }
        builder.addMethod(buildOutputPortGetter("getOutputPortRestoreById",
            ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_RESTORE_BY_ID, metadata.boxedIdType()),
            outPortField));
        builder.addMethod(buildOutputPortGetter("getOutputPortFindAllDeleted",
            ParameterizedTypeName.get(SpringSoftDeleteClassNames.OUTPUT_PORT_FIND_ALL_DELETED, metadata.boxedIdType(),
                DomainTypes.domainOf(metadata)),
            outPortField));
        builder.addMethod(MethodSpec.methodBuilder("getOutputPortLoadVersionSnapshotForRestore")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, metadata.boxedIdType()))
            .addStatement("return $N::loadVersionSnapshotIncludingDeleted", outPortField)
            .build());
    }

    /**
     * The injected output-port field names the generated service
     * delegates to: a single field in the unified stack, or distinct
     * read and write fields in the CQRS split.
     *
     * @param  read  the field name carrying the query (read) accessors.
     * @param  write the field name carrying the command (write)
     *               accessors.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    private record PortFields(String read, String write) {}
}
