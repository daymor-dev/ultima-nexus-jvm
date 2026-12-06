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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Contributes plain JPA 3.2 detection hooks to the base processor.
 *
 * <p>
 * Emission of JPA annotations ({@code @Entity},
 * {@code @Table}, {@code @Column}, {@code @ManyToOne}, …) lives
 * inside the {@code processor-java-jpa} module directly (see
 * {@code EntityClassGenerator} and {@code EntityAnnotationBuilder})
 * because every JPA-based processor in the framework is already a
 * member of that module. What this extension adds to the SPI are
 * the <em>detection</em> hooks that the vendor-neutral
 * {@code processor-java-common} extraction pipeline needs to
 * classify user types and fields without importing
 * {@code jakarta.persistence}:
 * </p>
 * <ul>
 * <li>{@link #isEntityType(SourceType)} — type has
 * {@code jakarta.persistence.Entity}.</li>
 * <li>{@link #isEmbeddableType(SourceType)} — type has
 * {@code jakarta.persistence.Embeddable}.</li>
 * <li>{@link #suppressesAutoDetection(SourceAnnotation)} — field
 * already carries an explicit JPA mapping annotation (for example
 * {@code @Transient}, {@code @Column}, {@code @ManyToOne}) so the
 * auto-detector must not infer anything.</li>
 * </ul>
 *
 * <p>
 * The extension runs at the default order
 * ({@link EntityGenerationExtension#DEFAULT_ORDER}); Hibernate (200)
 * and Spring auditing (300) register after it.
 * </p>
 *
 * {@snippet :
 *
 * // ServiceLoader discovers this class via
 * // META-INF/services/dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension
 * EntityGenerationExtension jpa = new JpaEntityGenerationExtension();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JpaEntityGenerationExtension implements EntityGenerationExtension {

    /** The {@code jakarta.persistence} package prefix (with trailing dot). */
    private static final String JPA_PACKAGE_PREFIX = "jakarta.persistence.";

    /** FQN of {@code jakarta.persistence.Entity}. */
    private static final String ENTITY_FQN = JPA_PACKAGE_PREFIX + "Entity";

    /** FQN of {@code jakarta.persistence.Embeddable}. */
    private static final String EMBEDDABLE_FQN = JPA_PACKAGE_PREFIX + "Embeddable";

    /**
     * JPA annotation simple names that, when present on a user
     * field, signal an explicit mapping and must suppress
     * auto-detection.
     */
    private static final Set<String> SUPPRESSING_JPA_SIMPLE_NAMES
        = Set.of("Transient", "Basic", "Column", "Enumerated", "Lob", "Id", "Version", "OneToOne", "ManyToOne",
            "OneToMany", "ManyToMany", "ElementCollection", "Embedded", "EmbeddedId");

    @Override
    public boolean isEntityType(final SourceType sourceType) {

        return sourceType.hasAnnotation(ENTITY_FQN);
    }

    @Override
    public boolean isEmbeddableType(final SourceType sourceType) {

        return sourceType.hasAnnotation(EMBEDDABLE_FQN);
    }

    @Override
    public boolean suppressesAutoDetection(final SourceAnnotation annotation) {

        final String fqn = annotation.qualifiedName();
        return fqn.startsWith(JPA_PACKAGE_PREFIX)
            && SUPPRESSING_JPA_SIMPLE_NAMES.contains(fqn.substring(fqn.lastIndexOf('.') + 1));
    }

    @Override
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        if (metadata.versioned()) {

            return List.of(new SpecialColumn("version", "bigint", false, "0"));
        }
        return List.of();
    }

    @Override
    public List<SpecialColumn> specialColumns(
        final EntityMetadata metadata, final SourceType sourceType, final SourceEnvironment environment) {

        final List<SpecialColumn> columns = new ArrayList<>(specialColumns(metadata));
        final SchemaConfig.FullTextSearchConfig fullText
            = SchemaConfigResolver.resolve(sourceType, environment).fullTextSearch();

        if (!fullText.isEmpty()) {

            // The entity declares a generated tsvector column; a migration that omits it produces a
            // schema every read of the table fails against, since Hibernate always selects it.
            columns.add(new SpecialColumn(FullTextSearchGenerator.SEARCH_VECTOR_COLUMN,
                FullTextSearchGenerator.buildColumnDefinition(fullText), true));
        }
        return List.copyOf(columns);
    }
}
