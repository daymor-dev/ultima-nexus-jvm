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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * A descriptor for a property extracted from a source type during
 * annotation processing.
 *
 * <p>
 * Property descriptors are produced by property extraction utilities
 * and consumed by code generators to produce fields, getters, and
 * builder methods in generated classes. Each descriptor carries the
 * full list of user-provided annotations collected from the source
 * element so that they can be propagated to the generated entity.
 * </p>
 *
 * <p>
 * When the property represents a JPA relationship (e.g.,
 * {@code @ManyToOne}, {@code @OneToMany}), the
 * {@code relationship} field is non-null and carries all
 * relationship-specific metadata.
 * </p>
 *
 * {@snippet :
 *
 * PropertyDescriptor property
 *     = new PropertyDescriptor("name", TypeName.get(String.class), List.of(), false, false, false, null);
 *
 * String fieldName = property.fieldName();             // "name"
 *
 * TypeName type = property.type();                     // String
 *
 * boolean nullable = property.isNullable();            // false
 *
 * boolean isRelation = property.isRelationship();      // false
 * }
 *
 * @param  fieldName        the name of the field
 * @param  type             the JavaPoet type of the field
 * @param  annotations      the user-provided annotations to
 *                          propagate
 * @param  isEnum           whether the property type is an enum
 * @param  isEmbeddable     whether the property type has
 *                          {@code @Embeddable}
 * @param  isAutoEmbeddable whether the property type is
 *                          auto-detected as an embeddable
 *                          value object (non-standard type
 *                          without exclusion annotations)
 * @param  relationship     the relationship metadata, or
 *                          {@code null} if this property is
 *                          not a relationship
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record PropertyDescriptor(
    String fieldName, TypeName type, List<AnnotationSpec> annotations, boolean isEnum, boolean isEmbeddable,
    boolean isAutoEmbeddable, @Nullable RelationshipDescriptor relationship) {

    /**
     * Creates a new property descriptor with a defensive copy
     * of the annotation list.
     *
     * @param fieldName        the name of the field
     * @param type             the JavaPoet type of the field
     * @param annotations      the user-provided annotations to
     *                         propagate
     * @param isEnum           whether the property type is an enum
     * @param isEmbeddable     whether the property type has
     *                         {@code @Embeddable}
     * @param isAutoEmbeddable whether the property type is
     *                         auto-detected as embeddable
     * @param relationship     the relationship metadata or null
     */
    public PropertyDescriptor {

        annotations = List.copyOf(annotations);
    }

    /**
     * Returns whether this property has a {@code @Nullable}
     * annotation.
     *
     * {@snippet :
     *
     * if (property.isNullable()) {
     *
     *     // handle nullable property
     * }
     * }
     *
     * @return {@code true} if the annotations contain a
     *         {@code @Nullable} annotation
     */
    public boolean isNullable() {

        return AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NULLABLE);
    }

    /**
     * Returns whether this property represents a JPA
     * relationship.
     *
     * {@snippet :
     *
     * if (property.isRelationship()) {
     *
     *     RelationshipDescriptor rel = property.relationship();
     *     // handle relationship property
     * }
     * }
     *
     * @return {@code true} if this property has relationship
     *         metadata
     */
    public boolean isRelationship() {

        return relationship != null;
    }
}
