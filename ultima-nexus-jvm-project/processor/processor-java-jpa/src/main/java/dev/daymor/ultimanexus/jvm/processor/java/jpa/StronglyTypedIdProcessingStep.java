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

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePersistenceConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Processing step that materialises a strongly-typed-id entity
 * from a {@link StronglyTypedIdDetector.Detection}.
 *
 * <p>
 * Emits up to three files: a plain domain record (explicit path
 * only), the JPA {@code @Embeddable} wrapper, and the generated
 * entity referencing the wrapper via {@code @EmbeddedId}.
 * </p>
 *
 * {@snippet :
 *
 * StronglyTypedIdProcessingStep step = new StronglyTypedIdProcessingStep(env, identityBuilder, naming, writers);
 * step.run(source, sourceKind, idInfo, strategyConfig, detection);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
final class StronglyTypedIdProcessingStep {

    /** The host compiler services diagnostics are reported through. */
    private final SourceEnvironment environment;

    /** The identity method builder. */
    private final AbstractIdentityMethodBuilder identityMethodBuilder;

    /** Naming / resolution constants shared with the parent processor. */
    private final Naming naming;

    /** Writer callbacks bound to the parent processor's Filer. */
    private final Writers writers;

    /**
     * The SPI extension registry — vendor extensions contribute
     * id-field annotations (Hibernate {@code @UuidGenerator} /
     * {@code @Tsid}) on both the wrapper's inner field and the
     * outer entity's {@code @EmbeddedId} field.
     */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates a new step.
     *
     * @param environment           the host compiler services
     * @param identityMethodBuilder the identity method builder
     * @param naming                the shared naming constants
     * @param writers               the filer writer callbacks
     * @param extensions            the SPI extension registry
     */
    StronglyTypedIdProcessingStep(
        final SourceEnvironment environment, final AbstractIdentityMethodBuilder identityMethodBuilder,
        final Naming naming, final Writers writers, final EntityGenerationExtensions extensions) {

        this.environment = environment;
        this.identityMethodBuilder = identityMethodBuilder;
        this.naming = naming;
        this.writers = writers;
        this.extensions = extensions;
    }

    /**
     * Runs the step for the given type.
     *
     * @param source           the annotated declaration
     * @param sourceKind       the source kind
     * @param idInfo           the resolved id field info
     * @param idStrategyConfig the id strategy config
     * @param detection        the strongly-typed detection
     */
    void run(
        final SourceType source, final SourceKind sourceKind, final SourceIdFieldReader.IdField idInfo,
        final IdStrategyConfig idStrategyConfig, final StronglyTypedIdDetector.Detection detection) {

        final TypeName innerType = detection.innerValueType();

        if (innerType == null) {

            return;
        }

        final String className = source.simpleName();
        final String packageName = source.packageName();

        final StronglyTypedIdCompanions.Result companions = StronglyTypedIdCompanions.build(packageName, className,
            detection, idStrategyConfig, naming.processorName());

        if (companions == null) {

            return;
        }

        if (companions.domainRecordSource() != null) {

            writers.rawSourceWriter()
                .write(companions.domainRecordQualifiedName(), companions.domainRecordSource(), source);
        }
        writers.rawSourceWriter().write(companions.embeddableQualifiedName(), companions.embeddableSource(), source);

        final SourceIdFieldReader.IdField embeddedIdInfo
            = new SourceIdFieldReader.IdField(companions.embeddableType(), idInfo.element());
        final EntityGeneratorConfig entityConfig = buildEntityConfig(source, sourceKind, embeddedIdInfo,
            companions.embeddableType(), className, packageName, IdStrategyConfig.DEFAULT);
        writers.javaFileWriter()
            .write(new EntityClassGenerator(entityConfig, ExtensionDispatcher.forGenerator(extensions, entityConfig))
                .generate(), source);
    }

    private EntityGeneratorConfig buildEntityConfig(
        final SourceType source, final SourceKind sourceKind, final SourceIdFieldReader.IdField embeddedIdInfo,
        @Nullable final ClassName wrapperType, final String className, final String defaultPackage,
        final IdStrategyConfig idStrategyConfig) {

        final ResolvedConfig config
            = SourceEntityConfigReader.read(source, naming.annotationType(), naming.entityConfigAttr());

        final String resolvedPackage = orDefault(config.packageName(), defaultPackage);
        final String resolvedSuffix = orDefault(config.entitySuffix(), naming.entitySuffix());
        final String resolvedTable = orDefault(config.tableName(), NamingConventions.toSnakeCase(className));
        final String resolvedInheritance = orDefault(config.inheritanceStrategy(), naming.inheritanceNone());

        final List<PropertyDescriptor> props = SourcePropertyReader.read(source, naming.identifiableQualifiedName(),
            Set.of(naming.idFieldName()), naming.excludedPackages(), extensions);

        final BusinessKeyConfig businessKeyConfig = BusinessKeyConfigResolver.resolve(source, extensions);
        final SchemaConfig schemaConfig = SchemaConfigResolver.resolve(source, environment, businessKeyConfig);
        final Map<String, ElementCollectionDescriptor> elementCollections
            = ElementCollectionResolver.resolve(source, extensions);
        final Map<String, JsonColumnDescriptor> jsonColumns = JsonColumnResolver.resolve(source, extensions);
        final PersistenceConfig persistenceConfig = SourcePersistenceConfigReader.read(source);
        final PersistenceFlags flags = new PersistenceFlags(config.versioned(), config.auditable(), config.softDelete(),
            TenantScopeReader.read(source), OwnershipConfig.none());
        SourcePersistenceConfigReader.validate(persistenceConfig, flags, source, environment);
        final CachedConfig cachedConfig = CachedConfigResolver.resolve(source);

        return EntityGeneratorConfig.builder()
            .naming(resolvedPackage, className + resolvedSuffix, source.className(), sourceKind, resolvedTable)
            .flags(flags)
            .inheritance(resolvedInheritance, config.discriminatorColumn(), config.discriminatorValue(), null)
            .idModel(embeddedIdInfo, idStrategyConfig, wrapperType)
            .properties(props)
            .detections(new AutoDetections(schemaConfig, businessKeyConfig, elementCollections, jsonColumns,
                persistenceConfig, cachedConfig))
            .processing(identityMethodBuilder, naming.processorName(), naming.excludedPackages())
            .build();
    }

    private static String orDefault(final String raw, final String fallback) {

        if (raw.isEmpty()) {

            return fallback;
        }
        return raw;
    }

    /**
     * Naming / resolution constants shared with the parent
     * processor.
     *
     * @param processorName             the processor canonical name
     * @param annotationType            the FQN of
     *                                  {@code @GenerateEntity}
     * @param entityConfigAttr          the attribute name of the
     *                                  nested {@code @EntityConfig}
     * @param identifiableQualifiedName the
     *                                  {@code Identifiable} FQN
     * @param idFieldName               the id field name
     * @param entitySuffix              the generated entity suffix
     * @param inheritanceNone           the {@code NONE}
     *                                  inheritance strategy literal
     */
    record Naming(
        String processorName, String annotationType, String entityConfigAttr, String identifiableQualifiedName,
        String idFieldName, String entitySuffix, String inheritanceNone) {

        /** Fixed set of excluded annotation packages. */
        private static final Set<String> EXCLUDED = Set.of("lombok", "dev.daymor.ultimanexus.jvm.annotation");

        /**
         * Returns the excluded-packages set used for annotation
         * propagation filtering. Kept as a constant on the record
         * to avoid exceeding the record-component limit.
         *
         * @return the excluded packages
         */
        Set<String> excludedPackages() {

            return EXCLUDED;
        }
    }

    /**
     * Bundle of filer writer callbacks.
     *
     * @param rawSourceWriter writes a raw-source file via the
     *                        filer
     * @param javaFileWriter  writes a JavaPoet file via the filer
     */
    record Writers(RawSourceWriter rawSourceWriter, JavaFileWriter javaFileWriter) {}

    /** Writes a raw-source Java file to the filer. */
    @FunctionalInterface
    interface RawSourceWriter {

        /**
         * Writes a raw source.
         *
         * @param qualifiedName the fully qualified name
         * @param source        the raw source
         * @param origin        the originating declaration
         */
        void write(String qualifiedName, String source, SourceType origin);
    }

    /** Writes a JavaPoet {@link JavaFile} to the filer. */
    @FunctionalInterface
    interface JavaFileWriter {

        /**
         * Writes a JavaFile.
         *
         * @param file   the JavaPoet file
         * @param origin the originating declaration
         */
        void write(JavaFile file, SourceType origin);
    }
}
