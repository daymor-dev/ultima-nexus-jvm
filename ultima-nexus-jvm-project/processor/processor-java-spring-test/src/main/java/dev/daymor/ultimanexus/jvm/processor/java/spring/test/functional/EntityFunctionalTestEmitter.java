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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits {@code {Entity}FT} — a {@code @SpringBootTest}
 * (RANDOM_PORT) functional test wired against a Testcontainers
 * Postgres.
 *
 * <p>
 * The generated class implements only the FT interfaces whose
 * template methods the generator can supply automatically
 * ({@code FTFindByIdTest}, {@code FTExistsByIdTest},
 * {@code FTSaveTest}, {@code FTUpdateByIdTest}, {@code FTDeleteByIdTest},
 * {@code FTFindAllTest}, {@code FTExceptionHandlerTest},
 * {@code FTDisabledOperationTest} (partial-CRUD entities), and the
 * cross-cutting headers / conditional / OpenAPI bases when their surface
 * flag is on).
 * </p>
 *
 * <p>
 * The single-resource PATCH suite ({@code FTPatchByIdTest}) is mixed
 * in automatically for an entity exposing {@code patchById} whose
 * request topology is SAME-mode and that carries a writable plain
 * {@code String} field to anchor the patch bodies on; the generator
 * synthesizes the RFC 6902 / RFC 7396 / typed bodies from that field.
 * Bulk and filtered FT interfaces remain NOT mixed in by default —
 * they require entity-specific JSON request bodies the generator
 * cannot synthesize. The user adds a hand-written subclass that
 * {@code extends {Entity}FT} and {@code implements FTBulkSaveTest,
 * FTFilteredPatchTest, ...} and supplies the JSON template methods.
 * The escape-hatch detector leaves the generator output untouched.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
public final class EntityFunctionalTestEmitter {

    /** The class-name suffix. */
    private static final String FT_SUFFIX = "FT";

    /** The loop variable the seeded rows are made unique by. */
    private static final String INDEX_VARIABLE = "index";

    /** The suite's count of the rows it has persisted through {@code createAndPersistEntityReturningIdPath}. */
    private static final String PERSISTED_ROWS = "persistedRows";

    /** The index of the row being persisted. */
    private static final String PERSISTED_ROW = "row";

    /** Suffix of the generated Spring Data repository type / bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Call to the entity's test-data builder factory. */
    private static final String BUILDER_CALL = "$T.a$L()";

    /** Codegen literal for a delegating {@code return} statement. */
    private static final String RETURN_S = "return $S";

    /** Codegen literal returning a pre-built expression literal. */
    private static final String RETURN_L = "return $L";

    /** Codegen literal returning {@code false}. */
    private static final String RETURN_FALSE = "return false";

    /** Local-variable name for the persisted entity in the no-save persistence branch. */
    private static final String ENTITY_VAR = "entity";

    /** Codegen literal for a bounded index-based for-loop opening line. */
    private static final String INDEX_LOOP_OPEN = "for (int index = 0; index < count; index++)";

    /** Name of the client field the generated test binds and hands to the mixins. */
    private static final String CLIENT_FIELD = "client";

    /** {@code @Import} {@code value}-style member name. */
    private static final String VALUE_MEMBER = "value";

    private EntityFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the functional test class.
     *
     * @param  metadata             the entity metadata
     * @param  surfaceFlags         the resolved surface flags
     * @param  queryConfig          the resolved query block
     * @param  processorName        the {@code @Generated} value
     * @param  profile              the resolved test profile
     * @param  securityRoles        the resolved {@code @Secured} role names
     * @param  plans                the resolved read-side seed recipes
     *                              (aggregate group values, searchable text
     *                              field, ...), each {@code null} when its
     *                              capability does not apply
     * @param  compositeKey         the embedded-key shape when the wire id is an
     *                              {@code @EmbeddedId} object, or {@code null} for a
     *                              flat id
     * @param  flatStronglyTypedKey the single-component strongly-typed shape
     *                              when the wire id is the flat inner value, or
     *                              {@code null}
     * @param  asyncConfig          the resolved {@code @Async} configuration
     *                              driving the {@code 202 Accepted}
     *                              write-operation assertions
     * @param  capabilities         the resolved entity-level capability
     *                              annotations the mixins gate on
     * @param  jooqSeeding          how a jOOQ-persisted entity is seeded
     * @return                      the file, or {@code null} when no
     *                              FT surface applies
     */
    @SuppressWarnings({
        "checkstyle:ParameterNumber", "PMD.ExcessiveParameterList"
    })
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags surfaceFlags, final QueryConfig queryConfig,
        final String processorName, final GenerateTestsConfig.TestProfileConfig profile,
        final SecurityRolesResolver.SecurityRoles securityRoles, final ReadSidePlans plans,
        @Nullable final CompositeKeyTestInfo compositeKey, @Nullable final CompositeKeyTestInfo flatStronglyTypedKey,
        final AsyncConfig asyncConfig, final FtCapabilityConfigs capabilities, final JooqSeeding jooqSeeding) {

        final String jooqTablesPackage = jooqSeeding.tablesPackage();
        final ClassName seedEntityMapper = jooqSeeding.entityMapper();

        if (!surfaceFlags.hasAnyFunctionalSurface() || !seedsItsParent(metadata)) {

            return null;
        }
        final String className = metadata.entitySimpleName() + FT_SUFFIX;
        final ClassName entityType = metadata.entityTypeName();
        final boolean jooq = metadata.adapterPlan().hasJooqOutput();
        // jOOQ and Spring Data JDBC both replace the JPA repository with the generated output port,
        // so a test seeds through that bean rather than a repository that is never generated.
        final boolean outputPortSeeded = jooq || metadata.adapterPlan().hasJdbcOutput();
        // A store-free entity's writes are fulfilled by a side effect, not a database, so it has no
        // repository to seed through and no tables to clean. Its functional test seeds through the
        // application's own POST endpoint — the only way the running application creates one.
        final boolean storeFree = !metadata.adapterPlan().hasRelationalStore();
        // A reactive entity persists over R2DBC: it has real rows, but no JPA entity manager and no
        // blocking repository bean, so a test writes to its store only by calling the application.
        final boolean seededOverHttp = metadata.adapterPlan().seededOverHttp();
        final ClassName repositoryType = ClassName.get(entityType.packageName(),
            metadata.entitySimpleName() + seedBeanSuffix(queryConfig, outputPortSeeded));
        final ClassName builderType
            = ClassName.get(entityType.packageName(), metadata.entitySimpleName() + "TestDataBuilder");

        final boolean reactive = metadata.adapterPlan().hasReactiveRestInput();
        // The reactive controller publishes the CRUD operations, a filtered count and the grouped
        // aggregate, so the test asserts that surface and no more — the rest is served by the servlet
        // stack alone.
        final ControllerSurfaceFlags flags = surfaceFlags.servedBy(metadata.adapterPlan());
        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Functional test for {@link $T} routed through the HTTP stack.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(FtClassAnnotations.springBootTest(metadata))
            .addAnnotation(SecuredAccessMethods.importAnnotation(flags, securityRoles, VALUE_MEMBER,
                FtClassAnnotations.extraImportConfigs(metadata, flags, plans, capabilities), ownership))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterfaces(FtSuiteSelection.interfaces(metadata, flags, queryConfig, plans, asyncConfig,
                capabilities, securityRoles));

        if (!reactive) {

            typeBuilder.addAnnotation(SpringTestClassNames.AUTO_CONFIGURE_REST_TEST_CLIENT);
        }

        final AnnotationSpec propertySource
            = FtClassAnnotations.testPropertySource(metadata, flags, securityRoles, ownership);

        if (propertySource != null) {

            typeBuilder.addAnnotation(propertySource);
        }
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        addAutowiredFields(typeBuilder, metadata, flags, repositoryType,
            new StoreShape(jooq, storeFree || seededOverHttp, reactive), seedEntityMapper,
            SecuredAccessMethods.needsToken(flags, securityRoles, ownership));

        if (FtMixinGates.eventsApply(metadata, flags, capabilities.events())) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.FT_EVENT_RECORDER, "eventRecorder"));
        }

        addTenantBinding(typeBuilder, metadata, flags, securityRoles);

        if (FtRelationSeeding.cleansRelatedRows(metadata, flags, queryConfig, plans)) {

            typeBuilder.addMethod(FtStoreCleanup.relatedStoreAccessMethod(metadata, jooqTablesPackage));
        } else {

            typeBuilder.addMethod(FtStoreCleanup.storeAccessMethod(metadata, jooqTablesPackage));
        }

        typeBuilder.addMethod(getBasePathMethod(EmitterSupport.apiPath(metadata.restPath())));

        addSurfaceMethods(typeBuilder, metadata, flags, queryConfig, builderType, securityRoles, plans,
            new KeyShapes(compositeKey, flatStronglyTypedKey),
            new LinkSeedShape(jooq, jooqTablesPackage, seedEntityMapper != null, seededOverHttp));
        FtCapabilityHooks.addAll(typeBuilder, metadata, flags, queryConfig, capabilities, asyncConfig,
            new SeedTarget(FtStoreSeeding.of(metadata, jooqTablesPackage), seedEntityMapper != null));

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    // Under the claim resolver every token names the tenant, so a suite outside any tenant still needs the
    // tenant source to mint one; and the isolation suites act as the other tenant through its token.
    private static void addTenantBinding(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        TenantTestBinding.addHttpTenantSource(typeBuilder, metadata, securityRoles);

        if (TenantTestBinding.applies(metadata)) {

            TenantTestBinding.addContextBinding(typeBuilder);
            typeBuilder.addMethod(TenantTestBinding.bindThenCleanBeforeEach());
            typeBuilder.addMethod(TenantTestBinding.tenantGetClient(CLIENT_FIELD, securityRoles.tenantResolver()));
        } else {

            typeBuilder.addMethod(EmitterSupport.cleanDatabaseBeforeEach());
            typeBuilder.addMethod(getClientMethod());
        }

        if (!TenantIsolationSuites.interfaces(metadata, flags).isEmpty()) {

            if (securityRoles.tenantFromToken()) {

                typeBuilder.addMethod(CallerTokens.requestClientAsTenantMethod());
            }

            if (!metadata.tenantScope().emitsDiscriminatorColumn()) {

                typeBuilder.addMethod(TenantTestBinding.provisionedOtherTenant());
                typeBuilder.addMethod(TenantTestBinding.provisionedOwningTenant());
            }
        }
    }

    /**
     * Adds the autowired collaborators the generated functional test needs.
     *
     * @param typeBuilder      the class under construction.
     * @param metadata         the entity metadata.
     * @param flags            the resolved surface flags.
     * @param repositoryType   the generated repository type, when the entity has one.
     * @param shape            the entity's store shape.
     * @param seedEntityMapper the entity mapper a jOOQ-seeded test maps its
     *                         seed through, or {@code null}.
     * @param needsToken       whether requests must carry a bearer token.
     */
    private static void addAutowiredFields(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final ClassName repositoryType, final StoreShape shape, @Nullable final ClassName seedEntityMapper,
        final boolean needsToken) {

        final boolean jooq = shape.jooq();
        final boolean storeFree = shape.storeFree();
        final boolean reactive = shape.reactive();

        if (reactive) {

            // A reactive server publishes no RestTestClient bean, so the client is bound to the
            // random port by hand — the same way a hand-written WebFlux test does it.
            typeBuilder.addField(FieldSpec.builder(TypeName.INT, "port", Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.LOCAL_SERVER_PORT)
                .addJavadoc("The randomly assigned reactive server port.\n")
                .build());
            typeBuilder.addField(FieldSpec.builder(SpringTestClassNames.WEB_TEST_CLIENT, CLIENT_FIELD, Modifier.PRIVATE)
                .addJavadoc("The reactive test client bound to the running server.\n")
                .build());
            typeBuilder.addMethod(MethodSpec.methodBuilder("bindReactiveClient")
                .addAnnotation(SpringTestClassNames.JUNIT_BEFORE_EACH)
                .addModifiers(Modifier.PUBLIC)
                .addStatement("client = $T.bindToServer().baseUrl($S + port).build()",
                    SpringTestClassNames.WEB_TEST_CLIENT, "http://localhost:")
                .build());
        } else {

            typeBuilder.addField(autowiredField(SpringTestClassNames.REST_TEST_CLIENT, CLIENT_FIELD));
        }

        if (FtStoreCleanup.cleansThroughEntityManagerFactory(metadata)) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.ENTITY_MANAGER_FACTORY, "emf"));
        }

        if (!storeFree) {

            typeBuilder.addField(autowiredField(repositoryType, repositoryFieldName(metadata.entitySimpleName())));
        }

        JooqTestFields.addTo(typeBuilder, jooq, seedEntityMapper);

        if (metadata.adapterPlan().hasR2dbcOutput()) {

            // The reactive entity is seeded over HTTP when it serves a create, but its table still has to be
            // truncated between tests — and seeded directly when it serves none — and the template is the
            // reactive stack's way in.
            typeBuilder.addField(autowiredField(StoreClassNames.R2DBC_ENTITY_TEMPLATE, "r2dbcTemplate"));
        }

        FtRelationSeeding.addJdbcOperations(typeBuilder, metadata);

        if (metadata.adapterPlan().hasJdbcOutput()) {

            // The JDBC entity seeds through its output port, but the table still has to be truncated
            // between tests, and the aggregate template is the blocking stack's way in.
            typeBuilder.addField(autowiredField(StoreClassNames.JDBC_AGGREGATE_TEMPLATE, "jdbcTemplate"));
        }

        if (needsToken) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.JWT_TEST_FACTORY, "jwtTestFactory"));
        }

        if (ObservabilityAccessMethods.applies(metadata, flags)) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.TEST_OBSERVATION_REGISTRY, "registry"));
        }
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private static void addSurfaceMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final ClassName builderType,
        final SecurityRolesResolver.SecurityRoles securityRoles, final ReadSidePlans plans, final KeyShapes keys,
        final LinkSeedShape linkSeed) {

        final boolean mapSeed = linkSeed.mapSeed();
        final CompositeKeyTestInfo compositeKey = keys.compositeKey();
        final FtStoreSeeding.Store store = FtStoreSeeding.of(metadata, linkSeed.tablesPackage());

        if (needsIdPathMethods(metadata, flags)) {

            if (!UniqueSeedFields.of(metadata).isEmpty()) {

                typeBuilder.addField(FieldSpec.builder(int.class, PERSISTED_ROWS, Modifier.PRIVATE).build());
            }
            typeBuilder.addMethod(createAndPersistEntityReturningIdPathMethod(builderType, metadata,
                flags.writes().hasSave(), keys, new SeedShape(!metadata.adapterPlan().hasRelationalStore(),
                    metadata.adapterPlan().seededOverHttp(), mapSeed),
                store));
            typeBuilder.addMethod(getNonExistentIdPathMethod(compositeKey));
        }

        addRequestBodyMethods(typeBuilder, metadata, flags, keys);
        BusinessKeyAccessMethods.addAll(typeBuilder, metadata, flags);

        addSeedMethods(typeBuilder, metadata, flags, builderType, keys, mapSeed, store);
        addUncountedTotals(typeBuilder, metadata, flags, queryConfig);

        if (flags.behaviour().isCached()) {

            typeBuilder.addMethod(getCachedEntityPathMethod(EmitterSupport.apiPath(metadata.restPath())));
            CacheAccessMethods.addAll(typeBuilder, flags);
        }

        ConditionalRequestAccessMethods.addAll(typeBuilder, metadata, flags, linkSeed);

        FtAuthenticationWiring.addTo(typeBuilder, metadata, flags, securityRoles);
        HateoasAccessMethods.addAll(typeBuilder, flags);
        HateoasRelationshipLinkAccessMethods.addAll(typeBuilder, metadata, flags, plans.relations().hateoasRelLink(),
            store);
        CorsAccessMethods.addAll(typeBuilder, plans.cors());
        OpenApiDeprecationAccessMethods.addAll(typeBuilder, metadata, flags);
        OpenApiVaryAccessMethods.addAll(typeBuilder, metadata, flags);
        OpenApiStatusMatrixAccessMethods.addAll(typeBuilder, metadata, flags);
        ExceptionHandlerAccessMethods.addAll(typeBuilder, flags);
        DisabledOperationAccessMethods.addAll(typeBuilder, flags);
        IdempotencyAccessMethods.addAll(typeBuilder, metadata, flags);
        FilterableAccessMethods.addAll(typeBuilder, metadata, flags, queryConfig, new SeedTarget(store, mapSeed));
        AggregateAccessMethods.addAll(typeBuilder, metadata, flags, plans.aggregate(), store);
        FullTextSearchAccessMethods.addAll(typeBuilder, metadata, flags, plans.search(),
            new SeedTarget(store, mapSeed));
        OnTheFlyFieldsAccessMethods.addAll(typeBuilder, metadata, flags);
        ProjectionAccessMethods.addAll(typeBuilder, metadata, flags, plans.projections());
        ExpandAccessMethods.addAll(typeBuilder, metadata, flags);
        CountAccessMethods.addAll(typeBuilder, metadata, flags);
        ObservabilityAccessMethods.addAll(typeBuilder, metadata, flags);
        RateLimitAccessMethods.addAll(typeBuilder, metadata, flags);
        RelationshipLinkAccessMethods.addAll(typeBuilder, metadata, linkSeed);
        SubResourceAccessMethods.addAll(typeBuilder, metadata, flags, queryConfig, linkSeed);
        SubResourceAccessMethods.addInverseLink(typeBuilder, metadata, flags, queryConfig);
        ChildrenCreationAccessMethods.addAll(typeBuilder, metadata, plans.relations().childrenCreation());
        RelationshipTraversalAccessMethods.addAll(typeBuilder, metadata, flags, queryConfig, plans.relations(), store);
        RelationshipPatchAccessMethods.addAll(typeBuilder, metadata, flags, store);
        PatchAccessMethods.addAll(typeBuilder, metadata, flags);
        PatchStrategyAccessMethods.addAll(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyAccessMethods.addCollectionOps(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyAccessMethods.addPreconditionOps(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyExtraAccessMethods.addMoveCopyOps(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyExtraAccessMethods.addEmbeddableWholeOps(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyExtraAccessMethods.addRelationshipRejection(typeBuilder, metadata, flags, plans.patchStrategy());
        PatchStrategyExtraAccessMethods.addNestedCollectionOps(typeBuilder, metadata, flags, plans.patchStrategy());
        SplitDtoAccessMethods.addAll(typeBuilder, metadata, flags, plans.splitDto());
        BulkSaveAccessMethods.addAll(typeBuilder, metadata, flags);
        BulkUpdateAccessMethods.addAll(typeBuilder, metadata, flags, new SeedTarget(store, mapSeed));
        BulkPatchAccessMethods.addAll(typeBuilder, metadata, flags, new SeedTarget(store, mapSeed));
        BulkDeleteAccessMethods.addAll(typeBuilder, metadata, flags);
        FilteredWriteAccessMethods.addAll(typeBuilder, metadata, flags, queryConfig, new SeedTarget(store, mapSeed));
        ActionAccessMethods.addAll(typeBuilder, metadata, flags);
        WriteContractSuites.addAll(typeBuilder, metadata, flags);
    }

    /**
     * Adds the seeding and sort-field methods a raw find-all needs.
     *
     * @param typeBuilder the test class under construction.
     * @param metadata    the entity metadata.
     * @param flags       the controller surface flags.
     * @param builderType the test-data builder type.
     * @param keys        the composite-key shapes, if any.
     * @param mapSeed     whether a seed crosses the entity mapper.
     * @param store       the store a seed the API cannot make is written into.
     */
    private static void addSeedMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final ClassName builderType, final KeyShapes keys, final boolean mapSeed, final FtStoreSeeding.Store store) {

        if (!FtSuiteSelection.emitsRawFindAll(flags)) {

            return;
        }
        final CompositeKeyTestInfo embeddedKey;

        if (keys.compositeKey() == null) {

            embeddedKey = keys.flatStronglyTypedKey();
        } else {

            embeddedKey = keys.compositeKey();
        }
        typeBuilder.addMethod(seedEntitiesMethod(builderType, metadata, flags.writes().hasSave(), embeddedKey,
            new SeedTarget(store, mapSeed)));
        typeBuilder.addMethod(getSortFieldMethod(metadata));
    }

    /**
     * Tells the find-all suite that a page asked for a total carries none, when the entity cannot count.
     *
     * <p>
     * Only the reactive stack draws that line: its paged find-all counts through the count surface the
     * entity opted into and answers no total without one, where the blocking stack's repository always
     * counts.
     * </p>
     *
     * @param typeBuilder the FT class builder.
     * @param metadata    the entity metadata.
     * @param flags       the resolved surface flags.
     * @param queryConfig the resolved {@code @Queryable} block.
     */
    private static void addUncountedTotals(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig) {

        if (!FtSuiteSelection.emitsRawFindAll(flags)
            || !metadata.adapterPlan().hasReactiveRestInput()
            || QuerySurfaces.of(metadata, queryConfig).counted()) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder("servesTotals")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addStatement(RETURN_FALSE)
            .build());
    }

    /**
     * Adds the request bodies the write suites send: a create body, a
     * replacement body, and — for an entity with required references — the
     * helper naming a stored parent in each.
     *
     * @param typeBuilder the FT class builder.
     * @param metadata    the entity metadata.
     * @param flags       the resolved surface flags.
     * @param keys        the entity's key shapes.
     */
    private static void addRequestBodyMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final KeyShapes keys) {

        if (flags.writes().hasSave() || flags.writes().hasUpdateById()) {

            typeBuilder.addMethod(
                FtRequestBodyEmitter.validInputJsonMethod(metadata, keys.compositeKey(), keys.flatStronglyTypedKey()));

            if (RequiredParents.apply(metadata)) {

                typeBuilder.addMethod(FtRequestBodyEmitter.parentReferencesMethod(metadata));
            }
            OwnedParentAccessMethods.addAll(typeBuilder, metadata);
        }

        if (flags.writes().hasUpdateById()) {

            typeBuilder.addMethod(FtRequestBodyEmitter.validUpdateInputJsonMethod(metadata, keys.compositeKey()));
        }
    }

    private static boolean needsIdPathMethods(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.reads().hasFindById()
            || flags.reads().hasExistsById()
            || flags.writes().hasUpdateById()
            || flags.writes().hasPatchById()
            || flags.writes().hasDeleteById()
            || ActionAccessMethods.needsTargetPersistence(metadata, flags);
    }

    // An entity owned through a parent is only reachable once it hangs on a parent the suite's subject owns. The suite
    // stores one through the entity manager (JPA) or the parent's own endpoint (a store seeded over HTTP); the other
    // stores seed through paths that cannot name one, so such an entity gets no generated functional suite.
    private static boolean seedsItsParent(final EntityMetadata metadata) {

        return !metadata.ownership().derived()
            || RequiredParents.apply(metadata)
            || OwnedParentAccessMethods.appliesTo(metadata);
    }

    private static MethodSpec getCachedEntityPathMethod(final String basePath) {

        return MethodSpec.methodBuilder("getCachedEntityPath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, basePath)
            .build();
    }

    private static MethodSpec seedEntitiesMethod(
        final ClassName builderType, final EntityMetadata metadata, final boolean hasSave,
        @Nullable final CompositeKeyTestInfo embeddedKey, final SeedTarget target) {

        final String simpleName = metadata.entitySimpleName();
        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedEntities")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(int.class, "count", Modifier.FINAL);

        final CodeBlock built = seededEntityExpression(builderType, simpleName, embeddedKey);

        if (!hasSave) {

            // The application creates no row, so every row goes straight into the store the suite cleans.
            method.beginControlFlow(INDEX_LOOP_OPEN);
            FtStoreSeeding.storeAll(method, target.store(), List
                .of(FtStoreSeeding.Row.of(metadata, SeedExpression.withStoredParents(built, builderType, metadata))));
            return method.endControlFlow().build();
        }

        if (metadata.adapterPlan().seededOverHttp()) {

            // The store is only reachable through the application, so each row is a real POST. The
            // body is made distinct per iteration when the entity has a unique field: posting one
            // constant body N times can only succeed once, and the constraint violation would be
            // reported against whichever pagination assertion read the short collection.
            final CodeBlock seedBody = SeedRequestBody.of(metadata, INDEX_VARIABLE);

            method.beginControlFlow(INDEX_LOOP_OPEN)
                .addStatement(
                    "requestClient().post().uri(getBasePath()).contentType($T.APPLICATION_JSON)"
                        + ".body($L).exchange().expectStatus().is2xxSuccessful()",
                    SpringTestClassNames.MEDIA_TYPE, seedBody)
                .endControlFlow();

            // Each POST returns before the reactive write's commit is guaranteed visible to a fresh
            // pooled connection, so poll the read side until every seeded row is queryable. Without
            // this barrier a find-all/cursor assertion can read the collection mid-commit and see
            // fewer rows than were seeded.
            return method
                .addStatement(
                    "$T.await().atMost($T.ofSeconds(10)).pollInterval($T.ofMillis(50)).untilAsserted(() -> "
                        + "requestClient().get().uri(getBasePath() + $S + count).exchange().expectStatus().isOk()"
                        + ".expectBody().jsonPath($S).isEqualTo(count))",
                    SpringTestClassNames.AWAITILITY, SpringTestClassNames.DURATION, SpringTestClassNames.DURATION,
                    "?page=1&size=", "$.content.length()")
                .build();
        }
        return method.beginControlFlow(INDEX_LOOP_OPEN)
            .addStatement("$N.save($L)", repositoryFieldName(simpleName),
                SeedExpression.mapIfNeeded(SeedExpression.withStoredParents(built, builderType, metadata),
                    target.mapSeed()))
            .endControlFlow()
            .build();
    }

    /**
     * Builds the per-iteration seed entity: the builder's row for the loop
     * index, whose unique fields are distinct per index, with a client-supplied
     * {@code @EmbeddedId} varied by the same index.
     *
     * @param  builderType the test-data builder type
     * @param  simpleName  the entity simple name
     * @param  embeddedKey the client-supplied {@code @EmbeddedId} shape
     *                     whose id is varied per loop index, or
     *                     {@code null} for a server-generated id
     * @return             the seed-entity expression
     */
    private static CodeBlock seededEntityExpression(
        final ClassName builderType, final String simpleName, @Nullable final CompositeKeyTestInfo embeddedKey) {

        final CodeBlock row = SeedRows.entity(builderType, simpleName, CodeBlock.of("$N", INDEX_VARIABLE));

        if (embeddedKey == null) {

            return row;
        }
        // A client-supplied @EmbeddedId must be unique per seeded row, or every iteration upserts the same primary
        // key and only one row survives.
        return CodeBlock.of("$L.toBuilder().id($L).build()", row,
            CompositeKeyTestSupport.indexedIdExpression(embeddedKey, INDEX_VARIABLE));
    }

    private static MethodSpec getSortFieldMethod(final EntityMetadata metadata) {

        final String sortField = pickSortableProperty(metadata);

        return MethodSpec.methodBuilder("getSortField")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, sortField)
            .build();
    }

    private static String pickSortableProperty(final EntityMetadata metadata) {

        final String field = EmitterFields.firstPlainStringField(metadata);

        if (field == null) {

            return "id";
        }
        return field;
    }

    private static FieldSpec autowiredField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    /**
     * Names the autowired repository field after the generated
     * repository bean ({@code companyRepository}) rather than a
     * generic {@code repository}. When an application declares extra
     * repositories that extend the generated one, several beans match
     * the generated repository type; naming the field after the bean
     * lets Spring resolve the injection by name instead of failing on
     * the ambiguous by-type match.
     *
     * @param  simpleName the entity simple name
     * @return            the repository field name
     */
    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }

    /**
     * Returns the class-name suffix of the bean the functional test
     * autowires for seeding. The FT seeds data through {@code save},
     * a write operation, so a CQRS entity binds the write repository and
     * a jOOQ entity binds its generated {@code OutputPort} (which carries
     * the same {@code save}); the field name stays
     * {@code {entity}Repository} and resolves by type.
     *
     * @param  queryConfig      the resolved query configuration.
     * @param  outputPortSeeded whether the entity's writes go through the
     *                          generated output port rather than a Spring
     *                          Data repository.
     * @return                  {@code "OutputPort"} for a store whose writes
     *                          go through the generated output port (jOOQ,
     *                          Spring Data JDBC), {@code "WriteRepository"}
     *                          when the entity opts into CQRS, otherwise
     *                          {@code "Repository"}.
     */
    private static String seedBeanSuffix(final QueryConfig queryConfig, final boolean outputPortSeeded) {

        if (outputPortSeeded) {

            return "OutputPort";
        }

        if (queryConfig.cqrsEnabled()) {

            return "Write" + REPOSITORY_SUFFIX;
        }
        return REPOSITORY_SUFFIX;
    }

    private static MethodSpec getClientMethod() {

        return MethodSpec.methodBuilder("getClient")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addStatement("return $T.of(client)", SpringTestClassNames.HTTP_TEST_CLIENTS)
            .build();
    }

    private static MethodSpec getBasePathMethod(final String basePath) {

        return MethodSpec.methodBuilder("getBasePath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, basePath)
            .build();
    }

    private static MethodSpec createAndPersistEntityReturningIdPathMethod(
        final ClassName builderType, final EntityMetadata metadata, final boolean hasSave, final KeyShapes keys,
        final SeedShape seed, final FtStoreSeeding.Store store) {

        final String simpleName = metadata.entitySimpleName();

        final MethodSpec.Builder method = MethodSpec.methodBuilder("createAndPersistEntityReturningIdPath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);
        final String idPathExpression = idPathExpression(keys.compositeKey(), keys.flatStronglyTypedKey());
        final boolean varied = !UniqueSeedFields.of(metadata).isEmpty() && !seed.storeFree();
        final CodeBlock sample
            = SeedExpression.withStoredParents(persistedRow(builderType, simpleName, varied), builderType, metadata);

        if (varied) {

            method.addStatement("final int $N = $N++", PERSISTED_ROW, PERSISTED_ROWS);
        }

        if (seed.storeFree()) {

            // The application persists nothing: its update and delete handlers forward the id to a
            // side effect without ever reading it back. Seeding therefore means naming an id, not
            // storing a row — any id the path accepts drives the same code the application runs.
            method.addStatement(storeFreeIdPathStatement(keys.compositeKey(), keys.flatStronglyTypedKey()));
        } else if (hasSave && seed.seededOverHttp()) {

            // The store is only reachable through the application: POST the entity and read the id
            // the application assigned it straight back out of the response body.
            return ReactiveSeeds.postAndReadIdPath(method, persistedBody(metadata, varied));
        } else if (hasSave) {

            method
                .addStatement("final var $L = $N.save($L)", ENTITY_VAR, repositoryFieldName(simpleName),
                    SeedExpression.mapIfNeeded(sample, seed.mapSeed()))
                .addStatement(RETURN_L, idPathExpression);
        } else {

            // The application creates no row, so the row goes straight into the store the suite cleans.
            FtStoreSeeding.storeAs(method, store, ENTITY_VAR, FtStoreSeeding.Row.of(metadata, sample));
            method.addStatement(RETURN_L, idPathExpression);
        }
        return method.build();
    }

    // A test may persist several rows (a row and its neighbour): each call after the first is a row of its own, so a
    // unique field never repeats. The first stays the plain sample, the row every other part of the suite
    // (the request bodies, a business-key lookup) describes.
    private static CodeBlock persistedRow(final ClassName builderType, final String simpleName, final boolean varied) {

        final CodeBlock sample = CodeBlock.of(BUILDER_CALL, builderType, simpleName);

        if (!varied) {

            return sample;
        }
        return CodeBlock.of("($N == 0 ? $L : $L)", PERSISTED_ROW, sample,
            SeedRows.entity(builderType, simpleName, CodeBlock.of("$N", PERSISTED_ROW)));
    }

    private static CodeBlock persistedBody(final EntityMetadata metadata, final boolean varied) {

        final CodeBlock sample = CodeBlock.of("getValidInputJson()");

        if (!varied) {

            return sample;
        }
        return CodeBlock.of("$N == 0 ? $L : $L", PERSISTED_ROW, sample,
            OwnedParentAccessMethods.named(metadata, SeedRows.body(metadata, PERSISTED_ROW)));
    }

    private static String idPathExpression(
        @Nullable final CompositeKeyTestInfo compositeKey, @Nullable final CompositeKeyTestInfo flatStronglyTypedKey) {

        if (compositeKey != null) {

            return '"' + CompositeKeyTestSupport.canonicalPathSegment(compositeKey) + '"';
        }

        if (flatStronglyTypedKey != null) {

            // The entity id is an embeddable wrapper; the wire / path id is the
            // single inner value's deterministic sample (matching the builder).
            return '"' + CompositeKeyTestSupport.canonicalPathSegment(flatStronglyTypedKey) + '"';
        }
        return ENTITY_VAR + ".getId().toString()";
    }

    /**
     * Builds the {@code return} statement a store-free entity's seed helper uses.
     *
     * @param  compositeKey         the composite-key sample, when the entity has one.
     * @param  flatStronglyTypedKey the strongly-typed-key sample, when the entity has one.
     * @return                      the statement naming an id the path accepts.
     */
    private static CodeBlock storeFreeIdPathStatement(
        @Nullable final CompositeKeyTestInfo compositeKey, @Nullable final CompositeKeyTestInfo flatStronglyTypedKey) {

        if (compositeKey != null || flatStronglyTypedKey != null) {

            return CodeBlock.of(RETURN_L, idPathExpression(compositeKey, flatStronglyTypedKey));
        }
        return CodeBlock.of("return $T.randomUUID().toString()", SpringTestClassNames.UUID);
    }

    private static MethodSpec getNonExistentIdPathMethod(@Nullable final CompositeKeyTestInfo compositeKey) {

        final String path;

        if (compositeKey != null) {

            path = CompositeKeyTestSupport.absentPathSegment(compositeKey);
        } else {

            path = "00000000-0000-0000-0000-000000000000";
        }
        return MethodSpec.methodBuilder("getNonExistentIdPath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, path)
            .build();
    }
}
