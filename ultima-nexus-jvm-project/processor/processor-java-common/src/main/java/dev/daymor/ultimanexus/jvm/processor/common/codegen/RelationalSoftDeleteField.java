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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;

/**
 * The soft-delete flag of a Spring Data relational entity (R2DBC and JDBC).
 *
 * <p>
 * Spring Data relational has no soft delete of its own, so the framework maps
 * the flag as an ordinary {@code deleted} column. The property is declared
 * insert-only: it is written {@code false} when the row is created and never by
 * an entity write afterwards, which is what stops a replacement built from a
 * stale read — it carries {@code false} — from silently bringing a deleted row
 * back. Only the soft-delete operations of the store adapter change it. Like a
 * foreign key it stays out of the builder, the constructors and the equality, so
 * the model never sees it, and its accessor is package-private so a serializer
 * that puts the entity on the wire does not grow a {@code deleted} member.
 * </p>
 *
 * {@snippet :
 *
 * builder.addField(RelationalSoftDeleteField.field(insertOnly, column));
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalVersionField
 * @since  0.9.0
 */
public final class RelationalSoftDeleteField {

    /** The property and column name. */
    public static final String NAME = "deleted";

    /** The SQL type of the flag. */
    private static final String SQL_TYPE = "boolean";

    /** The value rows that exist before the column does are given: they are not deleted. */
    private static final String NOT_DELETED = "false";

    private RelationalSoftDeleteField() {

        // Not instantiable
    }

    /**
     * Declares the insert-only flag field.
     *
     * @param  insertOnly the vendor's insert-only property annotation.
     * @param  column     the vendor's column-mapping annotation.
     * @return            the field.
     */
    public static FieldSpec field(final ClassName insertOnly, final ClassName column) {

        return FieldSpec.builder(boolean.class, NAME, Modifier.PRIVATE)
            .addAnnotation(insertOnly)
            .addAnnotation(AnnotationSpec.builder(column).addMember("value", "$S", NAME).build())
            .build();
    }

    /**
     * Declares the package-private accessor of the flag.
     *
     * @return the method.
     */
    public static MethodSpec accessor() {

        return MethodSpec.methodBuilder("isDeleted").returns(boolean.class).addStatement("return $N", NAME).build();
    }

    /**
     * Declares the flag column the migration of a soft-deleting table creates.
     *
     * <p>
     * The column is {@code NOT NULL}, so adding it to a table that already holds rows needs a value for them:
     * the existing rows are live, hence {@code false}.
     * </p>
     *
     * @return the special column.
     */
    public static SpecialColumn column() {

        return new SpecialColumn(NAME, SQL_TYPE, false, NOT_DELETED);
    }
}
