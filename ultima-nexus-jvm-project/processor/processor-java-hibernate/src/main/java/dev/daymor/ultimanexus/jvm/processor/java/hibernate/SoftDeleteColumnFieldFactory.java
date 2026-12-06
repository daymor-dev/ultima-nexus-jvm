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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;

/**
 * Builds the mapped soft-delete marker field ({@code boolean deleted})
 * contributed to a restorable soft-delete entity.
 *
 * <p>
 * A restorable entity cannot use Hibernate's {@code @SoftDelete}
 * annotation, whose indicator column has no mapped field and so cannot be
 * read or flipped back to restore a row. Instead the entity maps an
 * explicit {@code deleted} column and pairs it with {@code @SQLDelete}
 * (turning a delete into {@code set deleted = true}) and
 * {@code @SQLRestriction("deleted = false")} (hiding deleted rows from
 * every read). Because the column is a real mapped property, restore is a
 * well-defined operation against it rather than a filter-bypassing hack on
 * an unmapped internal column.
 * </p>
 *
 * <p>
 * The field defaults to {@code false} (a freshly persisted row is not
 * deleted) and carries an {@code isDeleted()} accessor plus a Lombok
 * builder property. The caller emits this only when the entity is both
 * soft-delete and restorable.
 * </p>
 *
 * {@snippet :
 *
 * SpecialFieldsContribution deleted = SoftDeleteColumnFieldFactory.contribution();
 * }
 *
 * @author Malcolm Rozé
 * @see    HibernateEntityGenerationExtension
 * @since  0.9.0
 */
final class SoftDeleteColumnFieldFactory {

    /** The mapped soft-delete marker field name. */
    static final String DELETED_FIELD = "deleted";

    /** The Jakarta Persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** Jakarta's {@code @Column} annotation. */
    private static final ClassName COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** Accessor name for the soft-delete marker. */
    private static final String DELETED_GETTER = "isDeleted";

    private SoftDeleteColumnFieldFactory() {

        // Not instantiable
    }

    /**
     * Returns the special-field contribution for the mapped soft-delete
     * marker column.
     *
     * @return the {@code deleted} field, getter and builder property.
     */
    static SpecialFieldsContribution contribution() {

        final AnnotationSpec column = AnnotationSpec.builder(COLUMN).addMember("nullable", "false").build();
        final FieldSpec deletedField
            = FieldSpec.builder(TypeName.BOOLEAN, DELETED_FIELD, Modifier.PRIVATE).addAnnotation(column).build();
        final MethodSpec deletedGetter = MethodSpec.methodBuilder(DELETED_GETTER)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.BOOLEAN)
            .addStatement("return $L", DELETED_FIELD)
            .build();
        final PropertyDescriptor deletedProperty
            = new PropertyDescriptor(DELETED_FIELD, TypeName.BOOLEAN, List.of(), false, false, false, null);
        return new SpecialFieldsContribution(List.of(deletedField), List.of(deletedGetter), List.of(deletedProperty),
            List.of());
    }
}
