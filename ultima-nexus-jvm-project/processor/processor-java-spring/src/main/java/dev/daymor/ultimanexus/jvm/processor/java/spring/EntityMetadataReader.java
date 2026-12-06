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
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.IdBridgeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.IdTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.SourceActionResolver;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourceEntityTypeNameResolver;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.DeclaredFlags;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagValidator;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.SourceFeatureFlagReader;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaValidator;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.EmbeddableTypeResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.PatchSurface;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RequiredOnCreateFields;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RestPathResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceCrudSurfaceReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceDtoContextReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityPackageReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceParentEntityResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePatchInfoReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePersistenceConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceValueObjectResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ValueObjectResult;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyFieldResolver;
import dev.daymor.ultimanexus.jvm.processor.common.schema.NeutralTableShape;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.SourceStateMachineResolver;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.common.validate.RelationshipValidator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.StronglyTypedIdDetector;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@link EntityMetadata} of one entity declaration, the same way for every front end.
 *
 * <p>
 * The Java and Kotlin {@code @GenerateStack} processors, the {@code @GenerateApplication} emitter, and the
 * client-only and schema-only paths all turn an annotated declaration into the one intermediate representation every
 * generator consumes. They differ in where the declaration lives and in the defaults that surround it, never in what
 * a declared annotation means, so the reading is written once: identifier shapes (single, composite and strongly
 * typed), properties, value objects, embeddables, the parent of an inheritance hierarchy, the DTO topology, the
 * persistence capabilities, the adapter plan, the query-independent surfaces and the lifecycle. The only input that
 * varies per front end is the {@link Declaration}, which carries the naming and the defaults that front end resolved
 * around the type.
 * </p>
 *
 * {@snippet :
 *
 * final EntityMetadataReader reader = new EntityMetadataReader(environment, extensions);
 *
 * final EntityMetadataReader.Entity entity
 *     = reader.read(type, detections, EntityMetadataReader.stackDeclaration(type, environment));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports"
})
public final class EntityMetadataReader {

    /** The package of the framework's annotations. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The annotation a standalone entity is configured through. */
    public static final String STACK_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateStack";

    /** The annotation configuring the PATCH surface. */
    private static final String PATCH_ANNOTATION = ANNOTATION_PACKAGE + ".Patch";

    /** The annotation member carrying the entity naming configuration. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The suffix the generated persistent entity class carries by default. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The strategy of an entity that declares no inheritance. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The interface an entity declares its identifier type through. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identifier field name an entity is expected to carry. */
    private static final String ID_FIELD = "id";

    /**
     * Annotation packages never propagated onto generated members: Lombok's and Kotlin's are compile-time artefacts of
     * the declaration language, the framework's own are the declaration itself.
     */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", "kotlin", ANNOTATION_PACKAGE);

    /** The host compiler services. */
    private final SourceEnvironment environment;

    /** The registered persistence extensions. */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates a reader.
     *
     * @param environment the host compiler services, the diagnostic sink among them.
     * @param extensions  the registered persistence extensions.
     */
    public EntityMetadataReader(final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        this.environment = environment;
        this.extensions = extensions;
    }

    /**
     * Returns the declaration of an entity configured through {@code @GenerateStack}, which is what the Java stack
     * processor and the Kotlin stack processor read.
     *
     * @param  type        the annotated declaration.
     * @param  environment the host compiler services.
     * @return             the declaration, defaults resolved.
     */
    public static Declaration stackDeclaration(final SourceType type, final SourceEnvironment environment) {

        return declarationOf(type, STACK_ANNOTATION, ENTITY_CONFIG_ATTR, "@GenerateStack", environment);
    }

    /**
     * Returns the declaration of an entity whose naming and capabilities sit in another annotation's configuration
     * member, as the entity-only and client-only paths read them. The operations the declaration asked for are always
     * those of {@code @GenerateStack}, which such a type usually does not carry, so it gets the full set.
     *
     * @param  type        the annotated declaration.
     * @param  annotation  the qualified name of the annotation holding the configuration.
     * @param  member      the member of that annotation holding the entity configuration.
     * @param  origin      how diagnostics name the annotation.
     * @param  environment the host compiler services.
     * @return             the declaration, defaults resolved.
     */
    public static Declaration declarationOf(
        final SourceType type, final String annotation, final String member, final String origin,
        final SourceEnvironment environment) {

        final ResolvedConfig config = SourceEntityConfigReader.read(type, annotation, member);
        final String simpleName = type.simpleName();
        final String table;

        if (config.tableName().isEmpty()) {

            table = NamingConventions.toSnakeCase(simpleName);
        } else {

            table = config.tableName();
        }
        final String suffix;

        if (config.entitySuffix().isEmpty()) {

            suffix = ENTITY_SUFFIX;
        } else {

            suffix = config.entitySuffix();
        }
        final String strategy;

        if (config.inheritanceStrategy().isEmpty()) {

            strategy = INHERITANCE_NONE;
        } else {

            strategy = config.inheritanceStrategy();
        }
        return new Declaration(
            new Naming(origin, SourceEntityPackageReader.read(type, config.packageName(), type.packageName()), suffix,
                table, RestPathResolver.resolve(type, simpleName)),
            PersistenceFlags.of(config.versioned(), config.auditable(), config.softDelete()),
            new InheritanceInfo(strategy, config.discriminatorColumn(), config.discriminatorValue()),
            new Parent(config.parentFqn(), null, INHERITANCE_NONE),
            SourceCrudSurfaceReader.requested(type, STACK_ANNOTATION), UnaryOperator.identity(),
            planned -> SourceAdapterPlanReader.resolve(planned, DefaultPersistence.from(environment.options())));
    }

    /**
     * Reads one declaration, reporting through the environment why it cannot be resolved.
     *
     * @param  type        the annotated declaration.
     * @param  detections  the backend detections resolved for the declaration.
     * @param  declaration the naming and defaults the front end resolved around the type.
     * @return             the metadata and the properties as declared, or {@code null} when the declaration carries
     *                     no resolvable identifier.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings({
        "checkstyle:MethodLength", "PMD.GuardLogStatement"
    })
    public @Nullable
        Entity read(final SourceType type, final EntityJpaDetections detections, final Declaration declaration) {

        final IdShape id = idShapeOf(type, detections);

        if (id == null) {

            environment.error(declaration.naming().origin()
                + ": cannot resolve ID type for "
                + type.simpleName()
                + ". Declare an '"
                + ID_FIELD
                + "' property, or implement Identifiable with an explicit type argument.", type);
            return null;
        }
        final String simpleName = type.simpleName();
        final PersistenceConfig persistenceConfig = SourcePersistenceConfigReader.read(type)
            .withTableShape(NeutralTableShape.resolve(type, environment, extensions));
        final PersistenceFlags flags = new PersistenceFlags(declaration.switches().versioned(),
            declaration.switches().auditable(), declaration.switches().softDelete(), TenantScopeReader.read(type),
            SourceOwnershipConfigReader.read(type));
        final AdapterPlan adapterPlan = declaration.adapters().apply(type);
        final CrudOperationSet operations
            = SourceCrudSurfaceReader.resolve(declaration.requestedOperations(), adapterPlan, persistenceConfig);
        final DtoContext dtoContext = SourceDtoContextReader.read(type, environment);
        final DtoTypology dtoTypology = dtoTypologyOf(type, dtoContext, simpleName, operations);
        final IdTypeInfo idTypeInfo = idTypeInfoOf(detections, id, dtoTypology);

        final List<PropertyDescriptor> declaredProperties
            = SourcePropertyReader.read(type, IDENTIFIABLE_FQN, id.excludedFieldNames(), EXCLUDED_PACKAGES, extensions)
                .stream()
                .map(declaration.propertyShaper())
                .toList();
        List<PropertyDescriptor> properties = RelationshipValidator.served(declaredProperties, type);
        final List<EmbeddableTypeInfo> valueObjectTypes = new ArrayList<>();
        final ValueObjectResult valueObjects
            = SourceValueObjectResolver.resolve(type, properties, declaration.naming().packageName());

        if (valueObjects != null) {

            properties = valueObjects.rewrittenProperties();
            valueObjectTypes.addAll(valueObjects.embeddableTypes());
        }
        final SourceParentEntityResolver.Resolution parent
            = SourceParentEntityResolver.resolve(declaration.parent().qualifiedName(),
                new SourceParentEntityResolver.ParentNaming(declaration.naming().entitySuffix(),
                    declaration.parent().packageName(), declaration.parent().fallbackStrategy()),
                properties, EXCLUDED_PACKAGES, environment, extensions);
        final List<PropertyDescriptor> served = parent.filteredProperties();
        final List<EmbeddableTypeInfo> embeddables = EmbeddableTypeResolver.resolveAll(served,
            declaration.naming().packageName(), valueObjectTypes, EXCLUDED_PACKAGES, environment, extensions);

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(declaration.naming().packageName(), simpleName, type.className(),
                ClassName.get(declaration.naming().packageName(), simpleName + declaration.naming().entitySuffix()),
                dtoTypology)
            .idTypeInfo(idTypeInfo)
            .propertyCatalog(
                RequiredOnCreateFields.marked(served, type, dtoContext.dtoConfig(), flags.ownership(), adapterPlan),
                embeddables)
            .api(operations, declaration.naming().restPath(), patchOf(type, operations, declaration),
                ApiMetaValidator.resolveAndValidate(type, environment), RateLimitResolver.resolve(type),
                featureFlagOf(type))
            .persistence(declaration.naming().tableName(), SourceKind.resolve(type), flags, declaration.inheritance(),
                persistenceConfig)
            .parent(parent.toParentLink())
            .dtoContext(dtoContext)
            .adapterPlan(adapterPlan)
            .businessKey(BusinessKeyFieldResolver.resolve(detections.businessKeyConfig(), served))
            .actions(SourceActionResolver.resolve(type, environment))
            .stateMachine(SourceStateMachineResolver.resolve(type, environment))
            .build();

        if (Boolean.parseBoolean(environment.options().get(EntityMetadataReport.OPTION))) {

            environment.note(EntityMetadataReport.render(metadata), type);
        }
        return new Entity(metadata, declaredProperties);
    }

    private PatchInfo patchOf(final SourceType type, final CrudOperationSet operations, final Declaration declaration) {

        if (operations.hasPatchById()) {

            return SourcePatchInfoReader.read(type, PATCH_ANNOTATION, environment);
        }
        SourcePatchInfoReader.noteIfOrphaned(type, PATCH_ANNOTATION, environment,
            declaration.naming().origin() + "(operations)");
        return PatchInfo.defaults();
    }

    private FeatureFlagConfig featureFlagOf(final SourceType type) {

        final FeatureFlagConfig config = SourceFeatureFlagReader.read(type);
        FeatureFlagValidator.validate(config, DeclaredFlags.forOptions(environment.options()), type, environment);
        return config;
    }

    // A composite key names its own component fields; a single id is the conventional id field, boxed when declared
    // primitive so it can stand as a type argument.
    private static @Nullable IdShape idShapeOf(final SourceType type, final EntityJpaDetections detections) {

        if (detections.compositeKey().isPresent()) {

            final TypeName keyType = detections.compositeKey().type();
            final TypeName userFacing = stronglyTypedUserFacingType(detections, type, keyType);
            return new IdShape(keyType, keyType, userFacing, stronglyTypedIdBridge(detections, userFacing),
                Set.copyOf(detections.compositeKey().fieldNames()));
        }
        final TypeName resolved = SourceAnnotations.resolveIdType(type, IDENTIFIABLE_FQN, ID_FIELD);

        if (resolved == null) {

            return null;
        }
        final TypeName boxed;

        if (resolved.isPrimitive()) {

            boxed = resolved.box();
        } else {

            boxed = resolved;
        }
        return new IdShape(resolved, boxed, boxed, null, Set.of(ID_FIELD));
    }

    // An entity nested in @GenerateApplication that names no DTO layer of its own is its own domain model, which is
    // what the relationships pointing at it already assume.
    private static DtoTypology dtoTypologyOf(
        final SourceType type, final DtoContext dtoContext, final String simpleName,
        final CrudOperationSet operations) {

        if (SourceEntityTypeNameResolver.entityIsDomainModel(type)) {

            return DtoTypology.SAME;
        }
        return DtoTypologyFactory.build(dtoContext.dtoConfig(), dtoContext.naming(), type.packageName(), simpleName,
            type, PatchSurface.of(operations.hasPatchById()));
    }

    private static
        IdTypeInfo idTypeInfoOf(final EntityJpaDetections detections, final IdShape id, final DtoTypology dtoTypology) {

        final boolean userSupplied = detections.compositeKey().isPresent();

        if (!detections.compositeKey().isStronglyTyped() || dtoTypology.isSame()) {

            // Plain / composite key, or strongly-typed under the NONE topology where the entity is the wire shape: the
            // embeddable is the id type end-to-end, no bridge.
            return new IdTypeInfo(id.idType(), id.boxedIdType(), userSupplied, id.boxedIdType(), null);
        }

        // Strongly-typed under SPLIT / SINGLE: the stack uses the flat wire-facing type, the entity and the repository
        // use the embeddable, and the generated mapper bridges them.
        return new IdTypeInfo(id.userFacingType(), id.userFacingType(), userSupplied, id.boxedIdType(), id.bridge());
    }

    private static TypeName stronglyTypedUserFacingType(
        final EntityJpaDetections detections, final SourceType type, final TypeName fallback) {

        if (!detections.compositeKey().isStronglyTyped()) {

            return fallback;
        }
        final TypeName sourceId = SourceAnnotations.resolveIdType(type, IDENTIFIABLE_FQN, ID_FIELD);

        if (sourceId == null) {

            return fallback;
        }
        return sourceId;
    }

    private static @Nullable
        IdBridgeInfo stronglyTypedIdBridge(final EntityJpaDetections detections, final TypeName userFacingIdType) {

        final EntityJpaDetections.StronglyTypedKey key = detections.compositeKey().stronglyTyped();
        final ClassName embeddableType = detections.compositeKey().type();

        if (key == null
            || embeddableType == null
            || !(userFacingIdType instanceof final ClassName userFacing)
            || key.detection().innerFieldName() == null) {

            return null;
        }
        final String innerField = key.detection().innerFieldName();
        final String recordAccessor;

        if (key.detection().mode() == StronglyTypedIdDetector.Mode.EXPLICIT) {

            recordAccessor = null;
        } else {

            recordAccessor = innerField;
        }
        return new IdBridgeInfo(userFacing, embeddableType, innerField, recordAccessor);
    }

    /**
     * What a front end resolves around an entity type before the shared reading starts.
     *
     * @param naming              the names the declaration generates under.
     * @param switches            the versioned, auditable and soft-delete capabilities; the tenant scope and the row
     *                            ownership are read from the type itself.
     * @param inheritance         the inheritance strategy and discriminator.
     * @param parent              the declared parent of an inheritance hierarchy.
     * @param requestedOperations the operations the declaration asked for, before the adapter plan restricts them.
     * @param propertyShaper      adjusts each declared property, the identity for a front end that has nothing to
     *                            adjust.
     * @param adapters            plans the adapters of a type: the defaults a stack gets, or only what a client-only
     *                            or schema-only type names.
     */
    public record Declaration(
        Naming naming, PersistenceFlags switches, InheritanceInfo inheritance, Parent parent,
        CrudOperationSet requestedOperations, UnaryOperator<PropertyDescriptor> propertyShaper,
        Function<SourceType, AdapterPlan> adapters) {

        /**
         * Returns this declaration with another way of planning the adapters.
         *
         * @param  planner plans the adapters of the type.
         * @return         the declaration planning its adapters through {@code planner}.
         */
        public Declaration withAdapters(final Function<SourceType, AdapterPlan> planner) {

            return new Declaration(naming, switches, inheritance, parent, requestedOperations, propertyShaper, planner);
        }
    }

    /**
     * The names an entity generates under.
     *
     * @param origin       the annotation the declaration is configured through, for diagnostics.
     * @param packageName  the package the generated classes live in.
     * @param entitySuffix the suffix the generated persistent entity class carries.
     * @param tableName    the table the entity is stored in.
     * @param restPath     the REST path of the entity's collection.
     */
    public record Naming(String origin, String packageName, String entitySuffix, String tableName, String restPath) {}

    /**
     * The parent a declaration names.
     *
     * @param qualifiedName    the declared parent's qualified name, empty when none was declared.
     * @param packageName      the package of the parent's generated class, or {@code null} for the package of the
     *                         parent's own declaration.
     * @param fallbackStrategy the strategy a parent that declares none is assumed to use.
     */
    public record Parent(String qualifiedName, @Nullable String packageName, String fallbackStrategy) {}

    /**
     * One declaration read for generation.
     *
     * @param metadata           the resolved metadata.
     * @param declaredProperties the properties as declared, for the checks that describe the declaration.
     */
    public record Entity(EntityMetadata metadata, List<PropertyDescriptor> declaredProperties) {

        /**
         * Copies the declared properties.
         *
         * @param metadata           the resolved metadata.
         * @param declaredProperties the properties as declared.
         */
        public Entity {

            declaredProperties = List.copyOf(declaredProperties);
        }
    }

    /**
     * The identifier of an entity in the shapes the metadata keeps it in.
     *
     * @param idType             the declared identifier type.
     * @param boxedIdType        the identifier type, boxed when primitive.
     * @param userFacingType     the type the wire and the stack see.
     * @param bridge             the conversion between the wire and the persistent identifier, or {@code null}.
     * @param excludedFieldNames the source fields the identifier occupies, left out of the properties.
     */
    private record IdShape(
        TypeName idType, TypeName boxedIdType, TypeName userFacingType, @Nullable IdBridgeInfo bridge,
        Set<String> excludedFieldNames) {}
}
