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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * Builds a backend-neutral {@link SchemaModel} from the rich
 * {@link EntityMetadata} produced during annotation processing.
 *
 * <p>
 * The factory flattens an entity into a table view: a primary-key
 * column derived from the entity id type, one column per scalar /
 * enum property, and a foreign-key column for each owning to-one
 * relationship. Collection-valued relationships ({@code @OneToMany},
 * {@code @ManyToMany}) contribute a relationship edge but no column on
 * this table — their foreign key lives on the owning side or in a join
 * table. Embeddable value objects are skipped because their physical
 * column shape depends on the persistence backend; the documentation
 * focuses on the entity-level relational model.
 * </p>
 *
 * <p>
 * A foreign-key column's SQL type is resolved from the referenced
 * entity's primary-key type via the supplied resolver so the
 * documentation stays accurate for non-UUID identifiers; the resolver
 * returns {@code null} (and the type defaults to {@code uuid}) only
 * when the target entity is not part of the rendered set.
 * </p>
 *
 * {@snippet :
 *
 * SchemaModel model = SchemaModelFactory.from(entityMetadata, target -> "uuid");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SchemaModelFactory {

    /** The conventional primary-key column name. */
    private static final String ID_COLUMN = "id";

    /** SQL type used for a foreign key whose target id type is unknown. */
    private static final String DEFAULT_FK_SQL_TYPE = "uuid";

    /**
     * SQL type for enum columns. The framework maps enums with
     * {@code @Enumerated(EnumType.STRING)}, so the physical column is a
     * variable-length string rather than a native enum type.
     */
    private static final String ENUM_SQL_TYPE = "varchar";

    private SchemaModelFactory() {

        // Not instantiable
    }

    /**
     * Converts the given entity metadata into a schema model,
     * resolving each foreign-key column's SQL type from the
     * referenced entity's primary-key type.
     *
     * @param  metadata        the entity metadata
     * @param  targetIdSqlType resolves a target entity simple name to
     *                         the SQL type of its primary key; returns
     *                         {@code null} for unknown targets
     * @return                 the schema model snapshot
     */
    public static
        SchemaModel from(final EntityMetadata metadata, final Function<String, @Nullable String> targetIdSqlType) {

        return from(metadata, new TargetLookup(targetIdSqlType, target -> null, target -> ID_COLUMN));
    }

    /**
     * Converts the given entity metadata into a schema model, including the
     * referential constraints and indexes its foreign-key columns imply.
     *
     * <p>
     * The overload to reach for. A bare {@code uuid} column with no constraint lets
     * a row point at nothing — deleting an album leaves every track holding a
     * dangling {@code album_id} — and PostgreSQL creates no index on the
     * referencing side of a foreign key, so every lookup by it is a sequential
     * scan. Both need the target's table name, which only a whole-round lookup can
     * supply.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  targets  resolves a target entity simple name to its primary-key SQL
     *                  type and its table name
     * @return          the schema model snapshot
     */
    public static SchemaModel from(final EntityMetadata metadata, final TargetTables targets) {

        return from(metadata, new TargetLookup(targets::idSqlTypeOf, targets::tableNameOf, targets::keyColumnOf));
    }

    private static SchemaModel from(final EntityMetadata metadata, final TargetLookup targets) {

        final List<SchemaModel.Column> columns = new ArrayList<>();
        final List<SchemaModel.Relationship> relationships = new ArrayList<>();
        columns.add(idColumn(metadata));

        for (final PropertyDescriptor property: metadata.properties()) {

            addProperty(columns, relationships, property, targets, metadata);
        }
        final List<SchemaModel.ForeignKey> foreignKeys
            = TableConstraints.foreignKeysOf(metadata, targets.tableName(), targets.keyColumn());

        return new SchemaModel(metadata.entitySimpleName(), metadata.tableName(), columns, relationships, foreignKeys,
            new SchemaModel.Shape(uniqueConstraints(metadata), TableConstraints.indexesOf(metadata, foreignKeys),
                checks(metadata)));
    }

    /**
     * Returns the SQL type of the entity's primary key, used by the
     * writer to build the target-id resolver.
     *
     * @param  metadata the entity metadata
     * @return          the primary-key SQL type
     */
    public static String idSqlType(final EntityMetadata metadata) {

        return SqlTypeMapper.toSqlType(metadata.boxedIdType());
    }

    /**
     * Carries the entity's declared check constraints into the schema model.
     *
     * @param  metadata the entity metadata.
     * @return          the checks, empty when none are declared.
     */
    private static List<SchemaModel.Check> checks(final EntityMetadata metadata) {

        return metadata.persistence()
            .config()
            .checks()
            .stream()
            .map(check -> new SchemaModel.Check(check.name(), check.expression()))
            .toList();
    }

    private static List<SchemaModel.UniqueConstraint> uniqueConstraints(final EntityMetadata metadata) {

        final List<PersistenceConfig.UniqueConstraintDefinition> declared
            = metadata.persistence().config().uniqueConstraints();
        final List<SchemaModel.UniqueConstraint> constraints = new ArrayList<>(declared.size());

        for (final PersistenceConfig.UniqueConstraintDefinition constraint: declared) {

            constraints.add(new SchemaModel.UniqueConstraint(constraint.name(),
                RelationalTenantColumn.uniquePerTenant(metadata.tenantScope(), constraint.columns())));
        }

        return constraints;
    }

    private static SchemaModel.Column idColumn(final EntityMetadata metadata) {

        return new SchemaModel.Column(ID_COLUMN, idSqlType(metadata), false, true, false);
    }

    private static void addProperty(
        final List<SchemaModel.Column> columns, final List<SchemaModel.Relationship> relationships,
        final PropertyDescriptor property, final TargetLookup targets, final EntityMetadata metadata) {

        if (property.isRelationship()) {

            addRelationship(columns, relationships, property, property.relationship(), targets);
            return;
        }

        if (property.isEmbeddable() || property.isAutoEmbeddable()) {

            addEmbeddedColumns(columns, property, metadata);
            return;
        }
        columns.add(
            new SchemaModel.Column(property.fieldName(), columnSqlType(property), property.isNullable(), false, false));
    }

    /**
     * Adds the columns an embedded value object contributes to its owner's table.
     *
     * <p>
     * An {@code @Embedded} member is not a column — it is several, held flat in
     * the owning table. Skipping it left the migration describing a table the
     * entity could not be written to, and the gap stayed invisible wherever
     * {@code ddl-auto} created the missing columns instead.
     * </p>
     *
     * @param columns  the columns being collected.
     * @param property the embedded member.
     * @param metadata the owning entity's metadata.
     */
    private static void addEmbeddedColumns(
        final List<SchemaModel.Column> columns, final PropertyDescriptor property, final EntityMetadata metadata) {

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (info.embeddedFieldName().equals(property.fieldName())) {

                for (final PropertyDescriptor member: info.properties()) {

                    columns.add(new SchemaModel.Column(member.fieldName(), columnSqlType(member),
                        member.isNullable() || property.isNullable(), false, false));
                }
                return;
            }
        }
    }

    private static String columnSqlType(final PropertyDescriptor property) {

        if (property.isEnum()) {

            return ENUM_SQL_TYPE;
        }
        return SqlTypeMapper.toSqlType(property.type());
    }

    private static void addRelationship(
        final List<SchemaModel.Column> columns, final List<SchemaModel.Relationship> relationships,
        final PropertyDescriptor property, final RelationshipDescriptor relationship, final TargetLookup targets) {

        final String target = relationship.targetSourceType().simpleName();

        if (!relationship.isToOne()) {

            relationships.add(new SchemaModel.Relationship(property.fieldName(), target,
                cardinality(relationship.type()), property.isNullable(), ""));
            return;
        }
        final String column = ForeignKeyColumns.of(property);
        relationships.add(new SchemaModel.Relationship(property.fieldName(), target, cardinality(relationship.type()),
            property.isNullable(), column));
        columns.add(new SchemaModel.Column(column, resolveFkType(target, targets.idSqlType()), property.isNullable(),
            false, true));
    }

    private static String resolveFkType(final String target, final Function<String, @Nullable String> targetIdSqlType) {

        final String resolved = targetIdSqlType.apply(target);

        if (resolved == null) {

            return DEFAULT_FK_SQL_TYPE;
        }
        return resolved;
    }

    private static SchemaModel.Cardinality cardinality(final RelationshipDescriptor.Type type) {

        return switch (type) {

            case MANY_TO_ONE -> SchemaModel.Cardinality.MANY_TO_ONE;
            case ONE_TO_ONE -> SchemaModel.Cardinality.ONE_TO_ONE;
            case ONE_TO_MANY -> SchemaModel.Cardinality.ONE_TO_MANY;
            case MANY_TO_MANY -> SchemaModel.Cardinality.MANY_TO_MANY;
        };
    }

    /**
     * The facts a foreign-key column needs about its target.
     *
     * @param  idSqlType resolves the target's primary-key SQL type.
     * @param  tableName resolves the target's table name.
     * @param  keyColumn resolves the target's primary-key column.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record TargetLookup(
        Function<String, @Nullable String> idSqlType, Function<String, @Nullable String> tableName,
        Function<String, String> keyColumn) {}
}
