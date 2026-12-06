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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Names the foreign-key field a generated R2DBC entity maps for each of its
 * to-one relationships.
 *
 * <p>
 * Spring Data R2DBC maps no association, so a to-one relationship cannot be the
 * column it is stored in. The entity therefore carries the key as a plain mapped
 * field beside the relationship: the row is written with its foreign key in the
 * same statement, and read back with it, so the adapter can load every
 * referenced row of a page in one query instead of two per row. The entity
 * generator declares the field and the adapter generator reads it, and both
 * take the name from here.
 * </p>
 *
 * {@snippet :
 *
 * for (PropertyDescriptor reference: R2dbcReferenceKeys.references(metadata)) {
 *
 *     String accessor = R2dbcReferenceKeys.keyName(reference); // "albumId"
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcEntityClassGenerator
 * @since  0.9.0
 */
public final class R2dbcReferenceKeys {

    /** The annotation member naming the mapped column. */
    private static final String VALUE = "value";

    /** The suffix the key field's name carries after the relationship's. */
    private static final String KEY_SUFFIX = "Id";

    private R2dbcReferenceKeys() {

        // Not instantiable
    }

    /**
     * Returns the entity's to-one relationships, in declaration order.
     *
     * @param  metadata the entity.
     * @return          the relationships stored as a foreign key on its row.
     */
    public static List<PropertyDescriptor> references(final EntityMetadata metadata) {

        return metadata.properties()
            .stream()
            .filter(property -> property.isRelationship() && property.relationship().isToOne())
            .toList();
    }

    /**
     * Returns the name of the field, and of its accessor, holding a
     * relationship's foreign key.
     *
     * @param  reference the to-one relationship.
     * @return           the key field name.
     */
    public static String keyName(final PropertyDescriptor reference) {

        return keyName(reference.fieldName());
    }

    /**
     * Returns the name of the key field a to-one relationship of the given
     * name is stored in, for a caller that knows the relationship only by
     * name — the related entity's back reference a collection is mapped by.
     *
     * {@snippet :
     *
     * String key = R2dbcReferenceKeys.keyName("album"); // "albumId"
     * }
     *
     * @param  relationshipName the to-one relationship's field name.
     * @return                  the key field's name.
     */
    public static String keyName(final String relationshipName) {

        return relationshipName + KEY_SUFFIX;
    }

    /**
     * Returns the key field of every to-one relationship, as the plain
     * properties a persistence constructor binds.
     *
     * @param  metadata the entity.
     * @param  keyType  the type a foreign key is held as.
     * @return          one property per to-one relationship.
     */
    static List<PropertyDescriptor> keyProperties(final EntityMetadata metadata, final TypeName keyType) {

        return references(metadata).stream()
            .map(reference -> new PropertyDescriptor(keyName(reference), keyType, List.of(), false, false, false, null))
            .toList();
    }

    // The foreign key a to-one relationship is stored in, mapped as a column of the row: the row is then
    // written with its reference in one statement and read back with it, which is what lets the adapter
    // load a page's references in a single query. It stays private with a package-private accessor, so a
    // serializer that puts the entity on the wire does not grow a second copy of the reference.
    static FieldSpec keyField(final PropertyDescriptor reference, final TypeName idType) {

        return FieldSpec.builder(idType, keyName(reference), Modifier.PRIVATE)
            .addAnnotation(AnnotationSpec.builder(R2dbcClassNames.COLUMN)
                .addMember(VALUE, "$S", ForeignKeyColumns.of(reference))
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    static MethodSpec keyAccessor(final PropertyDescriptor reference, final TypeName idType) {

        final String key = keyName(reference);

        return MethodSpec.methodBuilder(key)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(idType)
            .addStatement("return $N", key)
            .build();
    }

    // Derived from the reference rather than taken as an argument, so an instance built from a reference
    // can never disagree with the key it is written with.
    static MethodSpec withDerivedKeys(final EntityMetadata metadata, final MethodSpec allArgs) {

        final MethodSpec.Builder constructor = allArgs.toBuilder();

        for (final PropertyDescriptor reference: references(metadata)) {

            constructor.addStatement("this.$N = $N == null ? null : $N.getId()", keyName(reference),
                reference.fieldName(), reference.fieldName());
        }
        return constructor.build();
    }
}
