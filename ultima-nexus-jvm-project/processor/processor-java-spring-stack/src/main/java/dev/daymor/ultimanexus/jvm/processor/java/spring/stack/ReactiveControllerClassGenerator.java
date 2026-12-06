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
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.FeatureFlagControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.MultiStrategyPatchControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RateLimitControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SecurityCorsControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * Generates the reactive {@code {Entity}Controller} {@code @RestController} —
 * the reactive WebFlux controller that fulfils the entity's reactive
 * controller interfaces by supplying the reactive {@code {Entity}Service} as
 * the input port and the request/response mappers its DTO topology implies.
 *
 * <p>
 * Emitted in place of the blocking {@code {Entity}Controller} when the
 * entity's adapter plan carries the reactive REST input adapter (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasReactiveRestInput()}).
 * The controller constructor-injects the generated reactive
 * {@code {Entity}Service} — which implements every {@code Reactive*} input
 * port — and every {@code getReactiveInputPort*} accessor returns it, so the
 * reactive controller default methods bridge the service's
 * {@code java.util.concurrent.Flow.Publisher} results to Reactor and build
 * the HTTP responses.
 * </p>
 *
 * <p>
 * The boundary types follow the entity's declared DTO topology. With none
 * declared they collapse onto the entity and the mappers are identities; with
 * one declared the controller binds the generated request and response records
 * and the mappers delegate to the generated DTO mapper. Binding the entity
 * regardless would leave the request record's Bean Validation constraints
 * unenforced and the identifier client-writable on create, since the entity
 * carries one and the request record does not.
 * </p>
 *
 * {@snippet :
 *
 * ReadSurfaces surfaces = new ReadSurfaces(true, true, false);
 *
 * JavaFile file = new ReactiveControllerClassGenerator(metadata, "proc.Name", surfaces).generate();
 *
 * // Produces:
 * // @RestController
 * // @RequestMapping("/accounts")
 * // public class AccountController implements ReactiveControllerSave<UUID, AccountRequest, AccountEntity,
 * // AccountResponse>, ... {
 * // public ReactiveInputPortSave<UUID, AccountEntity> getReactiveInputPortSave() { return service; }
 * // public Function<AccountRequest, AccountEntity> saveRequestMapper() { return dtoMapper::toDomain; }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveStackClassNames
 * @see    ReactiveServiceClassGenerator
 * @since  0.9.0
 */
// A generated controller composes the read, write, patch and bulk CRUD surfaces, each contributing a
// small superinterface + accessor method, so the method count is inherent to the surface it emits — the
// same reason the blocking ControllerClassGenerator peer carries this suppression.
@SuppressWarnings("PMD.TooManyMethods")
public final class ReactiveControllerClassGenerator {

    /** The injected reactive service field name. */
    private static final String SERVICE_FIELD = "service";

    /** The injected patch-payload-parser façade field name. */
    private static final String PAYLOAD_PARSER_FIELD = "patchPayloadParser";

    /** The injected per-entity merge-DTO parser field name. */
    private static final String MERGE_DTO_PARSER_FIELD = "mergeDtoPatchParser";

    /** The injected per-entity patch-applier field name. */
    private static final String PATCH_APPLIER_FIELD = "patchApplier";

    /** The generated per-entity patch-applier class-name suffix. */
    private static final String PATCH_APPLIER_SUFFIX = "PatchApplier";

    /** The generated per-entity merge-DTO parser bean-name suffix. */
    private static final String MERGE_DTO_PARSER_BEAN_SUFFIX = "MergeDtoPatchParser";

    /** The annotation member name {@code "value"}. */
    private static final String VALUE = "value";

    /** The JavaPoet format emitting a field-returning accessor body. */
    private static final String RETURN_FIELD = "return $N";

    /** The JavaPoet format emitting a constructor field assignment. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The JavaPoet format emitting a delegation to a super-interface default. */
    private static final String DELEGATE_TEMPLATE = "return $T.super.$N($L)";

    /** The save handler name. */
    private static final String SAVE_METHOD = "save";

    /** The update-by-id handler name. */
    private static final String UPDATE_BY_ID_METHOD = "updateById";

    /** The id path-variable parameter name. */
    private static final String ID_PARAM = "id";

    /** The conditional-write header parameter name. */
    private static final String IF_MATCH_PARAM = "ifMatch";

    /** The If-Unmodified-Since header parameter name. */
    private static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** The Spring {@code @RequestHeader} annotation. */
    private static final ClassName REQUEST_HEADER
        = ClassName.get("org.springframework.web.bind.annotation", "RequestHeader");

    /** The Spring {@code HttpHeaders} type. */
    private static final ClassName HTTP_HEADERS = ClassName.get("org.springframework.http", "HttpHeaders");

    /** The request-body parameter name on the re-declared write handlers. */
    private static final String BODY_PARAM = "body";

    /** Entity metadata supplying names, id type, body types, and operations. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether the count surface is enabled. */
    private final boolean countEnabled;

    /** Whether the entity binds a typed filter record from the query string. */
    private final boolean filterEnabled;

    /** Whether the grouped aggregate surface is enabled. */
    private final boolean aggregateEnabled;

    /** The resolved {@code @Bulk} block; decides whether the bulk create endpoint is served. */
    private final BulkConfig bulkConfig;

    /** The application-wide security scheme the bulk OpenAPI weave needs; {@code null} skips the weave. */
    private final @Nullable ApiSecurityConfig apiSecurity;

    /** The application-wide API information the bulk OpenAPI weave needs. */
    private final @Nullable ApiInfoConfig apiInfo;

    /**
     * Creates a generator for the entity's reactive WebFlux controller.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     * @param surfaces       the read surfaces the controller exposes.
     */
    public ReactiveControllerClassGenerator(
        final EntityMetadata entityMetadata, final String processor, final ReadSurfaces surfaces) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.countEnabled = surfaces.countEnabled();
        this.filterEnabled = surfaces.filterEnabled();
        this.aggregateEnabled = surfaces.aggregateEnabled();
        this.bulkConfig = BulkConfig.disabled();
        this.apiSecurity = null;
        this.apiInfo = null;
    }

    private ReactiveControllerClassGenerator(
        final ReactiveControllerClassGenerator base, final BulkConfig bulk, final @Nullable ApiSecurityConfig security,
        final @Nullable ApiInfoConfig info) {

        this.metadata = base.metadata;
        this.processorName = base.processorName;
        this.countEnabled = base.countEnabled;
        this.filterEnabled = base.filterEnabled;
        this.aggregateEnabled = base.aggregateEnabled;
        this.bulkConfig = bulk;
        this.apiSecurity = security;
        this.apiInfo = info;
    }

    /**
     * Returns a generator that also serves the bulk create endpoint when {@code @Bulk} asks for it.
     *
     * @param  bulk the resolved {@code @Bulk} block.
     * @return      a generator emitting the bulk create for {@code SAVE_ALL}.
     */
    public ReactiveControllerClassGenerator withBulk(final BulkConfig bulk) {

        return new ReactiveControllerClassGenerator(this, bulk, apiSecurity, apiInfo);
    }

    /**
     * Returns a generator that serves the bulk operations and documents their handlers in OpenAPI like the
     * blocking controller does.
     *
     * @param  bulk     the resolved {@code @Bulk} block.
     * @param  security the application-wide security scheme.
     * @param  info     the application-wide API information.
     * @return          a generator emitting the bulk surface with its OpenAPI annotations.
     */
    public ReactiveControllerClassGenerator withBulk(
        final BulkConfig bulk, final ApiSecurityConfig security, final ApiInfoConfig info) {

        return new ReactiveControllerClassGenerator(this, bulk, security, info);
    }

    /**
     * Generates the reactive WebFlux controller class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final CrudOperationSet ops = metadata.operations();
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();
        final ClassName serviceType = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "Service");
        final ReactiveWireBinding wire = ReactiveWireBinding.of(metadata);
        final ReactiveServiceOwnershipWeave ownership = new ReactiveServiceOwnershipWeave(metadata);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + "Controller")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(requestMapping())
            .addAnnotation(generatedAnnotation())
            .addField(FieldSpec.builder(serviceType, SERVICE_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());

        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, metadata.dtoContext().securityConfig());
        RateLimitControllerSupport.addRateLimitIfNeeded(builder, metadata.rateLimit());
        FeatureFlagControllerSupport.addFeatureFlagIfNeeded(builder, metadata.featureFlag());

        // The scope is resolved HERE and nowhere lower: below the controller every call crosses a
        // Flow.Publisher port, and that conversion discards the Reactor context, so the caller is
        // unknowable past this point.
        if (ownership.applies()) {

            builder.addSuperinterface(ReactiveStackClassNames.REACTIVE_OWNED_CONTROLLER)
                .addField(ownership.field())
                .addField(ownership.policyField());
            ownership.mixinAccessors().forEach(builder::addMethod);
        }

        if (wire.mapped()) {

            builder
                .addField(FieldSpec
                    .builder(wire.mapperType(), ReactiveWireBinding.MAPPER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build())
                .addField(
                    FieldSpec
                        .builder(wire.entityMapperType(), ReactiveWireBinding.ENTITY_MAPPER_FIELD, Modifier.PRIVATE,
                            Modifier.FINAL)
                        .build());
        }

        if (bulkOffered()) {

            ReactiveBulkSaveAll.addCollaborators(builder, bulkConfig);
            ReactiveBulkOperations.addPatchFields(builder, metadata, bulkConfig);
        }

        if (ops.hasPatchById()) {

            addPatchCollaborators(builder, serviceType, wire, ownership);
        } else {

            builder.addMethod(constructor(serviceType, wire, ownership, bulkOffered()));
        }

        addSuperInterfaces(builder, ops, entityType, idType, wire);
        ReactiveRestoreSurface.addToController(builder, metadata, wire);
        addBulkSurface(builder, entityType, idType, wire);
        addAccessors(builder, ops, entityType, idType);
        addAggregateSurface(builder, idType);
        addMappers(builder, ops, wire);
        addGroupedWriteOverrides(builder, ops, idType, wire);

        if (apiSecurity != null && apiInfo != null) {

            ReactiveOpenApi.weave(builder, metadata, bulkConfig, new ReactiveOpenApi.Surfaces(wire.requestType(),
                wire.responseType(), filterEnabled, countEnabled, aggregateEnabled), apiSecurity, apiInfo);
        }
        ReactiveVersionHooks.addControllerHooks(builder, metadata);
        ReactiveReadCache.addTo(builder, metadata);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addPatchCollaborators(
        final TypeSpec.Builder builder, final ClassName serviceType, final ReactiveWireBinding wire,
        final ReactiveServiceOwnershipWeave ownership) {

        final ClassName applierType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + PATCH_APPLIER_SUFFIX);
        final TypeName mergeDtoParserType = ParameterizedTypeName.get(SpringClassNames.MERGE_DTO_PATCH_PARSER,
            WildcardTypeName.subtypeOf(ClassName.OBJECT));

        builder
            .addField(FieldSpec
                .builder(SpringClassNames.PATCH_PAYLOAD_PARSER, PAYLOAD_PARSER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(
                FieldSpec.builder(mergeDtoParserType, MERGE_DTO_PARSER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(applierType, PATCH_APPLIER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(patchConstructor(serviceType, mergeDtoParserType, applierType, wire, ownership, bulkOffered()))
            .addMethod(MethodSpec.methodBuilder("getPatchApplier")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, metadata.entityTypeName()))
                .addStatement(RETURN_FIELD, PATCH_APPLIER_FIELD)
                .build());

        MultiStrategyPatchControllerSupport.addPayloadParsingAccessors(builder, metadata.patch().allowed());
    }

    private MethodSpec patchConstructor(
        final ClassName serviceType, final TypeName mergeDtoParserType, final ClassName applierType,
        final ReactiveWireBinding wire, final ReactiveServiceOwnershipWeave ownership, final boolean bulk) {

        // Every patch-enabled entity contributes its own MergeDtoPatchParser bean, so the parameter's
        // erased type matches all of them. The qualifier names the one this controller's entity owns.
        final ParameterSpec mergeDtoParser = ParameterSpec.builder(mergeDtoParserType, MERGE_DTO_PARSER_FIELD)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.QUALIFIER)
                .addMember(VALUE, "$S", mergeDtoParserBeanName())
                .build())
            .build();

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, SERVICE_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.PATCH_PAYLOAD_PARSER, PAYLOAD_PARSER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(mergeDtoParser)
            .addParameter(ParameterSpec.builder(applierType, PATCH_APPLIER_FIELD).addModifiers(Modifier.FINAL).build());

        addMapperParameter(builder, wire);
        addOwnershipParameters(builder, ownership);

        if (bulk) {

            ReactiveBulkSaveAll.addConstructorParameters(builder);
            ReactiveBulkOperations.addPatchConstructorParameters(builder, metadata, bulkConfig);
        }

        return builder.addStatement(ASSIGN_FIELD, SERVICE_FIELD, SERVICE_FIELD)
            .addStatement(ASSIGN_FIELD, PAYLOAD_PARSER_FIELD, PAYLOAD_PARSER_FIELD)
            .addStatement(ASSIGN_FIELD, MERGE_DTO_PARSER_FIELD, MERGE_DTO_PARSER_FIELD)
            .addStatement(ASSIGN_FIELD, PATCH_APPLIER_FIELD, PATCH_APPLIER_FIELD)
            .build();
    }

    private String mergeDtoParserBeanName() {

        return NamingConventions.decapitalize(metadata.entitySimpleName()) + MERGE_DTO_PARSER_BEAN_SUFFIX;
    }

    // A filterable entity binds its generated typed filter record from the query string, so the
    // filtered peer is the one that narrows the page; without it every filter parameter is dropped.
    private TypeName findAllSuperinterface(
        final ClassName entityType, final TypeName idType, final ReactiveWireBinding wire) {

        if (filterEnabled) {

            return ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_ALL_FILTERED,
                DomainTypes.filterRequestOf(metadata), idType, entityType, wire.responseType());
        }
        return ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_ALL_PAGED, idType, entityType,
            wire.responseType());
    }

    private void addSuperInterfaces(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType,
        final ReactiveWireBinding wire) {

        addReadSuperInterfaces(builder, ops, entityType, idType, wire);
        ReactiveBusinessKeySurface.addToController(builder, metadata, entityType, wire);
        addWriteSuperInterfaces(builder, ops, entityType, idType, wire, metadata.owned());
    }

    private void addReadSuperInterfaces(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType,
        final ReactiveWireBinding wire) {

        if (ops.hasFindById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_BY_ID,
                idType, entityType, wire.responseType()));
        }

        if (ops.hasExistsById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_EXISTS_BY_ID, idType));
        }

        if (ops.hasFindAll()) {

            builder.addSuperinterface(findAllSuperinterface(entityType, idType, wire));
        }

        // A countable entity always carries a typed filter record (empty when nothing is filterable), so
        // /count binds the same query parameters as the page and never answers the table total for a filter.
        if (countEnabled) {

            builder
                .addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_COUNT_FILTERED,
                    DomainTypes.filterRequestOf(metadata), idType));
        }
    }

    // The aggregate binds the same typed filter record as the page and /count, so it narrows on the same
    // query parameters; the typed aggregate record next to it is the projection and group-by allowlist.
    private void addAggregateSurface(final TypeSpec.Builder builder, final TypeName idType) {

        if (!aggregateEnabled) {

            return;
        }
        builder
            .addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_AGGREGATE_FILTERED,
                DomainTypes.filterRequestOf(metadata), DomainTypes.aggregateRequestOf(metadata), idType));
        builder.addMethod(serviceAccessor("getReactiveInputPortAggregateFiltered",
            ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_AGGREGATE_FILTERED, idType)));
    }

    private static void addWriteSuperInterfaces(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType,
        final ReactiveWireBinding wire, final boolean owned) {

        if (ops.exposesSave()) {

            // The owned create takes the scope the unowned one resolved and discarded, which is what
            // left a caller able to name any owner the body carried -- or none, making the row shared.
            final ClassName saveController;

            if (owned) {

                saveController = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_OWNED;
            } else {

                saveController = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE;
            }
            builder.addSuperinterface(
                ParameterizedTypeName.get(saveController, idType, wire.requestType(), entityType, wire.responseType()));
        }

        if (ops.hasUpdateById()) {

            builder
                .addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_UPDATE_BY_ID,
                    idType, wire.requestType(), entityType, wire.responseType()));
        }

        if (ops.hasPatchById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_PATCH_BY_ID,
                idType, entityType, wire.responseType()));
        }

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_DELETE_BY_ID, idType));
        }
    }

    private boolean bulkOffered() {

        return ReactiveBulkOperations.anyOffered(metadata, bulkConfig);
    }

    // The bulk create shares the single create's request and response mappers, so it reports each item exactly
    // as a create does and the entity's validation, ownership and security apply per item.
    private void addBulkSurface(
        final TypeSpec.Builder builder, final ClassName entityType, final TypeName idType,
        final ReactiveWireBinding wire) {

        if (ReactiveBulkSaveAll.offered(metadata, bulkConfig)) {

            builder.addSuperinterface(
                ReactiveBulkSaveAll.controller(metadata, idType, entityType, wire.requestType(), wire.responseType()));
            builder.addMethod(ReactiveBulkSaveAll.accessor(metadata, idType, entityType));
        }
        ReactiveBulkOperations.addControllerSurface(builder, metadata, bulkConfig, idType, entityType, wire);
    }

    private void addAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        addReadAccessors(builder, ops, entityType, idType);
        addWriteAccessors(builder, ops, entityType, idType, metadata.owned());
    }

    private void addReadAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        if (ops.hasFindById()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortFindById",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_FIND_BY_ID, idType, entityType)));
        }

        if (ops.hasExistsById()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortExistsById",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_EXISTS_BY_ID, idType)));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortFindAllFiltered", ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_FIND_ALL_FILTERED, idType, entityType)));
            builder.addMethod(serviceAccessor("getReactiveInputPortFindAllPaged", ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_FIND_ALL_PAGED, idType, entityType)));
        }

        if (countEnabled) {

            builder.addMethod(serviceAccessor("getReactiveInputPortCountFiltered",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_COUNT_FILTERED, idType)));
        }
    }

    private static void addWriteAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName entityType, final TypeName idType,
        final boolean owned) {

        if (ops.exposesSave()) {

            // Named for the owned port when the entity is owned: the controller's own default supplies
            // the plain port from this one, so a caller reaching the unowned surface is still narrowed.
            final String accessorName;
            final ClassName portType;

            if (owned) {

                accessorName = "getReactiveInputPortSaveOwned";
                portType = ReactiveStackClassNames.REACTIVE_INPUT_PORT_SAVE_OWNED;
            } else {

                accessorName = "getReactiveInputPortSave";
                portType = ReactiveStackClassNames.REACTIVE_INPUT_PORT_SAVE;
            }
            builder.addMethod(serviceAccessor(accessorName, ParameterizedTypeName.get(portType, idType, entityType)));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortUpdateById", ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_UPDATE_BY_ID, idType, entityType)));
        }

        if (ops.hasPatchById()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortApplyPatchById", ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_APPLY_PATCH_BY_ID, idType, entityType)));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(serviceAccessor("getReactiveInputPortDeleteById",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_DELETE_BY_ID, idType)));
        }
    }

    private static
        void addMappers(final TypeSpec.Builder builder, final CrudOperationSet ops, final ReactiveWireBinding wire) {

        if (ops.exposesSave()) {

            builder.addMethod(wire.requestMapper("saveRequestMapper"));
            builder.addMethod(wire.responseMapper("saveResponseMapper"));
        }

        if (ops.hasFindById()) {

            builder.addMethod(wire.responseMapper("findByIdResponseMapper"));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(wire.requestMapper("updateRequestMapper"));
            builder.addMethod(wire.responseMapper("updateResponseMapper"));
        }

        if (ops.hasPatchById()) {

            builder.addMethod(wire.responseMapper("patchResponseMapper"));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(wire.responseMapper("findAllResponseMapper"));
        }
    }

    // The framework defaults bind a type-variable body with @Validated over the default group (plus the
    // create group on save); re-declaring the handlers with the concrete request type is what lets the body
    // carry the entity's @Validated({groups}), since Spring reads the hints from the resolved parameter.
    private void addGroupedWriteOverrides(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final TypeName idType,
        final ReactiveWireBinding wire) {

        if (metadata.dtoContext().validationGroups().isEmpty()) {

            return;
        }
        ReactiveBulkOperations.addGroupedOverrides(builder, metadata, bulkConfig, wire);
        final TypeName response = ParameterizedTypeName.get(ReactorClassNames.MONO,
            ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, wire.responseType()));
        final ParameterSpec body = RequestBodyValidation.requestBodyParameter(metadata, wire.requestType(), BODY_PARAM);

        if (ops.exposesSave()) {

            final ClassName saveController;

            if (metadata.owned()) {

                saveController = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_OWNED;
            } else {

                saveController = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE;
            }
            builder.addMethod(MethodSpec.methodBuilder(SAVE_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(response)
                .addParameter(
                    RequestBodyValidation.createRequestBodyParameter(metadata, wire.requestType(), BODY_PARAM))
                .addStatement(DELEGATE_TEMPLATE, saveController, SAVE_METHOD, BODY_PARAM)
                .build());
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(MethodSpec.methodBuilder(UPDATE_BY_ID_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(response)
                .addParameter(ParameterSpec.builder(idType, ID_PARAM, Modifier.FINAL)
                    .addAnnotation(AnnotationSpec.builder(SpringWebClassNames.PATH_VARIABLE)
                        .addMember(VALUE, "$S", ID_PARAM)
                        .build())
                    .build())
                .addParameter(body)
                .addParameter(conditionalHeaderParameter(IF_MATCH_PARAM, "IF_MATCH"))
                .addParameter(conditionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, "IF_UNMODIFIED_SINCE"))
                .addStatement(DELEGATE_TEMPLATE, ReactiveStackClassNames.REACTIVE_CONTROLLER_UPDATE_BY_ID,
                    UPDATE_BY_ID_METHOD,
                    ID_PARAM + ", " + BODY_PARAM + ", " + IF_MATCH_PARAM + ", " + IF_UNMODIFIED_SINCE_PARAM)
                .build());
        }
    }

    private static ParameterSpec conditionalHeaderParameter(final String name, final String header) {

        return ParameterSpec.builder(ClassName.get(String.class), name, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, header)
                .addMember("required", "false")
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static MethodSpec serviceAccessor(final String name, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, SERVICE_FIELD)
            .build();
    }

    private MethodSpec constructor(
        final ClassName serviceType, final ReactiveWireBinding wire, final ReactiveServiceOwnershipWeave ownership,
        final boolean bulk) {

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, SERVICE_FIELD).addModifiers(Modifier.FINAL).build());

        addMapperParameter(builder, wire);
        addOwnershipParameters(builder, ownership);

        if (bulk) {

            ReactiveBulkSaveAll.addConstructorParameters(builder);
            ReactiveBulkOperations.addPatchConstructorParameters(builder, metadata, bulkConfig);
        }

        return builder.addStatement(ASSIGN_FIELD, SERVICE_FIELD, SERVICE_FIELD).build();
    }

    // The scope source is a framework bean and the policy comes out of the registry, so both arrive by
    // constructor injection like everything else the controller holds.
    private static
        void addOwnershipParameters(final MethodSpec.Builder builder, final ReactiveServiceOwnershipWeave ownership) {

        if (!ownership.applies()) {

            return;
        }

        builder.addParameter(ownership.parameter())
            .addStatement(ASSIGN_FIELD, ReactiveServiceOwnershipWeave.FIELD_NAME,
                ReactiveServiceOwnershipWeave.FIELD_NAME)
            .addParameter(ownership.registryParameter())
            .addStatement(ownership.policyAssignment());
    }

    // The mapper is a generated Spring bean, so it arrives by constructor injection like the service.
    private static void addMapperParameter(final MethodSpec.Builder builder, final ReactiveWireBinding wire) {

        if (!wire.mapped()) {

            return;
        }

        builder
            .addParameter(ParameterSpec.builder(wire.mapperType(), ReactiveWireBinding.MAPPER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(wire.entityMapperType(), ReactiveWireBinding.ENTITY_MAPPER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN_FIELD, ReactiveWireBinding.MAPPER_FIELD, ReactiveWireBinding.MAPPER_FIELD)
            .addStatement(ASSIGN_FIELD, ReactiveWireBinding.ENTITY_MAPPER_FIELD,
                ReactiveWireBinding.ENTITY_MAPPER_FIELD);
    }

    private AnnotationSpec requestMapping() {

        return ReactiveOpenApi.requestMapping(metadata);
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    /**
     * The read surfaces the generated reactive controller exposes.
     *
     * @param countEnabled     whether the count surface is enabled.
     * @param filterEnabled    whether the entity binds a typed filter record
     *                         from the query string.
     * @param aggregateEnabled whether the grouped aggregate surface is
     *                         enabled.
     */
    public record ReadSurfaces(boolean countEnabled, boolean filterEnabled, boolean aggregateEnabled) {

    }
}
