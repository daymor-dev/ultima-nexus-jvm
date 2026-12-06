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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * The audit properties of an auditable relational entity that is not mapped by an ORM (Spring Data JDBC, jOOQ).
 *
 * <p>
 * An {@code auditable = true} entity records when and by whom its row was created and last modified, under the same
 * four names and columns the JPA stack uses -- {@code createdAt}, {@code lastModifiedAt}, {@code createdBy},
 * {@code lastModifiedBy} -- so the generated migration, the entity mapper's managed-column ignore list and the
 * {@code Last-Modified} validator address them identically on every store. The domain type carries none of them: the
 * entity owns them and the store adapter stamps them on every write.
 * </p>
 *
 * <p>
 * The two creation properties are insert-only: a row is created once, so no later write may change them, and a
 * replacement built from the domain model, which does not carry them, must not blank them.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> withAudit = RelationalAuditFields.appendTo(metadata, scalars);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalVersionField
 * @since  0.9.0
 */
public final class RelationalAuditFields {

    /** The creation-instant property. */
    public static final String CREATED_AT = "createdAt";

    /** The last-modification-instant property. */
    public static final String LAST_MODIFIED_AT = "lastModifiedAt";

    /** The creator property. */
    public static final String CREATED_BY = "createdBy";

    /** The last-modifier property. */
    public static final String LAST_MODIFIED_BY = "lastModifiedBy";

    /** The four audit properties. */
    private static final Set<String> ALL = Set.of(CREATED_AT, LAST_MODIFIED_AT, CREATED_BY, LAST_MODIFIED_BY);

    /** The properties a creation sets and nothing afterwards changes. */
    private static final Set<String> CREATED = Set.of(CREATED_AT, CREATED_BY);

    private RelationalAuditFields() {

        // Not instantiable
    }

    /**
     * Appends the audit properties to the properties of an auditable entity.
     *
     * @param  metadata   the entity metadata.
     * @param  properties the properties the entity holds.
     * @return            the properties unchanged for an entity that is not auditable, otherwise with the four audit
     *                    properties last.
     */
    public static
        List<PropertyDescriptor> appendTo(final EntityMetadata metadata, final List<PropertyDescriptor> properties) {

        if (!metadata.auditable()) {

            return properties;
        }
        final List<PropertyDescriptor> combined = new ArrayList<>(properties);
        combined.add(property(CREATED_AT, TypeName.get(Instant.class)));
        combined.add(property(LAST_MODIFIED_AT, TypeName.get(Instant.class)));
        combined.add(property(CREATED_BY, TypeName.get(String.class)));
        combined.add(property(LAST_MODIFIED_BY, TypeName.get(String.class)));

        return List.copyOf(combined);
    }

    /**
     * Returns whether the property is one of the audit properties this class added.
     *
     * @param  metadata the entity metadata.
     * @param  property a property of the entity.
     * @return          {@code true} when the entity is auditable and the property is one of its audit properties.
     */
    public static boolean isAudit(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.auditable() && ALL.contains(property.fieldName());
    }

    /**
     * Declares an audit field.
     *
     * @param  property   the audit property.
     * @param  column     the vendor's column-mapping annotation.
     * @param  insertOnly the vendor's insert-only annotation, applied to the creation properties.
     * @return            the field.
     */
    public static
        FieldSpec field(final PropertyDescriptor property, final ClassName column, final ClassName insertOnly) {

        final FieldSpec.Builder field = FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE);

        if (CREATED.contains(property.fieldName())) {

            field.addAnnotation(insertOnly);
        }
        return field.addAnnotation(AnnotationSpec.builder(column)
            .addMember("value", "$S", NamingConventions.toSnakeCase(property.fieldName()))
            .build()).addAnnotation(ProcessorClassNames.NULLABLE).build();
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }
}
