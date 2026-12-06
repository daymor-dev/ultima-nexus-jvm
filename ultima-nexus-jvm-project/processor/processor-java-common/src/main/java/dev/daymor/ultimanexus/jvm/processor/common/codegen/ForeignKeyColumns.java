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

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Names the column a to-one relationship is stored in.
 *
 * <p>
 * The migration creates the column and every backend then reads and writes it,
 * so the name has to come from one place: a backend deriving it on its own
 * agrees with the schema only for single-word fields, and fails at the first
 * {@code coverArt} with a column that does not exist. A declared join column
 * wins; otherwise the field name is snake-cased and suffixed with
 * {@code _id}.
 * </p>
 *
 * {@snippet :
 * ForeignKeyColumns.of(coverArtReference); // "cover_art_id"
 * ForeignKeyColumns.of(albumReference);    // "album_id"
 * }
 *
 * @author Malcolm Rozé
 * @see    NamingConventions#toSnakeCase(String)
 * @since  0.9.0
 */
public final class ForeignKeyColumns {

    /** The suffix a derived foreign-key column carries. */
    private static final String SUFFIX = "_id";

    private ForeignKeyColumns() {

        // Not instantiable
    }

    /**
     * Returns the column a to-one relationship's foreign key is stored in.
     *
     * @param  reference the to-one relationship property.
     * @return           the declared join column, or the derived one.
     */
    public static String of(final PropertyDescriptor reference) {

        return of(reference.fieldName(), reference.relationship().joinColumn());
    }

    /**
     * Returns the column a to-one relationship's foreign key is stored in,
     * for a caller holding the field name rather than its descriptor.
     *
     * @param  fieldName  the to-one field's name.
     * @param  joinColumn the declared join column, or empty for none.
     * @return            the declared join column, or the derived one.
     */
    public static String of(final String fieldName, final String joinColumn) {

        if (!joinColumn.isEmpty()) {

            return joinColumn;
        }
        return NamingConventions.toSnakeCase(fieldName) + SUFFIX;
    }
}
