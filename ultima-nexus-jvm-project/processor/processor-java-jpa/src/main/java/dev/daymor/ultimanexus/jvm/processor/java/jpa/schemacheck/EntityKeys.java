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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Resolves the key columns of each mapped entity: the columns its own table
 * is keyed by, and the columns every reference to it copies.
 *
 * <p>
 * A plain {@code @Id} is one column, named by its {@code @Column} or after its
 * field, which the database generates when the identifier strategy is
 * {@code IDENTITY}. An {@code @EmbeddedId} is the columns of its embeddable —
 * one for a strongly-typed identifier's wrapper, one per component for a
 * composite key. A composite key declared with {@code @IdClass} is one column per {@code @Id} field.
 * </p>
 *
 * {@snippet :
 *
 * List<KeyColumn> key = keys.of(ClassName.get("com.example", "CompanyEntity"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EntityKeys {

    /** The {@code strategy} member of {@code @GeneratedValue}. */
    static final String STRATEGY = "strategy";

    /** The generation strategy the database fulfils with an identity column. */
    private static final String IDENTITY = "IDENTITY";

    /** The generated types. */
    private final MappedHierarchy hierarchy;

    /** Every key resolved so far, by entity. */
    private final Map<ClassName, List<KeyColumn>> resolved = new LinkedHashMap<>();

    /**
     * Creates the resolver over the generated types.
     *
     * @param hierarchy the generated types.
     */
    EntityKeys(final MappedHierarchy hierarchy) {

        this.hierarchy = hierarchy;
    }

    /**
     * Returns the key columns of an entity.
     *
     * @param  entity the entity type.
     * @return        its key columns, empty when it is not a generated
     *                entity or declares no key a column can hold.
     */
    List<KeyColumn> of(final TypeName entity) {

        if (!(entity.withoutAnnotations() instanceof final ClassName type) || !hierarchy.isEntity(type)) {

            return List.of();
        }
        return resolved.computeIfAbsent(type, this::resolve);
    }

    private List<KeyColumn> resolve(final ClassName entity) {

        final List<FieldSpec> fields = hierarchy.keys().of(entity);

        if (fields.isEmpty()) {

            return List.of();
        }
        final FieldSpec first = fields.getFirst();

        if (MappingAnnotations.has(first.annotations, MappingAnnotations.EMBEDDED_ID)) {

            return embeddedKey(first.type);
        }
        final List<KeyColumn> columns = new ArrayList<>();

        for (final FieldSpec field: fields) {

            columns.addAll(plainKey(field));
        }
        return List.copyOf(columns);
    }

    private static List<KeyColumn> plainKey(final FieldSpec field) {

        final SchemaSnapshot.@Nullable Column column = MappedColumnTypes.of(field.type, field.annotations);

        if (column == null) {

            return List.of();
        }
        final boolean generated = IDENTITY.equals(MappingAnnotations
            .constant(MappingAnnotations.find(field.annotations, MappingAnnotations.GENERATED_VALUE), STRATEGY));
        return List.of(new KeyColumn(columnName(field),
            new SchemaSnapshot.Column(column.declaredType(), column.family(), generated, false)));
    }

    private List<KeyColumn> embeddedKey(final TypeName keyType) {

        final @Nullable KeyColumn wrapped = hierarchy.keyWrapperOf(keyType);

        if (wrapped != null) {

            return List.of(wrapped);
        }
        final List<KeyColumn> columns = new ArrayList<>();

        for (final FieldSpec component: hierarchy.persistentFieldsOf(keyType)) {

            final SchemaSnapshot.@Nullable Column column = MappedColumnTypes.of(component.type, component.annotations);

            if (column != null) {

                columns.add(new KeyColumn(columnName(component), column));
            }
        }
        return columns;
    }

    /**
     * Returns the physical column a field maps to when it maps to one.
     *
     * @param  field the field.
     * @return       the name its {@code @Column} declares, or its own name,
     *               as the provider resolves it.
     */
    static String columnName(final FieldSpec field) {

        final @Nullable AnnotationSpec column = MappingAnnotations.find(field.annotations, MappingAnnotations.COLUMN);
        final String declared = MappingAnnotations.string(column, MappingAnnotations.NAME);

        if (declared.isEmpty()) {

            return PhysicalNames.physical(field.name);
        }
        return PhysicalNames.physical(declared);
    }
}
