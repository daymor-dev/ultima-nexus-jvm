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
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates a Spring {@code @Component} input adapter class from
 * entity metadata.
 *
 * <p>
 * The generated class implements the appropriate Ultima Nexus
 * input adapter interfaces with identity {@code Adaptable} chains.
 * The generated entity type is used as both the input and output
 * type — no DTO-to-entity mapping is needed.
 * </p>
 *
 * {@snippet :
 *
 * InputAdapterClassGenerator gen = new InputAdapterClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "checkstyle:MethodCount"
})
public final class InputAdapterClassGenerator {

    /**
     * The suffix for the generated input adapter class name.
     */
    private static final String SUFFIX = "InputAdapter";

    /**
     * The suffix for custom base type implementations.
     */
    private static final String IMPL_SUFFIX = "Impl";

    /**
     * The suffix for the service class name.
     */
    private static final String SERVICE_SUFFIX = "Service";

    /**
     * The suffix for the controller class name.
     */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /**
     * The JavaPoet identity return statement.
     */
    private static final String IDENTITY_RETURN = "return $T.identity()";

    /**
     * The suffix for the {@code PatchApplier} dependency injected
     * when the PATCH adapter is generated.
     */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /**
     * The field name for the Domain↔Dto MapStruct mapper injected
     * when the entity typology is not {@code SAME} and the input
     * adapter needs to map a request DTO into the application
     * domain type before delegating to the service.
     */
    private static final String DTO_MAPPER_FIELD = "dtoMapper";

    /**
     * The constructor-body assignment template emitted for every
     * injected dependency.
     */
    private static final String CONSTRUCTOR_ASSIGNMENT = "this.$N = $N";

    /**
     * The JavaPoet return-ok statement.
     */
    private static final String OK_RETURN = "return $T.ok()";

    /**
     * The JavaPoet return-field statement template shared by every
     * generated single-field accessor.
     */
    private static final String RETURN_FIELD = "return $N";

    /**
     * The entity metadata.
     */
    private final EntityMetadata metadata;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /** The wildcard ResponseEntity type. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Whether filtering is enabled for the entity (so the input
     * adapter implements {@code InputAdapterFindAllFiltered}
     * instead of {@code InputAdapterFindAll}).
     */
    private final boolean filterEnabled;

    /**
     * Whether the count surface is enabled. When {@code true}, the
     * input adapter implements {@code InputAdapterCountFiltered}.
     * The chain is uniformly filter-aware: entities with count
     * enabled but no {@code @Queryable(filterable = true)} still
     * accept an empty typed filter record.
     */
    private final boolean countEnabled;

    /**
     * Whether the aggregate surface is enabled. When {@code true},
     * the input adapter implements
     * {@code InputAdapterAggregateFiltered} and emits the
     * {@code aggregateOutputAdapters()} pipeline that maps the
     * resulting list of named-value rows into a JSON
     * {@code ResponseEntity}.
     */
    private final boolean aggregateEnabled;

    /**
     * The resolved bulk configuration. Drives the predicate-driven
     * filtered-write input adapters ({@code InputAdapterUpdateFiltered},
     * {@code InputAdapterPatchFiltered}, {@code InputAdapterDeleteFiltered})
     * and their {@code getInputPort*Filtered()} / pipeline accessors.
     */
    private final BulkConfig bulkConfig;

    /**
     * Whether the entity carries a HATEOAS weave. When {@code true},
     * the generated controller override performs the Domain →
     * response-representation mapping while assembling links, so the
     * output adapters keep returning the domain object (identity
     * envelope) even in {@code SINGLE} / {@code SPLIT} mode — the
     * mapping is owned by exactly one layer.
     */
    private final boolean hateoasEnabled;

    /**
     * Creates a new input adapter class generator with filtering
     * and count disabled.
     *
     * {@snippet :
     *
     * InputAdapterClassGenerator gen = new InputAdapterClassGenerator(metadata, "proc.Name");
     * }
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public InputAdapterClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new input adapter class generator with filter-mode
     * selection but no count surface.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param filterEnabled whether the entity supports filtering
     */
    public InputAdapterClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled) {

        this(metadata, processorName, filterEnabled, false, false, BulkConfig.disabled());
    }

    /**
     * Creates a new input adapter class generator without a bulk
     * surface.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     */
    public InputAdapterClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled) {

        this(metadata, processorName, filterEnabled, countEnabled, aggregateEnabled, BulkConfig.disabled(), false);
    }

    /**
     * Creates a new input adapter class generator without a HATEOAS
     * weave.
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
    public InputAdapterClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        this(metadata, processorName, filterEnabled, countEnabled, aggregateEnabled, bulkConfig, false);
    }

    /**
     * Creates a new input adapter class generator.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the entity supports filtering
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     * @param bulkConfig       the resolved bulk configuration
     * @param hateoasEnabled   whether the entity carries a HATEOAS
     *                         weave; when {@code true} the generated
     *                         controller override owns the Domain →
     *                         response-representation mapping, so the
     *                         output adapters stay identity-on-domain
     *                         even in {@code SINGLE} / {@code SPLIT}
     *                         mode
     */
    public InputAdapterClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig,
        final boolean hateoasEnabled) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.countEnabled = countEnabled;
        this.aggregateEnabled = aggregateEnabled;
        this.bulkConfig = bulkConfig;
        this.hateoasEnabled = hateoasEnabled;
        this.responseEntityWildcard
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Generates the input adapter class as a {@link JavaFile}.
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
        final ClassName svcType = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
        final String svcField = NamingConventions.decapitalize(metadata.entitySimpleName()) + SERVICE_SUFFIX;

        final String generatedName;

        if (metadata.hasBaseType()) {

            generatedName = metadata.entitySimpleName() + SUFFIX + IMPL_SUFFIX;
        } else {

            generatedName = metadata.entitySimpleName() + SUFFIX;
        }

        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build());

        if (metadata.hasBaseType()) {

            if (metadata.baseTypeIsInterface()) {

                builder.addSuperinterface(metadata.baseType());
            } else {

                builder.superclass(metadata.baseType());
            }
        }

        addSuperInterfaces(builder, ops);

        builder.addField(FieldSpec.builder(svcType, svcField, Modifier.PRIVATE, Modifier.FINAL).build());

        final boolean needsApplierField = ops.hasPatchById() || patchAllEnabled();
        final String applierField;

        if (needsApplierField) {

            applierField = NamingConventions.decapitalize(metadata.entitySimpleName()) + PATCH_APPLIER_SUFFIX;
            builder.addField(
                FieldSpec.builder(patchApplierType(), applierField, Modifier.PRIVATE, Modifier.FINAL).build());
        } else {

            applierField = "";
        }

        final MethodSpec.Builder constructorBuilder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(svcType, svcField).addModifiers(Modifier.FINAL).build())
            .addStatement(CONSTRUCTOR_ASSIGNMENT, svcField, svcField);

        if (needsApplierField) {

            constructorBuilder
                .addParameter(
                    ParameterSpec.builder(patchApplierType(), applierField).addModifiers(Modifier.FINAL).build())
                .addStatement(CONSTRUCTOR_ASSIGNMENT, applierField, applierField);
        }
        addDtoMapperFieldIfNeeded(builder, constructorBuilder, ops);

        CustomDependencySupport.addCustomDependencies(builder, constructorBuilder, metadata, svcField);
        builder.addMethod(constructorBuilder.build());

        addAdapterMethods(builder, ops, svcField, applierField);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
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

            addAggregateSuperInterface(builder);
        }
        new BulkInputAdapterSupport(metadata, bulkConfig, DTO_MAPPER_FIELD).addSuperInterfaces(builder,
            DomainTypes.filterRequestOf(metadata));
    }

    private boolean patchAllEnabled() {

        return bulkConfig.operations().contains(BulkOperation.PATCH_ALL);
    }

    private void addDtoMapperFieldIfNeeded(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder, final CrudOperationSet ops) {

        final ClassName dtoMapperType = metadata.naming().dtoTypology().dtoMapperType();

        if (dtoMapperType == null || !usesDtoMapper(ops)) {

            return;
        }
        builder.addField(FieldSpec.builder(dtoMapperType, DTO_MAPPER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructorBuilder
            .addParameter(ParameterSpec.builder(dtoMapperType, DTO_MAPPER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(CONSTRUCTOR_ASSIGNMENT, DTO_MAPPER_FIELD, DTO_MAPPER_FIELD);
    }

    private static boolean usesDtoMapper(final CrudOperationSet ops) {

        return ops.exposesSave() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasFindById() || ops.hasFindAll();
    }

    private void addReadByIdSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.hasFindById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (metadata.hasBusinessKey()) {

            builder
                .addSuperinterface(ParameterizedTypeName.get(BusinessKeyClassNames.INPUT_ADAPTER_FIND_BY_BUSINESS_KEY,
                    metadata.businessKey().keyType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (ops.hasExistsById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_EXISTS_BY_ID,
                metadata.boxedIdType(), metadata.boxedIdType(), responseEntityWildcard));
        }
    }

    private void addWriteSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.exposesSave()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_SAVE,
                metadata.boxedIdType(), metadata.boxedIdType(), DomainTypes.requestOf(metadata),
                DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (ops.hasUpdateById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_BY_ID,
                metadata.boxedIdType(), metadata.boxedIdType(), DomainTypes.requestOf(metadata),
                DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (ops.hasPatchById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_RESTORE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
            builder
                .addSuperinterface(ParameterizedTypeName.get(SpringSoftDeleteClassNames.INPUT_ADAPTER_FIND_ALL_DELETED,
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }
    }

    private void addFindAllSuperInterface(final TypeSpec.Builder builder) {

        if (filterEnabled) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_ALL_FILTERED,
                DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), DomainTypes.domainOf(metadata),
                responseEntityWildcard));
        } else {

            final ParameterizedTypeName findAllQueryOfModel
                = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(metadata));
            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_ALL,
                findAllQueryOfModel, metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard));
        }
    }

    private void addCountSuperInterface(final TypeSpec.Builder builder) {

        builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_COUNT_FILTERED,
            DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), responseEntityWildcard));
    }

    private void addAggregateSuperInterface(final TypeSpec.Builder builder) {

        builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_AGGREGATE_FILTERED,
            DomainTypes.filterRequestOf(metadata), DomainTypes.aggregateRequestOf(metadata), metadata.boxedIdType(),
            responseEntityWildcard));
    }

    private void addAdapterMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String svcField, final String applierField) {

        addReadByIdAdapterMethods(builder, ops, svcField);
        addWriteAdapterMethods(builder, ops, svcField, applierField);
        addConditionalReplyOverrides(builder, ops);

        if (ops.hasFindAll()) {

            addFindAllAdapterMethods(builder, svcField);
        }

        if (countEnabled) {

            addCountAdapterMethods(builder, svcField);
        }

        if (aggregateEnabled) {

            addAggregateAdapterMethods(builder, svcField);
        }
        new BulkInputAdapterSupport(metadata, bulkConfig, DTO_MAPPER_FIELD).addAdapterMethods(builder, svcField,
            applierField, metadata.operations().hasPatchById(), DomainTypes.filterRequestOf(metadata));
    }

    private ParameterizedTypeName patchApplierType() {

        return ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, DomainTypes.domainOf(metadata));
    }

    private void addAggregateAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortAggregateFiltered",
            ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_AGGREGATE_FILTERED, metadata.boxedIdType()),
            svcField));
        builder.addMethod(BulkInputAdapterSupport.filterFoldAdapter("aggregateFilteredInputAdapters",
            DomainTypes.filterRequestOf(metadata), responseEntityWildcard));
        final ParameterizedTypeName mapStringObject
            = ParameterizedTypeName.get(SpringClassNames.MAP, ClassName.get(String.class), ClassName.get(Object.class));
        final ParameterizedTypeName listOfRows = ParameterizedTypeName.get(SpringClassNames.LIST, mapStringObject);
        builder.addMethod(MethodSpec.methodBuilder("aggregateOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, listOfRows, responseEntityWildcard,
                responseEntityWildcard))
            .addStatement(OK_RETURN, SpringClassNames.RESPONSE_ENTITY_ADAPTER)
            .build());
    }

    private void addReadByIdAdapterMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String svcField) {

        if (ops.hasFindById()) {

            addFindByIdAdapterMethods(builder, svcField);
        }

        if (metadata.hasBusinessKey()) {

            addFindByBusinessKeyAdapterMethods(builder, svcField);
        }

        if (ops.hasExistsById()) {

            addExistsByIdAdapterMethods(builder, svcField);
        }
    }

    private void addFindByBusinessKeyAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortFindByBusinessKey",
            ParameterizedTypeName.get(BusinessKeyClassNames.INPUT_PORT_FIND_BY_BUSINESS_KEY,
                metadata.businessKey().keyType(), DomainTypes.domainOf(metadata)),
            svcField));
        builder.addMethod(outputAdapters().singleOutputAdapter("findByBusinessKeyOutputAdapters",
            DomainTypes.domainOf(metadata), false));
    }

    private void addWriteAdapterMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String svcField, final String applierField) {

        if (ops.exposesSave()) {

            addSaveAdapterMethods(builder, svcField);
        }

        if (ops.hasUpdateById()) {

            addUpdateByIdAdapterMethods(builder, svcField);
        }

        if (ops.hasPatchById()) {

            addMultiStrategyPatchAccessors(builder, svcField, applierField);
        }

        if (ops.hasDeleteById()) {

            addDeleteByIdAdapterMethods(builder, svcField);
        }
    }

    private void addCountAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortCountFiltered",
            ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_COUNT_FILTERED, metadata.boxedIdType()), svcField));
        builder.addMethod(BulkInputAdapterSupport.filterFoldAdapter("countFilteredInputAdapters",
            DomainTypes.filterRequestOf(metadata), responseEntityWildcard));
        builder.addMethod(MethodSpec.methodBuilder("countOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, ClassName.get(Long.class),
                responseEntityWildcard, responseEntityWildcard))
            .addStatement(OK_RETURN, SpringClassNames.RESPONSE_ENTITY_ADAPTER)
            .build());
    }

    private void addFindAllAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        final ParameterizedTypeName pageOfModel
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, DomainTypes.domainOf(metadata));

        if (filterEnabled) {

            builder.addMethod(inputPortGetter("getInputPortFindAllFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_FIND_ALL_FILTERED, metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata)),
                svcField));
            builder.addMethod(BulkInputAdapterSupport.filterFoldAdapter("findAllFilteredInputAdapters",
                DomainTypes.filterRequestOf(metadata), responseEntityWildcard));

            builder.addMethod(outputAdapters().pageOutputAdapter("findAllFilteredOutputAdapters", pageOfModel));
            return;
        }
        final ParameterizedTypeName findAllQueryOfModel
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(metadata));

        builder.addMethod(inputPortGetter("getInputPortFindAll", ParameterizedTypeName.get(
            SpringClassNames.INPUT_PORT_FIND_ALL, metadata.boxedIdType(), DomainTypes.domainOf(metadata)), svcField));

        builder.addMethod(MethodSpec.methodBuilder("findAllInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, findAllQueryOfModel, findAllQueryOfModel,
                responseEntityWildcard))
            .addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE)
            .build());

        builder.addMethod(outputAdapters().pageOutputAdapter("findAllOutputAdapters", pageOfModel));
    }

    private CacheControlSpec cacheControl() {

        return CacheControlSpec.resolveBlocking(metadata.dtoContext().cachedConfig(),
            metadata.dtoContext().securityConfig().enabled() || metadata.requestScopedRows(),
            metadata.requestScopedRows());
    }

    private OutputAdapterEmitter outputAdapters() {

        final CacheControlSpec cacheControl = cacheControl();
        return new OutputAdapterEmitter(metadata, responseEntityWildcard, DTO_MAPPER_FIELD, hateoasEnabled,
            cacheControl);
    }

    private void addConditionalReplyOverrides(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (!ConditionalInputAdapterSupport.isActive(metadata)) {

            return;
        }
        final CacheControlSpec cacheControl = cacheControl();
        final ConditionalInputAdapterSupport conditional = new ConditionalInputAdapterSupport(metadata,
            DTO_MAPPER_FIELD, responseEntityWildcard, hateoasEnabled, cacheControl);

        if (ops.hasFindById()) {

            conditional.addFindByIdOverride(builder);
        }

        if (ops.exposesSave()) {

            final ClassName controllerType
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + CONTROLLER_SUFFIX);
            conditional.addSaveOverride(builder, controllerType);
        }

        if (ops.hasUpdateById()) {

            conditional.addUpdateByIdOverride(builder);
        }

        if (ops.hasPatchById()) {

            conditional.addPatchByIdOverride(builder);
        }
    }

    private void addSaveAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortSave", ParameterizedTypeName
            .get(SpringClassNames.INPUT_PORT_SAVE, metadata.boxedIdType(), DomainTypes.domainOf(metadata)), svcField));

        final ClassName requestType = DomainTypes.requestOf(metadata);
        final ClassName domainType = DomainTypes.domainOf(metadata);
        final MethodSpec.Builder saveInputs = MethodSpec.methodBuilder("saveInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, requestType, domainType, responseEntityWildcard));

        if (metadata.naming().dtoTypology().isSame()) {

            saveInputs.addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE);
        } else {

            saveInputs.addCode(DomainInvariantInputAdapterSupport.guardedSaveReturn(DTO_MAPPER_FIELD));
        }
        builder.addMethod(saveInputs.build());

        final ClassName controllerType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + CONTROLLER_SUFFIX);
        builder.addMethod(outputAdapters().saveOutputAdapter(DomainTypes.domainOf(metadata), controllerType));
    }

    private void addFindByIdAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortFindById", ParameterizedTypeName.get(
            SpringClassNames.INPUT_PORT_FIND_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)), svcField));

        if (metadata.versioned() || metadata.auditable()) {

            builder.addMethod(MethodSpec.methodBuilder("getOutputPortLoadVersionSnapshot")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT,
                    metadata.boxedIdType()))
                .addStatement("return $N.getOutputPortLoadVersionSnapshot()", svcField)
                .build());
        }

        builder.addMethod(identityAdaptable("findByIdInputAdapters", metadata.boxedIdType(), metadata.boxedIdType()));

        builder.addMethod(
            outputAdapters().singleOutputAdapter("findByIdOutputAdapters", DomainTypes.domainOf(metadata), false));
    }

    private void addExistsByIdAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortExistsById",
            ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_EXISTS_BY_ID, metadata.boxedIdType()), svcField));

        builder.addMethod(identityAdaptable("existsByIdInputAdapters", metadata.boxedIdType(), metadata.boxedIdType()));

        builder.addMethod(MethodSpec.methodBuilder("existsByIdOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, ClassName.get(Boolean.class),
                responseEntityWildcard, responseEntityWildcard))
            .addCode(CodeBlock.builder()
                .addStatement(
                    "return $T.from(exists -> {\n"
                        + "    if ($T.TRUE.equals(exists)) {\n"
                        + "        return $T.ok().build();\n"
                        + "    }\n"
                        + "    return $T.notFound().build();\n"
                        + "})",
                    SpringClassNames.ADAPTABLE, Boolean.class, SpringClassNames.RESPONSE_ENTITY,
                    SpringClassNames.RESPONSE_ENTITY)
                .build())
            .build());
    }

    private void addUpdateByIdAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortUpdateById", ParameterizedTypeName
            .get(SpringClassNames.INPUT_PORT_UPDATE_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
            svcField));

        builder.addMethod(biAdaptableMapping("updateByIdInputAdapters"));

        builder.addMethod(
            outputAdapters().singleOutputAdapter("updateByIdOutputAdapters", DomainTypes.domainOf(metadata), true));
    }

    private void addMultiStrategyPatchAccessors(
        final TypeSpec.Builder builder, final String svcField, final String applierField) {

        builder.addMethod(MethodSpec.methodBuilder("getInputPortApplyPatchById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_APPLY_PATCH_BY_ID, metadata.boxedIdType(),
                DomainTypes.domainOf(metadata)))
            .addStatement(RETURN_FIELD, svcField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getPatchApplier")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(patchApplierType())
            .addStatement(RETURN_FIELD, applierField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("patchByIdInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, metadata.boxedIdType(),
                metadata.boxedIdType(), responseEntityWildcard))
            .addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE)
            .build());
        builder.addMethod(
            outputAdapters().singleOutputAdapter("patchByIdOutputAdapters", DomainTypes.domainOf(metadata), true));
    }

    private void addDeleteByIdAdapterMethods(final TypeSpec.Builder builder, final String svcField) {

        builder.addMethod(inputPortGetter("getInputPortDeleteById", ParameterizedTypeName
            .get(SpringClassNames.INPUT_PORT_DELETE_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
            svcField));

        builder.addMethod(identityAdaptable("deleteByIdInputAdapters", metadata.boxedIdType(), metadata.boxedIdType()));
        builder.addMethod(noContentOutputAdapters("deleteByIdOutputAdapters"));

        if (metadata.restorable()) {

            builder.addMethod(inputPortGetter("getInputPortRestoreById", ParameterizedTypeName
                .get(SpringClassNames.INPUT_PORT_RESTORE_BY_ID, metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
                svcField));
            builder.addMethod(
                identityAdaptable("restoreByIdInputAdapters", metadata.boxedIdType(), metadata.boxedIdType()));
            builder.addMethod(noContentOutputAdapters("restoreByIdOutputAdapters"));
            builder.addMethod(inputPortGetter("getInputPortFindAllDeleted",
                ParameterizedTypeName.get(SpringSoftDeleteClassNames.INPUT_PORT_FIND_ALL_DELETED,
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata)),
                svcField));
            final ParameterizedTypeName listOfModel
                = ParameterizedTypeName.get(SpringClassNames.LIST, DomainTypes.domainOf(metadata));
            builder.addMethod(outputAdapters().listOutputAdapter("findAllDeletedOutputAdapters", listOfModel));
        }
    }

    private MethodSpec noContentOutputAdapters(final String methodName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, ClassName.get(Void.class),
                responseEntityWildcard, responseEntityWildcard))
            .addStatement("return $T.noContentNoStore()", SpringClassNames.RESPONSE_ENTITY_ADAPTER)
            .build();
    }

    private MethodSpec inputPortGetter(
        final String methodName, final ParameterizedTypeName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, fieldName)
            .build();
    }

    private MethodSpec identityAdaptable(final String methodName, final TypeName inputType, final TypeName outputType) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, inputType, outputType, responseEntityWildcard))
            .addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE)
            .build();
    }

    private MethodSpec biAdaptableMapping(final String methodName) {

        final ClassName requestType = DomainTypes.requestOf(metadata);
        final ClassName domainType = DomainTypes.domainOf(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.BI_ADAPTABLE, metadata.boxedIdType(), requestType,
                metadata.boxedIdType(), domainType, responseEntityWildcard));

        if (metadata.naming().dtoTypology().isSame()) {

            method.addStatement("return $T.from($T.identity(), $T.identity())", SpringClassNames.BI_ADAPTABLE,
                JdkClassNames.FUNCTION, JdkClassNames.FUNCTION);
        } else if (metadata.dtoContext().dtoConfig().mode() == DtoConfig.Mode.SINGLE) {

            // SINGLE mode: the unified DTO carries the id from the request body, so the mapper sets
            // domain.id; no path-id injection needed. SPLIT mode strips id from the request shape by
            // default, so the input adapter must inject the URL path id onto the mapped domain.
            method.addCode(DomainInvariantInputAdapterSupport.guardedUpdateReturn(DTO_MAPPER_FIELD));
        } else {

            method.addCode(DomainInvariantInputAdapterSupport.guardedUpdateReturnWithIdInjection(DTO_MAPPER_FIELD));
        }
        return method.build();
    }
}
