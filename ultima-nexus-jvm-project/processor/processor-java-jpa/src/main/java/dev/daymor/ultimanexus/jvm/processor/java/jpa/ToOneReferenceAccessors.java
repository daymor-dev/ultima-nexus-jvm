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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the pair of accessors that carry a lazy to-one relationship of a
 * generated entity over JSON as an id reference.
 *
 * <p>
 * A lazy to-one is never put on the wire as the related row: reading it would
 * load that row, and a body naming it would write one. It travels as
 * {@code {"id": ...}} in both directions through accessors of its own. The read
 * hands out a stub carrying only the identifier, taken without initialising the
 * row, so no proxy is serialised; the write keeps only the identifier of what
 * the body names, which the persistence adapter resolves to the related row by
 * id.
 * </p>
 *
 * {@snippet :
 *
 * if (ToOneReferenceAccessors.isLazyToOne(property)) {
 *
 *     ToOneReferenceAccessors.addTo(entityBuilder, property);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ToOneReferenceAccessors {

    /** Package of the Jackson annotations the accessors carry. */
    private static final String JACKSON_ANNOTATION_PKG = "com.fasterxml.jackson.annotation";

    /** {@code @JsonProperty} naming the JSON member an accessor stands for. */
    private static final ClassName JSON_PROPERTY = ClassName.get(JACKSON_ANNOTATION_PKG, "JsonProperty");

    /** {@code @JsonIncludeProperties} keeping only the identifier of a related entity on the wire. */
    private static final ClassName JSON_INCLUDE_PROPERTIES
        = ClassName.get(JACKSON_ANNOTATION_PKG, "JsonIncludeProperties");

    /** The member name of a single-valued annotation attribute. */
    private static final String ANNOTATION_VALUE = "value";

    /** The parameter of the accessor that takes a reference. */
    private static final String REFERENCE_PARAM = "reference";

    /** The JSON member of a related entity a reference carries. */
    private static final String REFERENCE_MEMBER = "id";

    /** The body of the accessor that takes a reference. */
    private static final String ASSIGNMENT = "this.$N = $N";

    private ToOneReferenceAccessors() {

        // Not instantiable
    }

    /**
     * Returns whether the property is a to-one relationship fetched lazily.
     *
     * @param  property the property to inspect.
     * @return          {@code true} for a lazy to-one relationship.
     */
    static boolean isLazyToOne(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isToOne() && property.relationship().isLazy();
    }

    /**
     * Adds the read and write accessor of the property's id reference.
     *
     * @param builder  the entity class under construction.
     * @param property the lazy to-one relationship property.
     */
    static void addTo(final TypeSpec.Builder builder, final PropertyDescriptor property) {

        final String fieldName = property.fieldName();
        final TypeName referenceType = property.type();

        builder.addMethod(MethodSpec.methodBuilder(fieldName + "Reference")
            .addAnnotation(jsonProperty(fieldName))
            .addAnnotation(includeOnlyIdentifier())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(referenceType)
            .addStatement("return $N == null ? null : $T.builder().id($N.getId()).build()", fieldName, referenceType,
                fieldName)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(REFERENCE_PARAM + NamingConventions.capitalize(fieldName))
            .addAnnotation(jsonProperty(fieldName))
            .addAnnotation(includeOnlyIdentifier())
            .returns(void.class)
            .addParameter(ParameterSpec.builder(referenceType, REFERENCE_PARAM)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGNMENT, fieldName, REFERENCE_PARAM)
            .build());
    }

    private static AnnotationSpec jsonProperty(final String member) {

        return AnnotationSpec.builder(JSON_PROPERTY).addMember(ANNOTATION_VALUE, "$S", member).build();
    }

    private static AnnotationSpec includeOnlyIdentifier() {

        return AnnotationSpec.builder(JSON_INCLUDE_PROPERTIES)
            .addMember(ANNOTATION_VALUE, "$S", REFERENCE_MEMBER)
            .build();
    }
}
