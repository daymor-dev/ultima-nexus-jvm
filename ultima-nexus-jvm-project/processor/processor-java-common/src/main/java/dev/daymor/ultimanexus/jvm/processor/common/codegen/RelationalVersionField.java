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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * The optimistic-locking {@code version} property of a versioned
 * Spring Data relational entity (R2DBC and JDBC).
 *
 * <p>
 * Spring Data R2DBC and JDBC treat a {@code @Version} property as the entity's
 * optimistic lock: a {@code null} version marks the entity new and its insert
 * stores {@code 0}, and every update is {@code WHERE version = ?} with the next
 * value, failing with an {@code OptimisticLockingFailureException} when no row
 * matches. The mappers, the response model and the conditional writers address
 * the property as {@code version}, so the entity declares it under that name,
 * mapped to the {@code version} column the migration adds.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> withVersion = RelationalVersionField.appendTo(metadata, scalars);
 * }
 *
 * @author Malcolm Rozé
 * @see    PlainPojoEntityEmitter
 * @since  0.9.0
 */
public final class RelationalVersionField {

    /** The property and column name. */
    private static final String VERSION = "version";

    private RelationalVersionField() {

        // Not instantiable
    }

    /**
     * Appends the version property to the properties of a versioned entity.
     *
     * @param  metadata   the entity metadata.
     * @param  properties the properties the entity holds.
     * @return            the properties unchanged for an unversioned entity,
     *                    otherwise with the version property last.
     */
    public static
        List<PropertyDescriptor> appendTo(final EntityMetadata metadata, final List<PropertyDescriptor> properties) {

        if (!metadata.versioned()) {

            return properties;
        }
        final List<PropertyDescriptor> combined = new ArrayList<>(properties);
        combined.add(new PropertyDescriptor(VERSION, TypeName.get(Long.class), List.of(), false, false, false, null));

        return List.copyOf(combined);
    }

    /**
     * Returns whether the property is the version property this class added.
     *
     * @param  metadata the entity metadata.
     * @param  property a property of the entity.
     * @return          {@code true} when the entity is versioned and the property is its version.
     */
    public static boolean isVersion(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.versioned() && VERSION.equals(property.fieldName());
    }

    /**
     * Declares the {@code @Version} field.
     *
     * @param  property the version property.
     * @param  version  the vendor's optimistic-locking annotation.
     * @param  column   the vendor's column-mapping annotation.
     * @return          the field.
     */
    public static FieldSpec field(final PropertyDescriptor property, final ClassName version, final ClassName column) {

        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(version)
            .addAnnotation(AnnotationSpec.builder(column)
                .addMember("value", "$S", NamingConventions.toSnakeCase(property.fieldName()))
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }
}
