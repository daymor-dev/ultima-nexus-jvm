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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.ClassNaming;
import dev.daymor.ultimanexus.jvm.processor.common.CrudApiInfo;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TypeHierarchy;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.SourceActionResolver;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.SourceEventsConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.SourceFeatureFlagReader;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaResolver;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationshipResolver;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceQueryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RestPathResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceCrudSurfaceReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityPackageReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePatchInfoReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePersistenceConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.NeutralTableShape;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.SourceStateMachineResolver;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Minimal {@link EntityMetadata} resolver tuned for the test
 * processor's needs.
 *
 * <p>
 * The CRUD processor's full {@code EntityMetadata} resolver
 * carries ~250 lines of source covering value-object extraction,
 * parent-link discovery, embeddable scanning, and DTO topology
 * resolution. The test processor only needs the metadata fields
 * its emitters touch (package, names, REST path, scalar
 * properties, ID type, CRUD operations, API meta, versioning
 * flag). This resolver builds that minimal view by reading the
 * {@code @GenerateStack} attributes via the framework's existing
 * {@code EntityConfig} / the shared annotation readers
 * helpers and skipping the DTO-topology / value-object machinery.
 * </p>
 *
 * <p>
 * Returns {@code null} when the type carries no driving annotation —
 * neither {@code @GenerateStack}, an enclosing
 * {@code @GenerateApplication}, nor a frontend-only trigger
 * ({@code @GenerateClient} / {@code @GenerateFrontend}). The test
 * processor then emits a {@code WARNING} explaining that test
 * generation is skipped (see {@code GenerateTestsProcessor}). A
 * frontend-only type resolves to a plan carrying only its present
 * adapters, so the generated suite mirrors its generated application:
 * the frontend tiers only, with no HTTP-driven functional/performance
 * tier and no persistence slice.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.ExcessiveImports", "PMD.TestClassWithoutTestCases", "PMD.CouplingBetweenObjects", "PMD.TooManyMethods"
})
public final class TestEntityMetadataResolver {

    /** FQN of the {@code @GenerateStack} annotation. */
    public static final String CRUD_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** FQN of the {@code @GenerateApplication} annotation (carries CRUD defaults for inner records). */
    public static final String APPLICATION_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** FQN of the {@code Identifiable} contract. */
    public static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** FQN of the {@code @GenerateDto} annotation. */
    public static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** FQN of the {@code @Patch} annotation. */
    public static final String PATCH_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Patch";

    /** Default entity class-name suffix. */
    public static final String DEFAULT_ENTITY_SUFFIX = "Entity";

    /** The {@code @GenerateStack(entity = @EntityConfig)} attribute name. */
    public static final String ENTITY_CONFIG_ATTR = "entity";

    /** The {@code @GenerateApplication(value = @EntityConfig)} default-config attribute name. */
    public static final String APPLICATION_DEFAULTS_ATTR = "value";

    /**
     * Package prefixes excluded from property extraction.
     *
     * <p>
     * Only Lombok annotations are excluded. The framework's own
     * annotations ({@code dev.daymor.ultimanexus.jvm.annotation.*})
     * MUST be propagated to the descriptor so the data-builder
     * emitter can detect {@code @ValueObject}-grouped properties
     * and skip the redundant setter call that would otherwise
     * reference a non-existent entity-level builder method.
     * </p>
     */
    public static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The framework {@code @BusinessKey} annotation simple name. */
    private static final String BUSINESS_KEY_SIMPLE_NAME = "BusinessKey";

    /** The {@code @GenerateDto(mode = ...)} attribute name. */
    private static final String DTO_MODE_ATTR = "mode";

    /** The {@code @GenerateDto(request = ...)} attribute name. */
    private static final String DTO_REQUEST_ATTR = "request";

    /** The {@code GenerateDtoMode.NONE} constant name — the request type is the entity, which carries the id. */
    private static final String DTO_MODE_NONE = "NONE";

    /** The {@code GenerateDtoMode.SINGLE} constant name — one combined DTO that carries the id. */
    private static final String DTO_MODE_SINGLE = "SINGLE";

    /**
     * The default {@code @GenerateDto(request)} value when none is declared. The two spellings are
     * the same {@code void.class} default seen through different front ends: javac reports the
     * primitive as {@code void}, while Kotlin declares it {@code Unit} and reports its JVM peer.
     */
    private static final Set<String> DTO_REQUEST_DEFAULTS = Set.of("void", "java.lang.Void");

    /**
     * Non-same typology marker for a request DTO that does not carry an
     * {@code id} (SPLIT mode or a custom request DTO). Only
     * {@link DtoTypology#isSame()} is consulted by the FT body emitter,
     * so the type fields are left null — mirroring
     * {@link DtoTypology#SAME}.
     */
    private static final DtoTypology REQUEST_WITHOUT_ID = new DtoTypology(false, null, null, null, null);

    private TestEntityMetadataResolver() {

        // Not instantiable
    }

    /**
     * Resolves the multi-component composite-key shape for a
     * {@code @CompositeKey} entity, or {@code null} for a single-column
     * id. Delegates to {@link TestKeyShapeResolver}.
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @return             the composite-key shape, or {@code null}
     */
    public static @Nullable
        CompositeKeyTestInfo resolveCompositeKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        return TestKeyShapeResolver.resolveCompositeKeyInfo(typeElement, env);
    }

    /**
     * Resolves the single-component strongly-typed id shape, or
     * {@code null} when the entity does not use a strongly-typed id.
     * Delegates to {@link TestKeyShapeResolver}.
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @return             the strongly-typed id shape, or {@code null}
     */
    public static @Nullable
        CompositeKeyTestInfo resolveStronglyTypedKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        return TestKeyShapeResolver.resolveStronglyTypedKeyInfo(typeElement, env);
    }

    /**
     * Resolves the persistence-layer {@code @EmbeddedId} shape, used by
     * the test-data builder and the repository integration test.
     * Delegates to {@link TestKeyShapeResolver}.
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @return             the persistence embedded-key shape, or
     *                     {@code null}
     */
    public static @Nullable
        CompositeKeyTestInfo resolvePersistenceKeyInfo(final SourceType typeElement, final SourceEnvironment env) {

        return TestKeyShapeResolver.resolvePersistenceKeyInfo(typeElement, env);
    }

    /**
     * Resolves the minimal entity metadata view, or returns
     * {@code null} when the type lacks a {@code @GenerateStack}
     * annotation (meaning the test processor cannot drive
     * non-builder generation for it).
     *
     * @param  typeElement the entity type element
     * @param  env         the active processing environment
     * @param  extensions  the vendor extensions the entity generator
     *                     applies, so the entity is read exactly as it
     *                     reads it
     * @return             the minimal metadata view, or
     *                     {@code null}
     */
    @SuppressWarnings("checkstyle:ReturnCount")
    public static @Nullable EntityMetadata resolve(
        final SourceType typeElement, final SourceEnvironment env, final EntityGenerationExtensions extensions) {

        final String resolvedAnnotation = resolveDrivingAnnotation(typeElement);

        if (resolvedAnnotation == null) {

            return null;
        }
        final SourceKind sourceKind = SourceKind.resolve(typeElement);
        final ResolvedConfig crudConfig = resolveEntityConfig(typeElement, resolvedAnnotation);

        if (!crudConfig.parentFqn().isEmpty()) {

            return null;
        }

        final String defaultPackage = typeElement.packageName();
        final String resolvedPackage
            = SourceEntityPackageReader.read(typeElement, crudConfig.packageName(), defaultPackage);

        final String resolvedSuffix;

        if (crudConfig.entitySuffix().isEmpty()) {

            resolvedSuffix = DEFAULT_ENTITY_SUFFIX;
        } else {

            resolvedSuffix = crudConfig.entitySuffix();
        }

        final String simpleName = typeElement.simpleName();
        final ClassName sourceType = typeElement.className();
        final ClassName entityType = ClassName.get(resolvedPackage, simpleName + resolvedSuffix);

        final TestKeyShapeResolver.IdShape idShape = TestKeyShapeResolver.resolveIdShape(typeElement, env, sourceKind);

        if (idShape == null) {

            return null;
        }

        final List<PropertyDescriptor> properties = SourcePropertyReader.read(typeElement, IDENTIFIABLE_FQN,
            idShape.excludedFields(), EXCLUDED_PACKAGES, extensions);

        final AdapterPlan adapterPlan = FrontendOnlyTestDetector.resolveAdapterPlan(typeElement, env);
        // Enriched exactly as the stack processor enriches it: the reader alone carries only the
        // type-level constraints, and a field-level @Unique or a single-field business key would be
        // invisible here while the generated application enforces it — so a seed loop would post the
        // same value repeatedly and fail against a constraint the suite could not see.
        // Indexes as well as constraints, and for the same reason: a UNIQUE index constrains rows exactly
        // as a UNIQUE constraint does, and is the only form that can carry a row predicate -- so an
        // entity whose name is unique per owner declares it that way. Reading only the constraints left
        // the seed loop posting one value repeatedly against a uniqueness rule it could not see.
        final PersistenceConfig persistenceConfig = SourcePersistenceConfigReader.read(typeElement)
            .withTableShape(NeutralTableShape.resolve(typeElement, env, extensions));

        // Resolve the surface exactly as the stack processor does — a store-free entity exposes only
        // its write operations, an immutable one only its reads — so the generated suites test the
        // operations the generated application actually serves.
        final CrudOperationSet operations = SourceCrudSurfaceReader.resolve(
            SourceAnnotations.readOperations(typeElement, resolvedAnnotation, "operations"), adapterPlan,
            persistenceConfig);
        final String restPath = RestPathResolver.resolve(typeElement, simpleName);
        final ApiMetaConfig apiMeta = ApiMetaResolver.resolve(typeElement);
        final RateLimitConfig rateLimit = RateLimitResolver.resolve(typeElement);
        final FeatureFlagConfig featureFlag = SourceFeatureFlagReader.read(typeElement);
        final PatchInfo patchInfo = resolvePatchInfo(typeElement, operations, env);

        // Read exactly as the stack processor reads it: a suite handed OwnershipConfig.none() for an
        // @OwnedBy entity cannot know the rows it wrote are narrowed, so it authenticates as nobody
        // and asserts against rows it can no longer see.
        final PersistenceFlags persistenceFlags
            = new PersistenceFlags(crudConfig.versioned(), crudConfig.auditable(), crudConfig.softDelete(),
                TenantScopeReader.read(typeElement), SourceOwnershipConfigReader.read(typeElement));

        final ActionCatalog actions = SourceActionResolver.resolve(typeElement, env);
        final StateMachineDescriptor stateMachine = SourceStateMachineResolver.resolve(typeElement, env);

        return new EntityMetadata(
            new ClassNaming(resolvedPackage, simpleName, sourceType, entityType, requestDtoTypology(typeElement)),
            idShape.idTypeInfo(), new PropertyCatalog(properties, List.of(), enumConstants(properties, env)),
            new CrudApiInfo(operations, restPath, patchInfo, apiMeta, rateLimit, featureFlag),
            new PersistenceInfo(NamingConventions.toSnakeCase(simpleName), sourceKind, persistenceFlags,
                InheritanceInfo.NONE, persistenceConfig),
            TypeHierarchy.NONE, dtoContext(typeElement, env), adapterPlan, resolveBusinessKey(typeElement), actions,
            stateMachine);
    }

    // Recorded here, where the enum declarations can be read, so a generated request body can send a valid
    // constant for a required enum field instead of leaving it out.
    private static Map<String, List<String>> enumConstants(
        final List<PropertyDescriptor> properties, final SourceEnvironment env) {

        final Map<String, List<String>> constants = new LinkedHashMap<>();

        for (final PropertyDescriptor property: properties) {

            if (property.isEnum() && property.type() instanceof final ClassName enumType) {

                env.findType(enumType.canonicalName())
                    .ifPresent(declaration -> constants.put(property.fieldName(), declaration.enumConstantNames()));
            }
        }
        return constants;
    }

    private static DtoContext dtoContext(final SourceType typeElement, final SourceEnvironment env) {

        final EventsConfig eventsConfig = SourceEventsConfigReader.read(typeElement, env);

        if (!eventsConfig.publishesAny()) {

            return DtoContext.DEFAULT;
        }
        return new DtoContext(DtoContext.DEFAULT.dtoConfig(), DtoContext.DEFAULT.naming(),
            DtoContext.DEFAULT.securityConfig(), DtoContext.DEFAULT.observedConfig(), DtoContext.DEFAULT.loggedConfig(),
            DtoContext.DEFAULT.cachedConfig(), eventsConfig);
    }

    private static BusinessKeyField resolveBusinessKey(final SourceType typeElement) {

        final List<BusinessKeyField.Component> components = new ArrayList<>();

        for (final SourceProperty component: typeElement.properties()) {

            if (hasAnnotation(component, BUSINESS_KEY_SIMPLE_NAME)) {

                components.add(new BusinessKeyField.Component(component.simpleName(), component.type().typeName()));
            }
        }
        return BusinessKeyField.of(components);
    }

    private static boolean hasAnnotation(final SourceProperty component, final String simpleName) {

        // Matched by simple name: the annotation is user-declared, so its package is not fixed.
        for (final SourceAnnotation annotation: component.annotations()) {

            final String qualifiedName = annotation.qualifiedName();

            if (simpleName.equals(qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1))) {

                return true;
            }
        }
        return false;
    }

    private static PatchInfo resolvePatchInfo(
        final SourceType typeElement, final CrudOperationSet operations, final SourceEnvironment env) {

        if (operations.hasPatchById()) {

            return SourcePatchInfoReader.read(typeElement, PATCH_ANNOTATION_FQN, env);
        }
        return PatchInfo.defaults();
    }

    /**
     * Resolves the request-side DTO topology so the generated FT body
     * knows whether the request type carries an {@code id}. The request
     * type carries an id (modelled here as {@link DtoTypology#SAME})
     * when {@code @GenerateDto(mode = NONE)} (the request type is the
     * entity) or {@code mode = SINGLE} (one combined DTO) is declared
     * with no custom {@code request} DTO — and, when no
     * {@code @GenerateDto} is present, only for an entity driven by
     * {@code @GenerateApplication}, whose DTO default is {@code NONE}.
     * Every other shape — an explicit or default {@code SPLIT}
     * request/response pair (a standalone {@code @GenerateStack} entity
     * defaults to {@code SPLIT}) or a custom {@code request} DTO — has a
     * request type without an id, so the generated PUT body must not
     * inject one.
     *
     * @param  typeElement the entity type element
     * @return             the request-side typology
     */
    private static DtoTypology requestDtoTypology(final SourceType typeElement) {

        final DtoTypology result;

        if (requestCarriesId(typeElement)) {

            result = DtoTypology.SAME;
        } else {

            result = REQUEST_WITHOUT_ID;
        }
        return result;
    }

    private static boolean isRequestDefault(final String request) {

        return DTO_REQUEST_DEFAULTS.stream().anyMatch(request::endsWith);
    }

    private static boolean requestCarriesId(final SourceType typeElement) {

        final Optional<SourceAnnotation> dto = typeElement.annotation(GENERATE_DTO_FQN);

        if (dto.isEmpty()) {

            return isUnderApplication(typeElement);
        }
        final String request = dto.get().classValue(DTO_REQUEST_ATTR).orElse("");

        if (!request.isEmpty() && !isRequestDefault(request)) {

            return false;
        }
        final String mode = dto.get().enumValue(DTO_MODE_ATTR).orElse("");
        return DTO_MODE_NONE.equals(mode) || DTO_MODE_SINGLE.equals(mode);
    }

    /**
     * Returns whether the entity is in {@code NONE} DTO mode — the
     * boundary domain model is the entity itself, so its write output
     * port is named {@code {Entity}OutputPort} rather than
     * {@code {Entity}PersistenceAdapter}. An entity with no
     * {@code @GenerateDto} that is nested under {@code @GenerateApplication}
     * inherits the {@code NONE} default.
     *
     * @param  typeElement the entity type element
     * @return             {@code true} in {@code NONE} mode
     */
    public static boolean isNoneDtoMode(final SourceType typeElement) {

        final Optional<SourceAnnotation> dto = typeElement.annotation(GENERATE_DTO_FQN);

        if (dto.isEmpty()) {

            return isUnderApplication(typeElement);
        }
        return DTO_MODE_NONE.equals(dto.get().enumValue(DTO_MODE_ATTR).orElse(""));
    }

    /**
     * Resolves the {@link QueryConfig} block for the entity, including
     * the inverse-relationship filter paths contributed by the owning
     * sides scanned across the round.
     *
     * @param  typeElement     the entity type element
     * @param  metadata        the resolved entity metadata
     * @param  inverseResolver the round's inverse-relationship graph, so
     *                         the entity gains the {@code <inverse>.*}
     *                         filter components an owning {@code @ManyToOne}
     *                         declares against it
     * @param  extensions      the vendor extensions the entity generator
     *                         applies, so the query surface is read
     *                         exactly as it reads it
     * @return                 the resolved query config (possibly
     *                         {@link QueryConfig#disabled()})
     */
    public static QueryConfig resolveQuery(
        final SourceType typeElement, final EntityMetadata metadata,
        final SourceInverseRelationshipResolver inverseResolver, final EntityGenerationExtensions extensions) {

        return SourceQueryConfigResolver.resolve(typeElement, metadata.packageName(), metadata.entitySimpleName(),
            extensions, inverseResolver);
    }

    /**
     * Detects whether the entity is a child in a JPA single-table
     * (or joined / table-per-class) inheritance hierarchy — i.e.
     * its {@code @EntityConfig(inheritance = @InheritanceConfig(parent = ...))}
     * attribute is populated.
     *
     * <p>
     * Inheritance children share their parent's controller,
     * repository and service. The framework therefore emits no
     * per-child Spring layer artefacts, and the test processor
     * cannot generate per-child slice / FT tests against
     * non-existent classes.
     * </p>
     *
     * @param  typeElement the entity type element
     * @return             {@code true} when the entity is an
     *                     inheritance child
     */
    public static boolean isInheritanceChild(final SourceType typeElement) {

        final String resolvedAnnotation = resolveDrivingAnnotation(typeElement);

        if (resolvedAnnotation == null) {

            return false;
        }
        final ResolvedConfig crudConfig
            = SourceEntityConfigReader.read(typeElement, resolvedAnnotation, ENTITY_CONFIG_ATTR);
        return !crudConfig.parentFqn().isEmpty();
    }

    private static @Nullable String resolveDrivingAnnotation(final SourceType typeElement) {

        // A frontend-only entity carries no @GenerateStack, so its persistence/naming defaults come from
        // an absent @GenerateStack — EntityConfig.read yields the same DEFAULTS the stack processor
        // uses on this path. Its adapter plan is read present-only (see FrontendOnlyTestDetector) so no
        // REST/JPA is synthesised and only the frontend tiers are generated.
        if (typeElement.hasAnnotation(CRUD_ANNOTATION_FQN) || FrontendOnlyTestDetector.isFrontendOnly(typeElement)) {

            return CRUD_ANNOTATION_FQN;
        }

        if (typeElement.enclosingType().filter(t -> t.hasAnnotation(APPLICATION_ANNOTATION_FQN)).isPresent()) {

            return APPLICATION_ANNOTATION_FQN;
        }
        return null;
    }

    /**
     * Resolves the entity's {@code @EntityConfig} — the source of the
     * versioned / auditable / soft-delete persistence flags. A
     * {@code @GenerateStack} entity carries its own
     * {@code entity = @EntityConfig}. An entity driven by an enclosing
     * {@code @GenerateApplication} (with no own {@code @GenerateStack})
     * inherits the application's {@code value = @EntityConfig} defaults,
     * which live on the enclosing type — so the config must be read from
     * the enclosing element, not the inner record.
     *
     * @param  typeElement        the entity type element
     * @param  resolvedAnnotation the driving-annotation FQN
     * @return                    the resolved entity config
     */
    private static ResolvedConfig resolveEntityConfig(final SourceType typeElement, final String resolvedAnnotation) {

        final Optional<SourceType> enclosingType = typeElement.enclosingType();

        if (APPLICATION_ANNOTATION_FQN.equals(resolvedAnnotation) && enclosingType.isPresent()) {

            return SourceEntityConfigReader.read(enclosingType.get(), APPLICATION_ANNOTATION_FQN,
                APPLICATION_DEFAULTS_ATTR);
        }
        return SourceEntityConfigReader.read(typeElement, resolvedAnnotation, ENTITY_CONFIG_ATTR);
    }

    /**
     * Walks the enclosing types looking for {@code @GenerateApplication}.
     * An entity anywhere under it inherits the application's DTO default
     * of {@code NONE} (the entity is its own request/response type), even
     * when it carries its own {@code @GenerateStack}; a truly standalone
     * {@code @GenerateStack} entity defaults to {@code SPLIT} instead.
     *
     * @param  typeElement the entity type element
     * @return             {@code true} when enclosed by {@code @GenerateApplication}
     */
    private static boolean isUnderApplication(final SourceType typeElement) {

        Optional<SourceType> enclosing = typeElement.enclosingType();

        while (enclosing.isPresent()) {

            if (enclosing.get().hasAnnotation(APPLICATION_ANNOTATION_FQN)) {

                return true;
            }
            enclosing = enclosing.get().enclosingType();
        }
        return false;
    }
}
