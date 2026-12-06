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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;

/**
 * Decides the width of a text column the way the generated mapping declares
 * it, so the migration creates the column the entity maps.
 *
 * <p>
 * The width is the user's {@code @Column(length)} when given, else the
 * {@code @Size(max)} the property declares, else JPA's default of 255 — the
 * same order the entity generator applies when it writes {@code @Column}.
 * </p>
 *
 * {@snippet :
 *
 * String sqlType = StringColumnLength.sqlTypeOf(property).orElse(null); // "varchar(80)"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StringColumnLength {

    /** JPA's default {@code @Column(length)}. */
    static final int JPA_DEFAULT_LENGTH = 255;

    /** The {@code @Size} and {@code @Column} member naming a maximum. */
    private static final String SIZE_MAX_MEMBER = "max";

    /** The {@code @Column} member naming the width. */
    private static final String LENGTH_MEMBER = "length";

    /** The {@code @Column} member replacing the whole column type. */
    private static final String COLUMN_DEFINITION_MEMBER = "columnDefinition";

    /** {@code jakarta.validation.constraints.Size}. */
    private static final ClassName SIZE = ClassName.get("jakarta.validation.constraints", "Size");

    /** The Jakarta Persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** {@code jakarta.persistence.Column}. */
    private static final ClassName COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** {@code jakarta.persistence.Lob}. */
    private static final ClassName LOB = ClassName.get(JAKARTA_PERSISTENCE, "Lob");

    /** The Java type whose column carries a width. */
    private static final TypeName STRING = ClassName.get(String.class);

    private StringColumnLength() {

        // Not instantiable
    }

    /**
     * Returns the SQL type of a plain text property's column, {@code varchar(n)}.
     *
     * @param  property the property.
     * @return          the type, or {@code null} for a property that is not
     *                  plain text or whose column type the user declares.
     */
    static @Nullable String sqlTypeOf(final PropertyDescriptor property) {

        if (!STRING.equals(property.type().withoutAnnotations())
            || property.isRelationship()
            || AnnotationSpecs.containsAnnotation(property.annotations(), LOB)
            || member(property.annotations(), COLUMN, COLUMN_DEFINITION_MEMBER) != null) {

            return null;
        }
        return "varchar(" + lengthOf(property.annotations()) + ")";
    }

    /**
     * Returns the {@code max} a {@code @Size} annotation declares.
     *
     * @param  size the {@code @Size} annotation.
     * @return      the maximum, or {@code -1} when absent or not a literal.
     */
    static int sizeMax(final AnnotationSpec size) {

        return parse(first(size.members.get(SIZE_MAX_MEMBER)));
    }

    private static int lengthOf(final List<AnnotationSpec> annotations) {

        final int declared = parse(member(annotations, COLUMN, LENGTH_MEMBER));

        if (declared > 0) {

            return declared;
        }

        for (final AnnotationSpec annotation: annotations) {

            if (AnnotationSpecs.hasSimpleName(annotation, SIZE) && sizeMax(annotation) > 0) {

                return sizeMax(annotation);
            }
        }
        return JPA_DEFAULT_LENGTH;
    }

    private static @Nullable
        String member(final List<AnnotationSpec> annotations, final ClassName type, final String name) {

        for (final AnnotationSpec annotation: annotations) {

            if (AnnotationSpecs.hasSimpleName(annotation, type)) {

                return first(annotation.members.get(name));
            }
        }
        return null;
    }

    private static @Nullable String first(final @Nullable List<CodeBlock> blocks) {

        if (blocks == null || blocks.isEmpty()) {

            return null;
        }
        return blocks.getFirst().toString().trim();
    }

    private static int parse(final @Nullable String literal) {

        if (literal == null) {

            return -1;
        }

        try {

            return Integer.parseInt(literal);
        } catch (final NumberFormatException expression) {

            return -1;
        }
    }
}
