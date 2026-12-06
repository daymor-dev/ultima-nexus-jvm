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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;

/**
 * Emits the JPA generation-strategy annotations for an identifier
 * field, given an {@link IdStrategyConfig}.
 *
 * <p>
 * Shared between {@link IdFieldBuilder} (flat id fields on
 * generated entities) and
 * {@link CompositeKeyClassGenerator} (inner value fields of a
 * strongly-typed ID wrapper). Vendor strategies ({@code "UUIDv7"}
 * with Hibernate {@code @UuidGenerator}, {@code "TSID"} with
 * Hypersistence {@code @Tsid}) are contributed by vendor SPI
 * extensions — this class emits only the JPA-standard
 * {@code @GeneratedValue} / {@code @SequenceGenerator} payload
 * (including the no-arg {@code @GeneratedValue} that pairs with
 * Hibernate's {@code @UuidGenerator} on UUIDv7 fields).
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec.Builder fieldBuilder = FieldSpec.builder(TypeName.get(UUID.class), "value");
 *
 * IdStrategyAnnotations.apply(fieldBuilder, TypeName.get(UUID.class), IdStrategyConfig.DEFAULT);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class IdStrategyAnnotations {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The JPA {@code @GeneratedValue} annotation. */
    private static final ClassName JPA_GENERATED_VALUE = ClassName.get(JAKARTA_PERSISTENCE, "GeneratedValue");

    /** The JPA {@code GenerationType} enum. */
    private static final ClassName JPA_GENERATION_TYPE = ClassName.get(JAKARTA_PERSISTENCE, "GenerationType");

    /** The JPA {@code @SequenceGenerator} annotation. */
    private static final ClassName JPA_SEQUENCE_GENERATOR = ClassName.get(JAKARTA_PERSISTENCE, "SequenceGenerator");

    /** The strategy member name for GeneratedValue. */
    private static final String STRATEGY_MEMBER = "strategy";

    /** The JavaPoet type-enum format pattern. */
    private static final String TYPE_ENUM_FORMAT = "$T.$L";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The JPA SEQUENCE generation type literal. */
    private static final String GEN_SEQUENCE = "SEQUENCE";

    /** The JPA IDENTITY generation type literal. */
    private static final String GEN_IDENTITY = "IDENTITY";

    private IdStrategyAnnotations() {}

    /**
     * Applies the strategy-specific JPA/Hibernate annotations to
     * the given field builder.
     *
     * @param fieldBuilder the field builder to decorate
     * @param idType       the identifier type (used for AUTO
     *                     strategy resolution)
     * @param config       the ID strategy configuration
     */
    public static
        void apply(final FieldSpec.Builder fieldBuilder, final TypeName idType, final IdStrategyConfig config) {

        final String effectiveStrategy = config.resolveEffectiveStrategy(idType);

        switch (effectiveStrategy) {

            case "UUIDv7" -> fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_GENERATED_VALUE).build());

            case "UUIDv4" -> addSimpleGeneratedValue(fieldBuilder, "UUID");

            case "TSID" -> {

                // JPA emits nothing; the Hibernate SPI extension
                // contributes Hypersistence's {@code @Tsid}.
            }

            case GEN_SEQUENCE -> addSequence(fieldBuilder, config);

            case GEN_IDENTITY -> addSimpleGeneratedValue(fieldBuilder, GEN_IDENTITY);

            default -> addSimpleGeneratedValue(fieldBuilder, "AUTO");
        }
    }

    private static void addSimpleGeneratedValue(final FieldSpec.Builder fieldBuilder, final String generationType) {

        fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_GENERATED_VALUE)
            .addMember(STRATEGY_MEMBER, TYPE_ENUM_FORMAT, JPA_GENERATION_TYPE, generationType)
            .build());
    }

    private static void addSequence(final FieldSpec.Builder fieldBuilder, final IdStrategyConfig config) {

        final String generatorName = config.generatorName();

        fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_GENERATED_VALUE)
            .addMember(STRATEGY_MEMBER, TYPE_ENUM_FORMAT, JPA_GENERATION_TYPE, GEN_SEQUENCE)
            .addMember("generator", "$S", generatorName)
            .build());

        fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_SEQUENCE_GENERATOR)
            .addMember(NAME_MEMBER, "$S", generatorName)
            .addMember("sequenceName", "$S", config.sequenceName())
            .addMember("allocationSize", "$L", config.allocationSize())
            .build());
    }
}
