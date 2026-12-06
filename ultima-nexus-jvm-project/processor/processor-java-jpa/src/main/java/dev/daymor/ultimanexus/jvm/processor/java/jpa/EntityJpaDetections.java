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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Pre-resolved JPA detections for a source type — the bundle of
 * configuration a tier-2 or tier-3 processor needs to forward to
 * the entity generator so the entity-shape annotations
 * ({@code @Id(strategy)}, {@code @Schema}, {@code @BusinessKey},
 * {@code @CompositeKey}, field-level {@code @Indexed} /
 * {@code @Unique} / {@code @Check}) take effect on the generated
 * JPA entity.
 *
 * <p>
 * The bundle lives in the JPA module because every field except
 * the optional companion {@link JavaFile} is a JPA-specific type.
 * It is consumed by both the tier-1 {@code @GenerateEntity}
 * pipeline (to deduplicate its existing resolver calls) and the
 * tier-2 / tier-3 pipelines driven by
 * {@code StackGenerationOrchestrator}.
 * </p>
 *
 * <p>
 * Factory methods:
 * </p>
 * <ul>
 * <li>{@link #empty()} returns the hardcoded defaults used by
 * test harnesses that build metadata without a {@code SourceType}
 * in hand.</li>
 * <li>{@link #resolve(SourceType, SourceEnvironment, String, EntityGenerationExtensions)}
 * runs every registered resolver against the source type and
 * detects composite keys (2+ {@code @CompositeKey} fields) so the
 * caller can emit the pre-generated companion class alongside the
 * entity. A strongly-typed identifier
 * ({@code @Id(stronglyTyped = true)} or a single-component record id
 * type) resolves to a single-component
 * {@link CompositeKeyInfo#isStronglyTyped() strongly-typed}
 * {@code CompositeKeyInfo} whose {@code type} is the
 * {@code {Entity}IdEmbeddable}; the emitting processor builds the
 * embeddable and (explicit mode) the domain record through
 * {@link StronglyTypedIdCompanions}, supplying its own
 * {@code EntityGenerationContext} so the inner field receives vendor
 * id-generation annotations.</li>
 * </ul>
 *
 * {@snippet :
 *
 * EntityJpaDetections detections = EntityJpaDetections.resolve(typeElement, processingEnv, name, extensions);
 *
 * if (detections.compositeKey().companionFile() != null) {
 *
 *     writeJavaFile(detections.compositeKey().companionFile());
 * }
 * }
 *
 * @param  idStrategyConfig   the {@code @Id} strategy config
 * @param  compositeKey       the composite-key bundle ({@link CompositeKeyInfo#NONE}
 *                            when no {@code @CompositeKey} is present)
 * @param  schemaConfig       the merged schema configuration
 * @param  businessKeyConfig  the resolved business-key config
 * @param  elementCollections per-field element-collection descriptors
 * @param  jsonColumns        per-field JSON column descriptors
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The descriptor maps are passed through from resolvers as read-only configuration"
        + " shared between this record and its JPA consumers — defensive copies would duplicate immutable"
        + " data across every entity generation.")
public record EntityJpaDetections(
    IdStrategyConfig idStrategyConfig, CompositeKeyInfo compositeKey, SchemaConfig schemaConfig,
    BusinessKeyConfig businessKeyConfig, Map<String, ElementCollectionDescriptor> elementCollections,
    Map<String, JsonColumnDescriptor> jsonColumns) {

    /**
     * Minimum number of {@code @CompositeKey}-marked fields
     * required to form a composite key.
     */
    private static final int COMPOSITE_KEY_MIN_COMPONENTS = 2;

    /** The conventional identifier field name on a source type. */
    private static final String ID_FIELD_NAME = "id";

    /** Suffix of the generated strongly-typed-id embeddable wrapper. */
    private static final String EMBEDDABLE_SUFFIX = "IdEmbeddable";

    /**
     * Returns the neutral bundle used when no {@code SourceType}
     * is available (unit tests) or when the caller explicitly
     * wants the default detections with every entity-shape
     * annotation absent.
     *
     * @return the empty detections bundle
     */
    public static EntityJpaDetections empty() {

        return new EntityJpaDetections(IdStrategyConfig.DEFAULT, CompositeKeyInfo.NONE, SchemaConfig.EMPTY,
            BusinessKeyConfig.EMPTY, Map.of(), Map.of());
    }

    /**
     * Resolves every JPA detection against {@code typeElement} and
     * pre-generates the composite-key companion class when two or
     * more record components carry {@code @CompositeKey}.
     *
     * <p>
     * The {@code processorName} is embedded into the generated
     * composite-key class's {@code @Generated} annotation.
     * </p>
     *
     * @param  typeElement   the annotated source type
     * @param  environment   the host compiler services
     * @param  processorName the canonical processor name
     * @param  extensions    the SPI extension registry
     * @return               the resolved detections
     */
    public static EntityJpaDetections resolve(
        final SourceType typeElement, final SourceEnvironment environment, final String processorName,
        final EntityGenerationExtensions extensions) {

        final IdStrategyConfig idStrategyConfig = IdStrategyConfig.resolve(typeElement);
        final BusinessKeyConfig businessKeyConfig = BusinessKeyConfigResolver.resolve(typeElement, extensions);
        final SchemaConfig schemaConfig = SchemaConfigResolver.resolve(typeElement, environment, businessKeyConfig);
        final Map<String, ElementCollectionDescriptor> elementCollections
            = ElementCollectionResolver.resolve(typeElement, extensions);
        final Map<String, JsonColumnDescriptor> jsonColumns = JsonColumnResolver.resolve(typeElement, extensions);

        final CompositeKeyInfo compositeKey
            = resolveCompositeKey(typeElement, environment, processorName, idStrategyConfig);

        return new EntityJpaDetections(idStrategyConfig, compositeKey, schemaConfig, businessKeyConfig,
            elementCollections, jsonColumns);
    }

    private static CompositeKeyInfo resolveCompositeKey(
        final SourceType typeElement, final SourceEnvironment environment, final String processorName,
        final IdStrategyConfig idStrategyConfig) {

        final List<CompositeKeyClassGenerator.KeyComponent> compositeKeys = CompositeKeyDetector.detect(typeElement);
        final String className = typeElement.simpleName();
        final String packageName = typeElement.packageName();

        if (compositeKeys.size() >= COMPOSITE_KEY_MIN_COMPONENTS) {

            final CompositeKeyClassGenerator keyGen
                = new CompositeKeyClassGenerator(packageName, className, compositeKeys, processorName);
            final List<String> fieldNames
                = compositeKeys.stream().map(CompositeKeyClassGenerator.KeyComponent::fieldName).toList();
            return new CompositeKeyInfo(keyGen.keyClassName(), keyGen.generate(), fieldNames, compositeKeys);
        }
        return resolveStronglyTypedKey(typeElement, environment, className, packageName, idStrategyConfig);
    }

    private static CompositeKeyInfo resolveStronglyTypedKey(
        final SourceType typeElement, final SourceEnvironment environment, final String className,
        final String packageName, final IdStrategyConfig idStrategyConfig) {

        final SourceIdFieldReader.IdField idInfo = SourceIdFieldReader.read(typeElement, ID_FIELD_NAME).orElse(null);

        if (idInfo == null) {

            return CompositeKeyInfo.NONE;
        }
        final StronglyTypedIdDetector.Detection detection
            = StronglyTypedIdDetector.detect(typeElement, idInfo, idStrategyConfig, environment);

        if (!detection.applies() || detection.innerValueType() == null || detection.innerFieldName() == null) {

            return CompositeKeyInfo.NONE;
        }
        final ClassName embeddableType = ClassName.get(packageName, className + EMBEDDABLE_SUFFIX);
        final CompositeKeyClassGenerator.KeyComponent component
            = new CompositeKeyClassGenerator.KeyComponent(detection.innerFieldName(), detection.innerValueType());
        return new CompositeKeyInfo(embeddableType, null, List.of(ID_FIELD_NAME), List.of(component),
            new StronglyTypedKey(detection, idStrategyConfig));
    }

    /**
     * Builds an {@link AutoDetections} instance suitable for the
     * {@code EntityGeneratorConfig.detections(...)} call, layered
     * with the caller-supplied {@link PersistenceConfig} and
     * {@link CachedConfig} (both come from the entity metadata, not
     * from this bundle).
     *
     * @param  persistenceConfig the entity's persistence config
     * @param  cachedConfig      the entity's cached config
     * @return                   the composed {@link AutoDetections}
     */
    public AutoDetections toAutoDetections(final PersistenceConfig persistenceConfig, final CachedConfig cachedConfig) {

        return new AutoDetections(schemaConfig, businessKeyConfig, elementCollections, jsonColumns, persistenceConfig,
            cachedConfig);
    }

    /**
     * Pre-resolved composite-key information.
     *
     * <p>
     * When the source type declares two or more
     * {@code @CompositeKey} components, {@code type} carries the
     * generated composite-key class name and {@code companionFile}
     * holds its pre-generated {@link JavaFile} (the caller emits
     * it alongside the entity). {@code fieldNames} lists the
     * record-component names forming the composite key; callers
     * must exclude them from the entity's non-id property
     * extraction. When no composite key is present, {@link #NONE}
     * is returned — all three fields are {@code null} / empty.
     * </p>
     *
     * <p>
     * A strongly-typed identifier ({@code @Id(stronglyTyped = true)}
     * or a single-component record id type) resolves to a
     * single-component {@code CompositeKeyInfo} whose {@code type} is
     * the generated {@code {Entity}IdEmbeddable} and whose
     * {@code stronglyTyped} carrier is non-{@code null}. The
     * {@code companionFile} is {@code null} in that case — the
     * embeddable and the optional {@code {Entity}Id} domain record are
     * built by the emitting processor through
     * {@link StronglyTypedIdCompanions} so the inner field receives the
     * caller's vendor id-generation annotations.
     * </p>
     *
     * @param  type          the key class name, or {@code null} when no
     *                       composite / strongly-typed key is present
     * @param  companionFile the pre-generated composite-key class to
     *                       emit alongside the entity, or {@code null}
     *                       (always {@code null} for strongly-typed ids)
     * @param  fieldNames    the source record-component names to exclude
     *                       from non-id property extraction (empty when
     *                       absent)
     * @param  components    the ordered key components (field name plus
     *                       JavaPoet type), used to drive the generated
     *                       path-variable converter (empty when absent)
     * @param  stronglyTyped the strongly-typed-id carrier (detection
     *                       plus id-strategy config), or {@code null}
     *                       for a multi-component {@code @CompositeKey}
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record CompositeKeyInfo(
        @Nullable ClassName type, @Nullable JavaFile companionFile, List<String> fieldNames,
        List<CompositeKeyClassGenerator.KeyComponent> components, @Nullable StronglyTypedKey stronglyTyped) {

        /** The sentinel used when no composite key is present. */
        public static final CompositeKeyInfo NONE = new CompositeKeyInfo(null, null, List.of(), List.of(), null);

        /**
         * Creates a multi-component {@code @CompositeKey} info (no
         * strongly-typed carrier).
         *
         * @param type          the composite-key class name.
         * @param companionFile the pre-generated composite-key class.
         * @param fieldNames    the ordered composite-key field names.
         * @param components    the ordered composite-key components
         *                      (field name plus JavaPoet type), used to
         *                      drive the generated path-variable
         *                      converter.
         */
        public CompositeKeyInfo(
            @Nullable final ClassName type, @Nullable final JavaFile companionFile, final List<String> fieldNames,
            final List<CompositeKeyClassGenerator.KeyComponent> components) {

            this(type, companionFile, fieldNames, components, null);
        }

        /**
         * Creates a key info with defensive copies of its ordered
         * field-name and component lists.
         *
         * @param type          the key class name.
         * @param companionFile the pre-generated composite-key class.
         * @param fieldNames    the ordered key field names.
         * @param components    the ordered key components (field name
         *                      plus JavaPoet type), used to drive the
         *                      generated path-variable converter.
         * @param stronglyTyped the strongly-typed-id carrier, or
         *                      {@code null} for a composite key.
         */
        public CompositeKeyInfo {

            fieldNames = List.copyOf(fieldNames);
            components = List.copyOf(components);
        }

        /**
         * Returns whether this key info describes a strongly-typed
         * identifier (vs a multi-component {@code @CompositeKey}).
         *
         * @return {@code true} when the strongly-typed carrier is set
         */
        public boolean isStronglyTyped() {

            return stronglyTyped != null;
        }

        /**
         * Returns {@code true} when this composite-key info
         * actually carries a resolved key (i.e. not {@link #NONE}).
         *
         * @return {@code true} when a composite key is present
         */
        public boolean isPresent() {

            return type != null;
        }
    }

    /**
     * Carries the strongly-typed-identifier detection and id-strategy
     * config so the emitting processor can build the embeddable
     * wrapper and (explicit mode) the plain domain record through
     * {@link StronglyTypedIdCompanions} with an
     * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext}
     * built from its own entity configuration.
     *
     * @param  detection        the strongly-typed detection
     * @param  idStrategyConfig the {@code @Id} strategy config
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record StronglyTypedKey(StronglyTypedIdDetector.Detection detection, IdStrategyConfig idStrategyConfig) {}
}
