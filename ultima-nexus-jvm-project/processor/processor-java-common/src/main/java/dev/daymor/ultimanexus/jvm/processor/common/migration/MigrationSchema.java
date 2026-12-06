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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModelFactory;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SecondaryTables;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.TargetTables;

/**
 * The set of tables — and the sequences their identifiers are drawn from —
 * a compilation's migration creates, accumulated across processing rounds
 * and resolved once every entity is known.
 *
 * <p>
 * Deciding <em>which</em> tables exist is separate from rendering them:
 * an entity's own table depends on its backend's {@link RelationalMapping}
 * and on the inheritance hierarchy it belongs to, and the tables generated
 * alongside it — attachment, join, and collection tables — reference tables
 * whose names and key types are only known once every entity has been
 * registered. This class owns that resolution and answers, per table, the
 * directive and the framework-injected columns it is rendered with, so the
 * writer only has to choose a format and number the scripts.
 * </p>
 *
 * {@snippet :
 *
 * MigrationSchema schema = new MigrationSchema();
 *
 * schema.addEntity(companyMetadata, MigrationDirective.defaults(), RelationalMapping.of(List.of(), List.of()));
 *
 * List<SchemaModel> tables = schema.tables();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MigrationSchema implements LiquibaseChangelogEmitter.EntityLookup {

    /** The mapping of an entity whose backend adds nothing beyond its declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    /** The size of a single-column primary key. */
    private static final int SINGLE_COLUMN = 1;

    /**
     * Accumulated entity metadata keyed by entity simple name, preserving
     * registration order, so re-registration across rounds replaces rather
     * than duplicates while the output order stays deterministic.
     */
    private final Map<String, EntityMetadata> entities = new LinkedHashMap<>();

    /** The directive of every table, keyed by the name its model carries. */
    private final Map<String, MigrationDirective> directives = new LinkedHashMap<>();

    /** Per-entity backend mappings keyed by entity simple name. */
    private final Map<String, RelationalMapping> mappings = new LinkedHashMap<>();

    /**
     * Tables generated alongside an entity rather than from one, keyed by
     * table name, each built once every table it references is known.
     */
    private final Map<String, Function<TargetTables, SchemaModel>> auxiliaryTables = new LinkedHashMap<>();

    /** The owning entity of each auxiliary table. */
    private final Map<String, String> auxiliaryOwners = new LinkedHashMap<>();

    /** The registered entity each table belongs to, keyed by the name its model carries. */
    private final Map<String, String> owners = new LinkedHashMap<>();

    /**
     * Registers an entity with its directive and backend mapping; the last
     * registration of a name wins.
     *
     * @param metadata  the entity.
     * @param directive its resolved migration directive.
     * @param mapping   what its backend maps its table to.
     */
    void addEntity(final EntityMetadata metadata, final MigrationDirective directive, final RelationalMapping mapping) {

        final String entity = metadata.entitySimpleName();
        entities.put(entity, metadata);
        directives.put(entity, directive);
        mappings.put(entity, mapping);
        owners.put(entity, entity);

        for (final RelationalMapping.ValueCollection collection: mapping.valueCollections()) {

            final String collectionEntity = LinkTables.collectionEntityName(entity, collection);
            directives.put(collectionEntity, directive.forDependentTable());
            owners.put(collectionEntity, entity);
        }

        for (final String secondaryTable: SecondaryTables.entityNames(metadata)) {

            directives.put(secondaryTable, directive.forDependentTable());
            owners.put(secondaryTable, entity);
        }
    }

    /**
     * The registered entity a table belongs to: the entity itself for its own table, the owning entity for a
     * table generated alongside it.
     *
     * @param  entityName the name the table's model carries.
     * @return            the owning entity's simple name.
     */
    String ownerOf(final String entityName) {

        return owners.getOrDefault(entityName, entityName);
    }

    /**
     * Registers a table generated alongside an entity, built when the tables
     * are resolved.
     *
     * @param owner      the owning entity's simple name.
     * @param entityName the name the table's model carries.
     * @param tableName  the table.
     * @param model      builds the table from the resolved targets.
     * @param directive  the owning entity's directive.
     */
    void addAuxiliaryTable(
        final String owner, final String entityName, final String tableName,
        final Function<TargetTables, SchemaModel> model, final MigrationDirective directive) {

        auxiliaryTables.put(tableName, model);
        auxiliaryOwners.put(tableName, owner);
        owners.put(entityName, owner);
        directives.put(entityName, directive.forDependentTable());
    }

    /**
     * Returns whether at least one registered entity is enabled.
     *
     * @return whether any table would be created.
     */
    boolean hasEnabledEntity() {

        return entities.keySet().stream().anyMatch(name -> directives.get(name).enabled());
    }

    /**
     * Resolves every table to create, each entity's own table followed by
     * its secondary tables and then the tables generated alongside it, in
     * registration order.
     *
     * @return the tables of every enabled entity.
     */
    List<SchemaModel> tables() {

        final InheritanceLayout layout = new InheritanceLayout(entities.values());
        final TargetTables targets = targetsOf(layout);
        final Map<String, SchemaModel> laidOut = layout.apply(ownTables(targets), this::specialColumnsFor);
        final List<SchemaModel> tables = new ArrayList<>();

        for (final EntityMetadata metadata: entities.values()) {

            if (directiveFor(metadata.entitySimpleName()).enabled()) {

                final SchemaModel table = laidOut.get(metadata.entitySimpleName());

                if (table != null) {

                    tables.addAll(SecondaryTables.split(table, metadata));
                }
                tables.addAll(auxiliaryTablesOf(metadata.entitySimpleName(), targets));
            }
        }
        return tables;
    }

    @Override
    public MigrationDirective directiveFor(final String entityName) {

        return directives.getOrDefault(entityName, MigrationDirective.defaults());
    }

    @Override
    public List<SpecialColumn> specialColumnsFor(final String entityName) {

        return mappingFor(entityName).specialColumns();
    }

    // A sequence two entities draw from is created once, before the first of their tables; a subtype
    // stored in its root's table has no script of its own, so its sequences go with the root's.
    @Override
    public List<RelationalMapping.Sequence> sequencesFor(final String entityName) {

        return SequencePlacement.sequencesOf(entityName, entities.values(), name -> directiveFor(name).enabled(),
            this::mappingFor);
    }

    // A subtype stored in its hierarchy root's table is referenced there, so its foreign keys and
    // the tables that belong to it point at the table its rows actually live in.
    private TargetTables targetsOf(final InheritanceLayout layout) {

        final Map<String, TargetTables.Target> index = new LinkedHashMap<>(entities.size());
        entities.values().forEach(metadata -> index.put(metadata.entitySimpleName(), targetOf(layout, metadata)));
        return new TargetTables(index);
    }

    // A single-column key the backend declares — a strongly-typed id, a renamed id — is what a reference
    // joins on and must match in type; the id type alone would name the wrapper, not its column.
    private TargetTables.Target targetOf(final InheritanceLayout layout, final EntityMetadata metadata) {

        final List<SpecialColumn> key = mappingFor(metadata.entitySimpleName()).primaryKey();

        if (key.size() == SINGLE_COLUMN) {

            return new TargetTables.Target(key.getFirst().sqlType(), layout.tableOf(metadata), key.getFirst().name());
        }
        return new TargetTables.Target(SchemaModelFactory.idSqlType(metadata), layout.tableOf(metadata));
    }

    private Map<String, SchemaModel> ownTables(final TargetTables targets) {

        final Map<String, SchemaModel> tables = new LinkedHashMap<>(entities.size());

        for (final EntityMetadata metadata: entities.values()) {

            if (directiveFor(metadata.entitySimpleName()).enabled()) {

                tables.put(metadata.entitySimpleName(),
                    MappedTable.of(metadata, mappingFor(metadata.entitySimpleName()), targets));
            }
        }
        return tables;
    }

    private List<SchemaModel> auxiliaryTablesOf(final String owner, final TargetTables targets) {

        final List<SchemaModel> tables = new ArrayList<>();

        for (final RelationalMapping.ValueCollection collection: mappingFor(owner).valueCollections()) {

            tables.add(LinkTables.valueCollection(collection, owner, targets));
        }

        for (final Map.Entry<String, Function<TargetTables, SchemaModel>> entry: auxiliaryTables.entrySet()) {

            if (owner.equals(auxiliaryOwners.get(entry.getKey()))) {

                tables.add(entry.getValue().apply(targets));
            }
        }
        return tables;
    }

    private RelationalMapping mappingFor(final String entityName) {

        return mappings.getOrDefault(entityName, NO_MAPPING);
    }
}
