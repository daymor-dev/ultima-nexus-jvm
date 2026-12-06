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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Lays an entity hierarchy out as the tables its inheritance strategy maps
 * it to.
 *
 * <p>
 * Each entity of a hierarchy yields a model of its own declared columns,
 * but the strategy decides where those columns live, and the migration has
 * to create exactly the tables the persistence provider reads:
 * </p>
 * <ul>
 * <li><b>{@code SINGLE_TABLE}</b> — one table for the whole hierarchy: the
 * root's, carrying the discriminator and every subtype's columns. A
 * subtype column is nullable, because rows of every other subtype leave it
 * empty.</li>
 * <li><b>{@code JOINED}</b> — the root table carries the discriminator; each
 * subtype table holds only its own columns, keyed by the root's id, which
 * references its parent's row.</li>
 * <li><b>{@code TABLE_PER_CLASS}</b> and a {@code MAPPED_SUPERCLASS} root —
 * each concrete subtype table repeats every inherited column. A mapped
 * superclass has no table of its own, and a table-per-class hierarchy has
 * no discriminator.</li>
 * </ul>
 *
 * <p>
 * The discriminator follows JPA's default shape — a {@code dtype} column
 * unless the root names one, holding a string of at most 31 characters —
 * which is the column the generated root's {@code @DiscriminatorColumn}
 * maps.
 * </p>
 *
 * {@snippet :
 *
 * InheritanceLayout layout = new InheritanceLayout(entities);
 *
 * Map<String, SchemaModel> tables = layout.apply(modelsByEntity, specialColumnsByEntity);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InheritanceLayout {

    /** The single-table strategy. */
    private static final String SINGLE_TABLE = "SINGLE_TABLE";

    /** The joined strategy. */
    private static final String JOINED = "JOINED";

    /** The table-per-class strategy. */
    private static final String TABLE_PER_CLASS = "TABLE_PER_CLASS";

    /** The mapped-superclass strategy, whose root has no table. */
    private static final String MAPPED_SUPERCLASS = "MAPPED_SUPERCLASS";

    /** JPA's default discriminator column name, as the physical naming strategy renders it. */
    private static final String DEFAULT_DISCRIMINATOR = "dtype";

    /** JPA's default discriminator column: a string of at most 31 characters. */
    private static final String DISCRIMINATOR_TYPE = "varchar(31)";

    /** The primary-key column a joined subtype references its parent by. */
    private static final String ID_COLUMN = "id";

    /** Every registered entity, keyed by its generated class name. */
    private final Map<String, EntityMetadata> byEntityType = new LinkedHashMap<>();

    /**
     * Creates a layout over every entity the migration covers.
     *
     * @param entities the registered entities.
     */
    InheritanceLayout(final Collection<EntityMetadata> entities) {

        for (final EntityMetadata metadata: entities) {

            byEntityType.put(metadata.entityTypeName().canonicalName(), metadata);
        }
    }

    /**
     * Returns the table the entity's rows live in — its hierarchy root's
     * table under {@code SINGLE_TABLE}, its own otherwise.
     *
     * @param  metadata the entity.
     * @return          the table holding its rows.
     */
    String tableOf(final EntityMetadata metadata) {

        if (SINGLE_TABLE.equals(rootOf(metadata).inheritanceStrategy())) {

            return rootOf(metadata).tableName();
        }
        return metadata.tableName();
    }

    /**
     * Returns the simple name of the entity whose table holds the entity's
     * rows — its hierarchy root's under {@code SINGLE_TABLE}, its own
     * otherwise.
     *
     * @param  metadata the entity.
     * @return          the entity the table holding its rows is created for.
     */
    String rowOwnerOf(final EntityMetadata metadata) {

        if (SINGLE_TABLE.equals(rootOf(metadata).inheritanceStrategy())) {

            return rootOf(metadata).entitySimpleName();
        }
        return metadata.entitySimpleName();
    }

    /**
     * Reshapes the per-entity models into the tables the hierarchy maps to,
     * keeping registration order.
     *
     * @param  models   each entity's model of its own columns, keyed by entity
     *                  simple name.
     * @param  specials each entity's framework-injected columns.
     * @return          the tables to create, keyed by the entity whose
     *                  directive governs them.
     */
    Map<String, SchemaModel>
        apply(final Map<String, SchemaModel> models, final Function<String, List<SpecialColumn>> specials) {

        final Map<String, SchemaModel> tables = new LinkedHashMap<>();
        final Map<String, List<SchemaModel>> singleTableMembers = new LinkedHashMap<>();

        for (final Map.Entry<String, SchemaModel> entry: models.entrySet()) {

            final EntityMetadata metadata = entityNamed(entry.getKey());

            if (metadata == null) {

                tables.put(entry.getKey(), entry.getValue());
                continue;
            }
            final EntityMetadata parent = parentOf(metadata);

            if (parent == null) {

                placeRoot(metadata, entry.getValue(), tables);
            } else if (SINGLE_TABLE.equals(rootOf(metadata).inheritanceStrategy())) {

                membersOf(singleTableMembers, rootOf(metadata)).add(entry.getValue());
            } else {

                tables.put(metadata.entitySimpleName(),
                    placeSubtype(metadata, parent, entry.getValue(), models, specials));
            }
        }

        for (final Map.Entry<String, List<SchemaModel>> merge: singleTableMembers.entrySet()) {

            tables.computeIfPresent(merge.getKey(), (root, table) -> withMembers(table, merge.getValue()));
        }
        return tables;
    }

    private static List<SchemaModel> membersOf(
        final Map<String, List<SchemaModel>> singleTableMembers, final EntityMetadata root) {

        return singleTableMembers.computeIfAbsent(root.entitySimpleName(), key -> new ArrayList<>());
    }

    private SchemaModel placeSubtype(
        final EntityMetadata metadata, final EntityMetadata parent, final SchemaModel model,
        final Map<String, SchemaModel> models, final Function<String, List<SpecialColumn>> specials) {

        return switch (rootOf(metadata).inheritanceStrategy()) {

            case JOINED -> TableAssembly.withParentKey(model, ID_COLUMN, tableOf(parent));
            case TABLE_PER_CLASS, MAPPED_SUPERCLASS -> withInherited(model, metadata, models, specials);
            default -> model;
        };
    }

    private static
        void placeRoot(final EntityMetadata metadata, final SchemaModel model, final Map<String, SchemaModel> tables) {

        final String strategy = metadata.inheritanceStrategy();

        if (MAPPED_SUPERCLASS.equals(strategy)) {

            return;
        }

        if (SINGLE_TABLE.equals(strategy) || JOINED.equals(strategy)) {

            tables.put(metadata.entitySimpleName(), withDiscriminator(model, metadata));
            return;
        }
        tables.put(metadata.entitySimpleName(), model);
    }

    private static SchemaModel withDiscriminator(final SchemaModel model, final EntityMetadata metadata) {

        if (metadata.discriminatorColumn().isBlank()) {

            return TableAssembly.withDiscriminator(model, DEFAULT_DISCRIMINATOR, DISCRIMINATOR_TYPE);
        }
        return TableAssembly.withDiscriminator(model, metadata.discriminatorColumn(), DISCRIMINATOR_TYPE);
    }

    private SchemaModel withInherited(
        final SchemaModel model, final EntityMetadata metadata, final Map<String, SchemaModel> models,
        final Function<String, List<SpecialColumn>> specials) {

        final TableAssembly parts = new TableAssembly(model.tableName());
        model.columns().stream().filter(SchemaModel.Column::primaryKey).forEach(parts::addColumn);

        for (final EntityMetadata ancestor: ancestorsOf(metadata)) {

            final SchemaModel inherited = models.get(ancestor.entitySimpleName());

            if (inherited != null) {

                parts.inherit(inherited);
            }
            specials.apply(ancestor.entitySimpleName()).forEach(parts::addSpecial);
        }
        parts.own(model);
        return parts.toModel(model);
    }

    private static SchemaModel withMembers(final SchemaModel root, final List<SchemaModel> members) {

        final TableAssembly parts = new TableAssembly(root.tableName());
        parts.own(root);

        for (final SchemaModel member: members) {

            parts.absorb(member);
        }
        return parts.toModel(root);
    }

    private @Nullable EntityMetadata entityNamed(final String entitySimpleName) {

        for (final EntityMetadata metadata: byEntityType.values()) {

            if (metadata.entitySimpleName().equals(entitySimpleName)) {

                return metadata;
            }
        }
        return null;
    }

    private @Nullable EntityMetadata parentOf(final EntityMetadata metadata) {

        final ClassName parentType = metadata.parentEntityType();

        if (parentType == null) {

            return null;
        }
        return byEntityType.get(parentType.canonicalName());
    }

    private EntityMetadata rootOf(final EntityMetadata metadata) {

        final List<EntityMetadata> ancestors = ancestorsOf(metadata);

        if (ancestors.isEmpty()) {

            return metadata;
        }
        return ancestors.getFirst();
    }

    // Root first, so a subtype table lists the columns in the order the hierarchy declares them. The
    // visited set stops at a cycle, which only a broken declaration can form.
    private List<EntityMetadata> ancestorsOf(final EntityMetadata metadata) {

        final List<EntityMetadata> chain = new ArrayList<>();
        final Set<String> visited = new LinkedHashSet<>();
        EntityMetadata parent = parentOf(metadata);

        while (parent != null && visited.add(parent.entitySimpleName())) {

            chain.addFirst(parent);
            parent = parentOf(parent);
        }
        return List.copyOf(chain);
    }
}
