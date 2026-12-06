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

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAttributeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolved configuration from the {@code @Id} annotation.
 *
 * <p>
 * When no {@code @Id} annotation is present, all fields carry
 * their defaults: strategy is {@code "AUTO"}, sequence is empty,
 * allocation size is 50, column name is empty (framework defaults
 * apply), and {@code stronglyTyped} is {@code false}.
 * </p>
 *
 * {@snippet :
 *
 * IdStrategyConfig config = IdStrategyConfig.resolve(typeElement);
 *
 * FieldSpec idField = IdFieldBuilder.build(idType, userAnnotations, config);
 * }
 *
 * @param  strategy       the ID generation strategy name
 * @param  sequence       the sequence name (SEQUENCE strategy)
 * @param  allocationSize the allocation size (SEQUENCE strategy)
 * @param  columnName     the PK column name override
 * @param  stronglyTyped  whether to generate a strongly-typed ID
 *                        wrapper ({@code @EmbeddedId}) around the
 *                        id field's value
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record IdStrategyConfig(
    String strategy, String sequence, int allocationSize, String columnName, boolean stronglyTyped) {

    /** The fully qualified name of the {@code @Id} annotation. */
    private static final String ID_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Id";

    /** The default allocation size for SEQUENCE strategy. */
    private static final int DEFAULT_ALLOCATION_SIZE = 50;

    /** The AUTO strategy constant. */
    private static final String STRATEGY_AUTO = "AUTO";

    /** The IDENTITY strategy constant. */
    private static final String STRATEGY_IDENTITY = "IDENTITY";

    /** The strategy drawing identifiers from a database sequence. */
    private static final String STRATEGY_SEQUENCE = "SEQUENCE";

    /** The suffix turning a sequence name into its generator's name. */
    private static final String GENERATOR_SUFFIX = "_gen";

    /** The generator name when {@code @Id} names no sequence. */
    private static final String DEFAULT_GENERATOR = "id_seq_gen";

    /** The fully qualified name of {@code java.util.UUID}. */
    private static final String UUID_CLASS_NAME = "java.util.UUID";

    /** The default config when no {@code @Id} annotation is present. */
    public static final IdStrategyConfig DEFAULT
        = new IdStrategyConfig(STRATEGY_AUTO, "", DEFAULT_ALLOCATION_SIZE, "", false);

    /**
     * Resolves the ID strategy configuration from a type element.
     *
     * <p>
     * Reads the {@code @Id} annotation if present, otherwise
     * returns defaults.
     * </p>
     *
     * {@snippet :
     *
     * IdStrategyConfig config = IdStrategyConfig.resolve(typeElement);
     * }
     *
     * @param  typeElement the annotated declaration
     * @return             the resolved configuration
     */
    public static IdStrategyConfig resolve(final SourceType typeElement) {

        if (!SourceAttributeReader.hasAnnotation(typeElement, ID_ANNOTATION_FQN)) {

            return DEFAULT;
        }

        final String strategy = SourceAttributeReader.readStringAttribute(typeElement, ID_ANNOTATION_FQN, "strategy");
        final String sequence = SourceAttributeReader.readStringAttribute(typeElement, ID_ANNOTATION_FQN, "sequence");
        final int allocationSize = SourceAttributeReader.readIntAttribute(typeElement, ID_ANNOTATION_FQN,
            "allocationSize", DEFAULT_ALLOCATION_SIZE);
        final String columnName
            = SourceAttributeReader.readStringAttribute(typeElement, ID_ANNOTATION_FQN, "columnName");
        final boolean stronglyTyped
            = SourceAttributeReader.readBooleanAttribute(typeElement, ID_ANNOTATION_FQN, "stronglyTyped");

        final String resolvedStrategy;

        if (strategy.isEmpty()) {

            resolvedStrategy = STRATEGY_AUTO;
        } else {

            resolvedStrategy = strategy;
        }

        return new IdStrategyConfig(resolvedStrategy, sequence, allocationSize, columnName, stronglyTyped);
    }

    /**
     * Whether the strategy is explicitly set (not AUTO).
     *
     * @return {@code true} if an explicit strategy was requested
     */
    boolean isExplicit() {

        return !STRATEGY_AUTO.equals(strategy);
    }

    /**
     * Whether identifiers are drawn from a database sequence.
     *
     * @return {@code true} for the {@code SEQUENCE} strategy
     */
    boolean drawsFromSequence() {

        return STRATEGY_SEQUENCE.equals(strategy);
    }

    /**
     * The name of the generator the id field's {@code @GeneratedValue}
     * refers to under the {@code SEQUENCE} strategy.
     *
     * @return the generator name
     */
    String generatorName() {

        if (sequence.isEmpty()) {

            return DEFAULT_GENERATOR;
        }
        return sequence + GENERATOR_SUFFIX;
    }

    /**
     * The name of the database sequence identifiers are drawn from under
     * the {@code SEQUENCE} strategy: the declared one, or the generator's
     * name when none is declared.
     *
     * <p>
     * The one name both the generated entity and the generated migration
     * use, so the sequence the migration creates is the one the entity
     * reads.
     * </p>
     *
     * @return the sequence name
     */
    String sequenceName() {

        if (sequence.isEmpty()) {

            return generatorName();
        }
        return sequence;
    }

    /**
     * Resolves the effective strategy based on the ID field type.
     *
     * <p>
     * When strategy is {@code "AUTO"}, the framework picks based
     * on the field type: {@code UUID} fields get {@code "UUIDv7"},
     * {@code Long}/{@code Integer} fields get {@code "IDENTITY"}.
     * </p>
     *
     * @param  idType the ID field type
     * @return        the effective strategy name
     */
    public String resolveEffectiveStrategy(final TypeName idType) {

        if (isExplicit()) {

            return strategy;
        }

        final String typeName = idType.toString();

        if (UUID_CLASS_NAME.equals(typeName)) {

            return "UUIDv7";
        }
        return STRATEGY_IDENTITY;
    }
}
