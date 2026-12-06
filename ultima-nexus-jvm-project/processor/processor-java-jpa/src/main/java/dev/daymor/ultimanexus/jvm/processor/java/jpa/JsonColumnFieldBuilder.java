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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;

/**
 * Builds JSON-column fields for generated entity classes with the
 * JPA-portable baseline: carries over user-placed annotations and
 * stamps {@code @Column(nullable = false)} on non-nullable
 * components. Vendor-specific JSON mapping (for example,
 * Hibernate's {@code @JdbcTypeCode(SqlTypes.JSON)}) is appended by
 * the {@code HibernateEntityGenerationExtension} SPI hook on
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension#contributeScalarField}.
 *
 * {@snippet :
 *
 * FieldSpec field = JsonColumnFieldBuilder.build(property, Modifier.PRIVATE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JsonColumnFieldBuilder {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** JPA {@code @Column}. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** Boolean literal {@code "false"}. */
    private static final String FALSE_LITERAL = "false";

    private JsonColumnFieldBuilder() {}

    /**
     * Builds a JSON-column field for the given record component.
     *
     * @param  property    the property descriptor for the record
     *                     component
     * @param  fieldAccess the field access modifier
     * @return             the generated field spec
     */
    public static FieldSpec build(final PropertyDescriptor property, final Modifier fieldAccess) {

        return buildBuilder(property, fieldAccess).build();
    }

    /**
     * Builds a JSON-column {@link FieldSpec.Builder} so the caller
     * can dispatch SPI hooks (e.g., Hibernate's
     * {@code @JdbcTypeCode(SqlTypes.JSON)}) before finalising.
     *
     * @param  property    the property descriptor for the record
     *                     component
     * @param  fieldAccess the field access modifier
     * @return             the field-spec builder
     */
    public static FieldSpec.Builder buildBuilder(final PropertyDescriptor property, final Modifier fieldAccess) {

        final FieldSpec.Builder fieldBuilder = FieldSpec.builder(property.type(), property.fieldName(), fieldAccess);

        boolean hasColumn = false;

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                hasColumn = true;
            }
            fieldBuilder.addAnnotation(annotation);
        }

        if (!hasColumn && !property.isNullable()) {

            fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_COLUMN).addMember("nullable", FALSE_LITERAL).build());
        }

        return fieldBuilder;
    }
}
