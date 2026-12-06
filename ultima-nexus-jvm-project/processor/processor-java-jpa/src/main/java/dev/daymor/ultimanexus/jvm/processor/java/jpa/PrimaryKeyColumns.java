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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModelFactory;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SqlTypeMapper;

/**
 * Maps the key the generated JPA entity declares into the neutral
 * primary-key columns a database migration needs.
 *
 * <p>
 * The neutral model knows an entity by its id <em>type</em>, which is not
 * always the column Hibernate reads. An {@code @EmbeddedId} key is its
 * components, each a snake-case column of the component's SQL type. A
 * strongly-typed id is an {@code @EmbeddedId} wrapper around a single value,
 * stored as one column of the wrapped value's type under the name the
 * wrapper's {@code @Column} declares — typing that column by the wrapper's
 * own name would name a type the database does not have. A plain id keeps its
 * conventional {@code id} column unless {@code @Id(columnName)} renames it.
 * </p>
 *
 * {@snippet :
 *
 * List<SpecialColumn> key = PrimaryKeyColumns.of(detections, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PrimaryKeyColumns {

    /** The conventional id field, which names a strongly-typed id's column unless overridden. */
    private static final String ID_FIELD = "id";

    private PrimaryKeyColumns() {

        // Not instantiable
    }

    /**
     * Returns the primary-key columns of the entity's table, or an empty list
     * for the conventional single {@code id} column.
     *
     * @param  detections the JPA detections the entity was shaped from
     * @param  metadata   the entity
     * @return            the key columns, empty for the conventional key
     */
    public static List<SpecialColumn> of(final EntityJpaDetections detections, final EntityMetadata metadata) {

        final EntityJpaDetections.CompositeKeyInfo key = detections.compositeKey();
        final EntityJpaDetections.StronglyTypedKey stronglyTyped = key.stronglyTyped();

        if (stronglyTyped != null) {

            return wrappedValue(stronglyTyped);
        }

        if (key.isPresent()) {

            return components(key);
        }
        return renamedId(detections.idStrategyConfig(), metadata);
    }

    private static List<SpecialColumn> wrappedValue(final EntityJpaDetections.StronglyTypedKey key) {

        final TypeName valueType = key.detection().innerValueType();

        if (valueType == null) {

            return List.of();
        }
        final String column
            = StronglyTypedIdEmbeddableGenerator.resolveColumnName(ID_FIELD, key.idStrategyConfig().columnName());
        return List.of(new SpecialColumn(column, SqlTypeMapper.toSqlType(valueType), false));
    }

    private static List<SpecialColumn> components(final EntityJpaDetections.CompositeKeyInfo key) {

        final List<SpecialColumn> columns = new ArrayList<>(key.components().size());
        key.components().forEach(component -> columns.add(componentColumn(component)));
        return columns;
    }

    private static SpecialColumn componentColumn(final CompositeKeyClassGenerator.KeyComponent component) {

        return new SpecialColumn(NamingConventions.toSnakeCase(component.fieldName()),
            SqlTypeMapper.toSqlType(component.type()), false);
    }

    private static List<SpecialColumn> renamedId(final IdStrategyConfig config, final EntityMetadata metadata) {

        if (config.columnName().isEmpty()) {

            return List.of();
        }
        return List.of(new SpecialColumn(config.columnName(), SchemaModelFactory.idSqlType(metadata), false));
    }
}
