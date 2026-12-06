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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Shapes the declared properties of a generated R2DBC entity into its mapped fields.
 *
 * <p>
 * A scalar becomes a column field, a relationship a transient field the adapter fills from the related table. Kept
 * out of the entity generator, which decides what the entity holds, so that class holds only that decision.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec field = R2dbcEntityFields.storedField(property);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcEntityClassGenerator
 * @since  0.9.0
 */
final class R2dbcEntityFields {

    /** The {@code java.util.Set} a collection association is held in. */
    private static final ClassName SET_TYPE = ClassName.get("java.util", "Set");

    private R2dbcEntityFields() {

        // Not instantiable
    }

    static FieldSpec columnField(final PropertyDescriptor property) {

        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(columnAnnotation(property))
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addAnnotations(AnnotationSpecs.beanValidation(property.annotations()))
            .build();
    }

    // A relationship is not a column: Spring Data R2DBC maps none, and the adapter fills the field from
    // the related table. Marking it transient keeps the mapping layer from looking for a column behind
    // it — and is why the persistence constructor carries the scalars and the foreign keys but never the
    // relationship, since a transient property cannot be a persistence-constructor argument.
    static FieldSpec storedField(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return columnField(property);
        }
        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(R2dbcClassNames.TRANSIENT)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    static AnnotationSpec columnAnnotation(final PropertyDescriptor property) {

        return AnnotationSpec.builder(R2dbcClassNames.COLUMN)
            .addMember("value", "$S", NamingConventions.toSnakeCase(property.fieldName()))
            .build();
    }

    static PropertyDescriptor asEntityTyped(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return property;
        }
        return new PropertyDescriptor(property.fieldName(), relationshipFieldType(property.relationship()),
            property.annotations(), property.isEnum(), property.isEmbeddable(), property.isAutoEmbeddable(),
            property.relationship());
    }

    static TypeName relationshipFieldType(final RelationshipDescriptor relationship) {

        if (relationship.isCollection()) {

            return ParameterizedTypeName.get(SET_TYPE, relationship.targetEntityType());
        }
        return relationship.targetEntityType();
    }
}
