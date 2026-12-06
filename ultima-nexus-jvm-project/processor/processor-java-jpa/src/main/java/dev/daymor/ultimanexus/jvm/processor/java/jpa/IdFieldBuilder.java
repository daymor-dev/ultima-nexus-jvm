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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Builds the JPA identifier field ({@code @Id}) for generated entity
 * classes.
 *
 * <p>
 * This builder adds the standard JPA annotations
 * ({@code @Id}, {@code @GeneratedValue}, {@code @Column}) with
 * sensible defaults while preserving any user-supplied annotations
 * already present on the source id element. Strategy-specific
 * annotations (e.g., Hibernate {@code @UuidGenerator} for UUIDv7,
 * {@code @SequenceGenerator} for SEQUENCE) are delegated to
 * {@link IdStrategyAnnotations} for reuse.
 * </p>
 *
 * {@snippet :
 *
 * List<AnnotationSpec> userAnnotations = ElementInspector.collectAnnotations(idElement, excluded);
 *
 * IdStrategyConfig config = IdStrategyConfig.resolve(typeElement);
 *
 * FieldSpec idField = IdFieldBuilder.build(idType, userAnnotations, Modifier.PRIVATE, config);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class IdFieldBuilder {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The JPA {@code @Id} annotation. */
    private static final ClassName JPA_ID = ClassName.get(JAKARTA_PERSISTENCE, "Id");

    /** The JPA {@code @GeneratedValue} annotation. */
    private static final ClassName JPA_GENERATED_VALUE = ClassName.get(JAKARTA_PERSISTENCE, "GeneratedValue");

    /** The JPA {@code @Column} annotation. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** The field name for the entity identifier. */
    private static final String ID_FIELD_NAME = "id";

    /** The member name for annotation name attributes. */
    private static final String NAME_MEMBER = "name";

    private IdFieldBuilder() {}

    /**
     * Builds the JPA id field with default strategy detection.
     *
     * <p>
     * Convenience overload using {@link IdStrategyConfig#DEFAULT}.
     * </p>
     *
     * {@snippet :
     *
     * FieldSpec idField = IdFieldBuilder.build(TypeName.get(UUID.class), List.of());
     * }
     *
     * @param  idType          the type of the identifier
     * @param  userAnnotations annotations from the source id
     *                         element
     * @return                 the fully annotated id field spec
     */
    public static FieldSpec build(final TypeName idType, final List<AnnotationSpec> userAnnotations) {

        return build(idType, userAnnotations, Modifier.PRIVATE, IdStrategyConfig.DEFAULT);
    }

    /**
     * Builds a JPA {@code @Id} field with the given access and
     * default strategy.
     *
     * @param  idType          the identifier type
     * @param  userAnnotations source annotations
     * @param  access          the field access modifier
     * @return                 the id field spec
     */
    public static
        FieldSpec build(final TypeName idType, final List<AnnotationSpec> userAnnotations, final Modifier access) {

        return build(idType, userAnnotations, access, IdStrategyConfig.DEFAULT);
    }

    /**
     * Builds a JPA {@code @Id} field with explicit strategy
     * configuration.
     *
     * <p>
     * The field always receives {@code @Id}. If the user has not
     * already supplied {@code @GeneratedValue}, {@code @Column},
     * or {@code @Nullable}, strategy-appropriate defaults are
     * added based on the {@link IdStrategyConfig}.
     * </p>
     *
     * {@snippet :
     *
     * IdStrategyConfig config = IdStrategyConfig.resolve(typeElement);
     *
     * FieldSpec idField = IdFieldBuilder.build(idType, userAnnotations, Modifier.PRIVATE, config);
     * }
     *
     * @param  idType          the identifier type
     * @param  userAnnotations source annotations
     * @param  access          the field access modifier
     * @param  strategyConfig  the ID strategy configuration
     * @return                 the id field spec
     */
    public static FieldSpec build(
        final TypeName idType, final List<AnnotationSpec> userAnnotations, final Modifier access,
        final IdStrategyConfig strategyConfig) {

        return builder(idType, userAnnotations, access, strategyConfig).build();
    }

    /**
     * Builds the JPA {@code @Id} {@link FieldSpec.Builder} without
     * finalising it, so callers (or SPI extensions) can contribute
     * additional annotations before the field is added to the
     * enclosing type.
     *
     * @param  idType          the identifier type
     * @param  userAnnotations source annotations
     * @param  access          the field access modifier
     * @param  strategyConfig  the ID strategy configuration
     * @return                 the unbuilt id field builder
     */
    public static FieldSpec.Builder builder(
        final TypeName idType, final List<AnnotationSpec> userAnnotations, final Modifier access,
        final IdStrategyConfig strategyConfig) {

        final FieldSpec.Builder fieldBuilder = FieldSpec.builder(idType, ID_FIELD_NAME, access).addAnnotation(JPA_ID);

        boolean hasGeneratedValue = false;
        boolean hasColumn = false;
        boolean hasNullable = false;

        for (final AnnotationSpec annotation: userAnnotations) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_GENERATED_VALUE)) {

                hasGeneratedValue = true;
            }

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                hasColumn = true;
            }

            if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.NULLABLE)) {

                hasNullable = true;
            }
            fieldBuilder.addAnnotation(annotation);
        }

        if (!hasGeneratedValue) {

            IdStrategyAnnotations.apply(fieldBuilder, idType, strategyConfig);
        }

        if (!hasColumn) {

            addColumnAnnotation(fieldBuilder, strategyConfig);
        }

        if (!hasNullable) {

            fieldBuilder.addAnnotation(ProcessorClassNames.NULLABLE);
        }
        return fieldBuilder;
    }

    private static void addColumnAnnotation(final FieldSpec.Builder fieldBuilder, final IdStrategyConfig config) {

        final AnnotationSpec.Builder column = AnnotationSpec.builder(JPA_COLUMN).addMember("nullable", "false");

        if (!config.columnName().isEmpty()) {

            column.addMember(NAME_MEMBER, "$S", config.columnName());
        }
        fieldBuilder.addAnnotation(column.build());
    }
}
