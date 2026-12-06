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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

/**
 * Resolves the property names of a write by field name against a mapped
 * entity, refusing every name a store cannot write as a plain column.
 *
 * <p>
 * The selection is what keeps a field write honest: only named columns reach
 * the statement, so the identifier, the version (which the store advances
 * itself), a column the store only inserts, a collection and a nested entity
 * are all refused rather than silently skipped. Shared by the reactive and
 * blocking relational backends so both refuse the same names.
 * </p>
 *
 * {@snippet :
 *
 * Set<RelationalPersistentProperty> selected = RelationalFieldSelection.of(mapped, Set.of("revokedAt"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RelationalFieldSelection {

    private RelationalFieldSelection() {

        // Not instantiable
    }

    /**
     * Resolves the named properties.
     *
     * {@snippet :
     *
     * Set<RelationalPersistentProperty> selected = RelationalFieldSelection.of(mapped, Set.of("consumedAt"));
     * }
     *
     * @param  mapped                   the mapped entity.
     * @param  fields                   the property names to write; never empty.
     * @return                          the properties, in the order given.
     * @throws IllegalArgumentException when {@code fields} is empty, or a name is not a property of the entity
     *                                  or is not a plain writable column.
     */
    public static
        Set<RelationalPersistentProperty> of(final RelationalPersistentEntity<?> mapped, final Set<String> fields) {

        if (fields.isEmpty()) {

            throw new IllegalArgumentException("A write by field name needs at least one field");
        }
        final Set<RelationalPersistentProperty> selection = new LinkedHashSet<>();

        for (final String name: fields) {

            final RelationalPersistentProperty property = mapped.getPersistentProperty(name);

            if (property == null) {

                throw new IllegalArgumentException(
                    "'" + name + "' is not a property of " + mapped.getType().getSimpleName());
            }

            if (!isPlainWritableColumn(property)) {

                throw new IllegalArgumentException("'"
                    + name
                    + "' of "
                    + mapped.getType().getSimpleName()
                    + " cannot be written by field name: it is the identifier, the version, a column the store only"
                    + " inserts, or not a plain column");
            }
            selection.add(property);
        }
        return selection;
    }

    private static boolean isPlainWritableColumn(final RelationalPersistentProperty property) {

        final boolean managed = property.isIdProperty() || property.isVersionProperty() || property.isInsertOnly();
        final boolean structured = property.isCollectionLike() || property.isMap() || property.isEntity();

        return property.isWritable() && !managed && !structured;
    }
}
