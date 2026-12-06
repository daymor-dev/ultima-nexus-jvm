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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.filter.PmdFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityPackageReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceParentEntityResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePersistenceConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTypeHierarchyReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the persistent entity for one annotated declaration, independently of
 * the source language.
 *
 * <p>
 * The reading and emission a {@code @GenerateEntity} declaration drives are the
 * same whichever compiler front end discovered it; only the discovery differs.
 * Holding that work here lets each front end stay a thin entry point, and keeps
 * the two from drifting apart.
 * </p>
 *
 * {@snippet :
 *
 * EntityEmitter emitter = new EntityEmitter(processorName, extensions);
 *
 * emitter.emit(type, environment);
 * emitter.flush(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The emission this holds reads the whole persistence model, so the import count and object
// coupling are inherent to the work rather than a design smell. PMD also reads the diagnostic
// calls on the neutral environment as unguarded logging; they are compile-time diagnostics that
// must always be reported, so there is no level to guard on.
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports", "PMD.GuardLogStatement"
})
public final class EntityEmitter {

    /** The package every framework annotation is declared in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /**
     * The fully qualified annotation type name processed by this
     * processor.
     */
    private static final String ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateEntity";

    /** The no-inheritance strategy constant. */
    private static final String INHERITANCE_NONE = "NONE";

    /**
     * The domain package containing the {@code Identifiable}
     * interface.
     */
    private static final String DOMAIN_PACKAGE = "dev.daymor.ultimanexus.jvm.domain.identifiable";

    /**
     * The fully qualified name of the {@code Identifiable} interface.
     */
    private static final String IDENTIFIABLE_QUALIFIED_NAME = DOMAIN_PACKAGE + ".Identifiable";

    /**
     * The suffix appended to the source class name for the generated
     * entity.
     */
    private static final String ENTITY_SUFFIX = "Entity";

    /**
     * The field name for the entity identifier.
     */
    private static final String ID_FIELD_NAME = "id";

    /** The nested EntityConfig attribute name. */
    private static final String ENTITY_CONFIG_ATTR = "value";

    /**
     * Package prefixes whose annotations should not be propagated
     * to generated entity fields.
     */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /** PMD rule for non-instantiable utility classes. */
    private static final String PMD_MISSING_STATIC
        = "category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass";

    /** The filter base name for this processor. */
    private static final String FILTER_BASE_NAME = "generate-entity";

    /** Minimum number of components for a composite key. */
    private static final int COMPOSITE_KEY_MIN_COMPONENTS = 2;

    /**
     * Accumulator of source-level input classes exempted from SpotBugs
     * {@code EI_EXPOSE_REP} / {@code EI_EXPOSE_REP2} findings, flushed once
     * processing completes.
     */
    private final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(FILTER_BASE_NAME);

    /** PMD accumulator for enclosing container classes. */
    private final PmdFilterWriter pmdFilterWriter = new PmdFilterWriter(FILTER_BASE_NAME);

    /** The registered persistence extensions contributing vendor-specific emission. */
    private final EntityGenerationExtensions extensionRegistry;

    /** The canonical processor name stamped into {@code @Generated}. */
    private final String processorName;

    /** The host compiler services. */
    private final SourceEnvironment environment;

    /**
     * Creates an emitter for one compilation.
     *
     * @param processorNameValue the canonical name stamped into
     *                           {@code @Generated}
     * @param extensions         the registered persistence extensions
     * @param sourceEnvironment  the host compiler services
     */
    public EntityEmitter(
        final String processorNameValue, final EntityGenerationExtensions extensions,
        final SourceEnvironment sourceEnvironment) {

        this.processorName = processorNameValue;
        this.extensionRegistry = extensions;
        this.environment = sourceEnvironment;
    }

    /**
     * Emits the entity for one annotated declaration.
     *
     * @param typeElement the annotated declaration
     */
    public void emit(final SourceType typeElement) {

        filterWriter.addClass(typeElement);
        registerEnclosingContainer(typeElement);
        processTypeElement(typeElement);
    }

    /**
     * Writes the artefacts accumulated across the whole compilation.
     */
    public void flush() {

        filterWriter.writeIfNotEmpty(environment);
        pmdFilterWriter.writeIfNotEmpty(environment);
    }

    private void registerEnclosingContainer(final SourceType typeElement) {

        typeElement.enclosingType()
            .ifPresent(enclosing -> pmdFilterWriter.addClassForRule(PMD_MISSING_STATIC, enclosing, null));
    }

    /**
     * Returns the identity method builder used to generate
     * {@code equals}, {@code hashCode}, and {@code compareTo}.
     *
     * <p>
     * The first registered
     * {@link EntityGenerationExtension} that returns a non-{@code null}
     * value from
     * {@link EntityGenerationExtension#identityMethodBuilder()} wins
     * (for example, {@code HibernateEntityGenerationExtension}
     * contributes a proxy-aware builder). When no extension
     * contributes, the default reflection-free builder is used.
     * </p>
     *
     * {@snippet :
     *
     * AbstractIdentityMethodBuilder builder = identityMethodBuilder();
     *
     * MethodSpec equals = builder.buildEquals();
     * }
     *
     * @return the identity method builder
     */
    AbstractIdentityMethodBuilder identityMethodBuilder() {

        final AbstractIdentityMethodBuilder contributed = extensionRegistry.resolveIdentityMethodBuilder();

        if (contributed != null) {

            return contributed;
        }
        return new DefaultIdentityMethodBuilder();
    }

    private void processTypeElement(final SourceType typeElement) {

        final String refusal = TenantUniqueness.cachedBusinessKeyRefusal(TenantScopeReader.read(typeElement),
            BusinessKeyConfigResolver.resolve(typeElement, extensionRegistry));

        if (refusal != null) {

            environment.error(refusal, typeElement);
            return;
        }
        final List<String> unplaceable
            = TenantUniqueness.secondaryTableRefusals(TenantScopeReader.read(typeElement), typeElement);

        if (!unplaceable.isEmpty()) {

            unplaceable.forEach(message -> environment.error(message, typeElement));
            return;
        }

        final SourceKind sourceKind = SourceKind.resolve(typeElement);
        final List<CompositeKeyClassGenerator.KeyComponent> compositeKeys = CompositeKeyDetector.detect(typeElement);

        if (!compositeKeys.isEmpty() && compositeKeys.size() < COMPOSITE_KEY_MIN_COMPONENTS) {

            environment.error("@CompositeKey requires 2 or more annotated fields. Use a single 'id' field instead.",
                typeElement);
        } else if (compositeKeys.size() >= COMPOSITE_KEY_MIN_COMPONENTS) {

            processCompositeKeyEntity(typeElement, sourceKind, compositeKeys);
        } else {

            processSingleIdOrStronglyTypedEntity(typeElement, sourceKind);
        }
    }

    private void processSingleIdOrStronglyTypedEntity(final SourceType typeElement, final SourceKind sourceKind) {

        final SourceIdFieldReader.IdField idInfo = resolveIdInfo(typeElement, sourceKind);

        if (idInfo == null) {

            environment.error("@GenerateEntity requires the type to"
                + " have an '"
                + ID_FIELD_NAME
                + "' field"
                + " (for classes and records) or implement"
                + " Identifiable<I> (for interfaces and"
                + " abstract classes).", typeElement);
            return;
        }

        final IdStrategyConfig idStrategyConfig = IdStrategyConfig.resolve(typeElement);
        final StronglyTypedIdDetector.Detection detection
            = StronglyTypedIdDetector.detect(typeElement, idInfo, idStrategyConfig, environment);

        if (detection.applies()) {

            stronglyTypedStep().run(typeElement, sourceKind, idInfo, idStrategyConfig, detection);
        } else {

            final EntityGeneratorConfig generatorConfig = resolveEntityGeneratorConfig(typeElement, sourceKind, idInfo);
            final EntityClassGenerator generator = new EntityClassGenerator(generatorConfig,
                ExtensionDispatcher.forGenerator(extensionRegistry, generatorConfig));
            writeJavaFile(generator.generate(), typeElement);
            emitWarnings(generator.warnings(), typeElement);
        }
    }

    private void emitWarnings(final List<String> warnings, final SourceType sourceElement) {

        for (final String warning: warnings) {

            environment.note(warning, sourceElement);
        }
    }

    private StronglyTypedIdProcessingStep stronglyTypedStep() {

        final StronglyTypedIdProcessingStep.Naming namingConstants
            = new StronglyTypedIdProcessingStep.Naming(processorName, ANNOTATION_TYPE, ENTITY_CONFIG_ATTR,
                IDENTIFIABLE_QUALIFIED_NAME, ID_FIELD_NAME, ENTITY_SUFFIX, INHERITANCE_NONE);
        final StronglyTypedIdProcessingStep.Writers writerBundle
            = new StronglyTypedIdProcessingStep.Writers(this::writeRawSource, this::writeJavaFile);
        return new StronglyTypedIdProcessingStep(environment, identityMethodBuilder(), namingConstants, writerBundle,
            extensionRegistry);
    }

    private void processCompositeKeyEntity(
        final SourceType typeElement, final SourceKind sourceKind,
        final List<CompositeKeyClassGenerator.KeyComponent> compositeKeys) {

        final String className = typeElement.simpleName();
        final String packageName = typeElement.packageName();

        final CompositeKeyClassGenerator keyGen
            = new CompositeKeyClassGenerator(packageName, className, compositeKeys, processorName);
        writeJavaFile(keyGen.generate(), typeElement);

        final ClassName compositeKeyType = keyGen.keyClassName();
        final Set<String> compositeFieldNames = new HashSet<>();

        for (final CompositeKeyClassGenerator.KeyComponent key: compositeKeys) {

            compositeFieldNames.add(key.fieldName());
        }

        final SourceIdFieldReader.IdField idInfo = new SourceIdFieldReader.IdField(compositeKeyType, typeElement);

        final List<PropertyDescriptor> props = SourcePropertyReader.read(typeElement, IDENTIFIABLE_QUALIFIED_NAME,
            compositeFieldNames, EXCLUDED_PACKAGES, extensionRegistry);

        final ResolvedConfig config = SourceEntityConfigReader.read(typeElement, ANNOTATION_TYPE, ENTITY_CONFIG_ATTR);

        final String resolvedTable;

        if (config.tableName().isEmpty()) {

            resolvedTable = NamingConventions.toSnakeCase(className);
        } else {

            resolvedTable = config.tableName();
        }

        final String resolvedSuffix;

        if (config.entitySuffix().isEmpty()) {

            resolvedSuffix = ENTITY_SUFFIX;
        } else {

            resolvedSuffix = config.entitySuffix();
        }

        final String resolvedInheritance;

        if (config.inheritanceStrategy().isEmpty()) {

            resolvedInheritance = INHERITANCE_NONE;
        } else {

            resolvedInheritance = config.inheritanceStrategy();
        }

        final SourceType source = typeElement;
        final String resolvedPackage = SourceEntityPackageReader.read(source, config.packageName(), packageName);

        final BusinessKeyConfig businessKeyConfig = BusinessKeyConfigResolver.resolve(source, extensionRegistry);
        final SchemaConfig schemaConfig = SchemaConfigResolver.resolve(source, environment, businessKeyConfig);
        final Map<String, ElementCollectionDescriptor> elementCollections
            = ElementCollectionResolver.resolve(source, extensionRegistry);
        final Map<String, JsonColumnDescriptor> jsonColumns = JsonColumnResolver.resolve(source, extensionRegistry);
        final PersistenceConfig persistenceConfig = SourcePersistenceConfigReader.read(source);
        final PersistenceFlags flags = new PersistenceFlags(config.versioned(), config.auditable(), config.softDelete(),
            TenantScopeReader.read(source), OwnershipConfig.none());
        SourcePersistenceConfigReader.validate(persistenceConfig, flags, source, environment);
        final CachedConfig cachedConfig = CachedConfigResolver.resolve(typeElement);

        final EntityGeneratorConfig generatorConfig = EntityGeneratorConfig.builder()
            .naming(resolvedPackage, className + resolvedSuffix, typeElement.className(), sourceKind, resolvedTable)
            .flags(flags)
            .inheritance(resolvedInheritance, config.discriminatorColumn(), config.discriminatorValue(), null)
            .idModel(idInfo, IdStrategyConfig.DEFAULT, compositeKeyType)
            .properties(props)
            .detections(new AutoDetections(schemaConfig, businessKeyConfig, elementCollections, jsonColumns,
                persistenceConfig, cachedConfig))
            .processing(identityMethodBuilder(), processorName, EXCLUDED_PACKAGES)
            .build();
        final EntityClassGenerator generator = new EntityClassGenerator(generatorConfig,
            ExtensionDispatcher.forGenerator(extensionRegistry, generatorConfig));
        writeJavaFile(generator.generate(), typeElement);
        emitWarnings(generator.warnings(), typeElement);
    }

    private EntityGeneratorConfig resolveEntityGeneratorConfig(
        final SourceType typeElement, final SourceKind sourceKind, final SourceIdFieldReader.IdField idInfo) {

        final ResolvedConfig config = SourceEntityConfigReader.read(typeElement, ANNOTATION_TYPE, ENTITY_CONFIG_ATTR);

        final String className = typeElement.simpleName();
        final String defaultPackage = typeElement.packageName();
        final String resolvedPackage
            = SourceEntityPackageReader.read(typeElement, config.packageName(), defaultPackage);

        final String resolvedSuffix;

        if (config.entitySuffix().isEmpty()) {

            resolvedSuffix = ENTITY_SUFFIX;
        } else {

            resolvedSuffix = config.entitySuffix();
        }

        final String parentFqn = config.parentFqn();
        final ParentInfo parentInfo;

        if (parentFqn.isEmpty()) {

            final List<PropertyDescriptor> props = SourcePropertyReader.read(typeElement, IDENTIFIABLE_QUALIFIED_NAME,
                Set.of(ID_FIELD_NAME), EXCLUDED_PACKAGES, extensionRegistry);
            parentInfo = new ParentInfo(null, INHERITANCE_NONE, props, List.of());
        } else {

            parentInfo = resolveParentInfo(typeElement, parentFqn, resolvedSuffix);
        }

        final String resolvedTable;

        if (config.tableName().isEmpty()) {

            resolvedTable = NamingConventions.toSnakeCase(className);
        } else {

            resolvedTable = config.tableName();
        }

        final String resolvedInheritance;

        if (config.inheritanceStrategy().isEmpty()) {

            resolvedInheritance = INHERITANCE_NONE;
        } else {

            resolvedInheritance = config.inheritanceStrategy();
        }

        final SourceType source = typeElement;
        final IdStrategyConfig idStrategyConfig = IdStrategyConfig.resolve(source);
        final BusinessKeyConfig businessKeyConfig = BusinessKeyConfigResolver.resolve(source, extensionRegistry);
        final SchemaConfig schemaConfig = SchemaConfigResolver.resolve(source, environment, businessKeyConfig);
        final Map<String, ElementCollectionDescriptor> elementCollections
            = ElementCollectionResolver.resolve(source, extensionRegistry);
        final Map<String, JsonColumnDescriptor> jsonColumns = JsonColumnResolver.resolve(source, extensionRegistry);
        final PersistenceConfig persistenceConfig = SourcePersistenceConfigReader.read(source);
        final PersistenceFlags flags = new PersistenceFlags(config.versioned(), config.auditable(), config.softDelete(),
            TenantScopeReader.read(source), OwnershipConfig.none());
        SourcePersistenceConfigReader.validate(persistenceConfig, flags, source, environment);
        final CachedConfig cachedConfig = CachedConfigResolver.resolve(typeElement);

        final ParentLink parentLink;

        if (parentInfo.entityType() == null) {

            parentLink = null;
        } else {

            parentLink = new ParentLink(parentInfo.entityType(), parentInfo.inheritanceStrategy(),
                parentInfo.parentProperties());
        }

        return EntityGeneratorConfig.builder()
            .naming(resolvedPackage, className + resolvedSuffix, typeElement.className(), sourceKind, resolvedTable)
            .flags(flags)
            .inheritance(resolvedInheritance, config.discriminatorColumn(), config.discriminatorValue(), parentLink)
            .idModel(idInfo, idStrategyConfig, null)
            .properties(parentInfo.childProperties())
            .detections(new AutoDetections(schemaConfig, businessKeyConfig, elementCollections, jsonColumns,
                persistenceConfig, cachedConfig))
            .processing(identityMethodBuilder(), processorName, EXCLUDED_PACKAGES)
            .build();
    }

    private static
        SourceIdFieldReader.@Nullable IdField resolveIdInfo(final SourceType source, final SourceKind sourceKind) {

        if (sourceKind == SourceKind.CONCRETE_CLASS || sourceKind == SourceKind.RECORD) {

            return SourceIdFieldReader.read(source, ID_FIELD_NAME).orElse(null);
        }

        final TypeName hierarchyType
            = SourceTypeHierarchyReader.resolveTypeArgument(source, IDENTIFIABLE_QUALIFIED_NAME, 0);

        if (hierarchyType == null) {

            return null;
        }
        final SourceElement idElement = SourceIdFieldReader.read(source, ID_FIELD_NAME)
            .<SourceElement>map(SourceIdFieldReader.IdField::element)
            .orElse(source);
        return new SourceIdFieldReader.IdField(hierarchyType, idElement);
    }

    private
        ParentInfo resolveParentInfo(final SourceType childType, final String parentFqn, final String entitySuffix) {

        if (environment.findType(parentFqn).isEmpty()) {

            environment.error("Cannot resolve parent type: " + parentFqn, childType);
            return new ParentInfo(null, INHERITANCE_NONE, List.of(), List.of());
        }
        final List<PropertyDescriptor> childProperties = SourcePropertyReader.read(childType,
            IDENTIFIABLE_QUALIFIED_NAME, Set.of(ID_FIELD_NAME), EXCLUDED_PACKAGES, extensionRegistry);
        final SourceParentEntityResolver.Resolution resolved = SourceParentEntityResolver.resolve(parentFqn,
            entitySuffix, childProperties, EXCLUDED_PACKAGES, environment, extensionRegistry);

        return new ParentInfo(resolved.entityType(), resolved.inheritanceStrategy(), resolved.filteredProperties(),
            resolved.parentProperties());
    }

    private void writeJavaFile(final JavaFile javaFile, final SourceType origin) {

        environment.output().write(javaFile, origin);
    }

    private void writeRawSource(final String qualifiedName, final String source, final SourceType origin) {

        environment.output().writeSource(qualifiedName, source, origin);
    }

    /**
     * Resolved parent entity information for inheritance.
     *
     * @param entityType          the parent entity class name
     * @param inheritanceStrategy the parent's inheritance strategy
     * @param childProperties     the child-only properties
     * @param parentProperties    the parent's non-ID properties
     */
    private record ParentInfo(
        @Nullable ClassName entityType, String inheritanceStrategy, List<PropertyDescriptor> childProperties,
        List<PropertyDescriptor> parentProperties) {}
}
