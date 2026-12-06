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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Accumulates entity metadata across annotation-processing rounds and
 * emits schema documentation — Mermaid ER diagrams ({@code .mmd}) and
 * DBML ({@code .dbml}) — into the class output for the
 * {@code generateSchemaDocs} Gradle task to collect.
 *
 * <p>
 * A per-entity {@code .mmd} / {@code .dbml} pair is written for each
 * registered entity (the entity's table, its secondary tables, and its
 * declared relationships),
 * alongside one combined {@code schema.mmd} / {@code schema.dbml} pair
 * containing every entity and the relationships between them. Files
 * are written under {@code META-INF/schema-docs/} relative to the
 * class output, mirroring the resource-emission pattern used for the
 * SpotBugs filter fragments.
 * </p>
 *
 * <p>
 * Each entity is documented with the key its persistence backend declares,
 * so a strongly-typed identifier shows the column type its value is stored
 * in, not the wrapper class. Foreign-key column types are reconciled across
 * the full set once all entities are registered, so a {@code company_id}
 * column reflects the actual key type of the {@code Company} table. A field
 * routed to a secondary table is documented in that table, as the migration
 * creates it. The writer is
 * idempotent for a given accumulated set and writes nothing when no
 * entity has been registered.
 * </p>
 *
 * {@snippet :
 * SchemaDocWriter writer = new SchemaDocWriter();
 * writer.addEntity(companyMetadata, companyMapping.keyColumns());
 * writer.addEntity(departmentMetadata, List.of());
 * writer.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SchemaDocWriter {

    /** Resource directory for generated schema documentation. */
    public static final String SCHEMA_DOC_DIR = "META-INF/schema-docs";

    /** Default base name of the combined whole-schema files. */
    public static final String DEFAULT_COMBINED_BASE_NAME = "schema";

    /** Mermaid file extension. */
    private static final String MERMAID_EXTENSION = ".mmd";

    /** The size of a key made of one column. */
    private static final int SINGLE_COLUMN = 1;

    /** DBML file extension. */
    private static final String DBML_EXTENSION = ".dbml";

    /**
     * The base name of the combined whole-schema files, made unique
     * per processor so that two processors writing to the same class
     * output never collide on the combined file path.
     */
    private final String combinedBaseName;

    /**
     * Accumulated entity metadata keyed by entity simple name,
     * preserving registration order. A {@link LinkedHashMap}
     * deduplicates entities re-registered across rounds while keeping
     * deterministic output order.
     */
    private final Map<String, EntityMetadata> entities = new LinkedHashMap<>();

    /** The key columns each backend declares, by entity simple name; empty for the conventional key. */
    private final Map<String, List<SchemaModel.Column>> keys = new LinkedHashMap<>();

    /** Renders Mermaid ER diagrams from schema models. */
    private final MermaidErDiagramRenderer mermaidRenderer = new MermaidErDiagramRenderer();

    /** Renders DBML from schema models. */
    private final DbmlRenderer dbmlRenderer = new DbmlRenderer();

    /**
     * Creates a writer whose combined files are named
     * {@code schema.mmd} / {@code schema.dbml}.
     */
    public SchemaDocWriter() {

        this(DEFAULT_COMBINED_BASE_NAME);
    }

    /**
     * Creates a writer whose combined files use the given base name,
     * e.g. {@code "schema-crud"} produces {@code schema-crud.mmd} and
     * {@code schema-crud.dbml}. Per-entity files are always named by
     * the entity and are unaffected.
     *
     * @param combinedBaseName the combined-file stem (must not be
     *                         blank)
     */
    public SchemaDocWriter(final String combinedBaseName) {

        if (combinedBaseName.isBlank()) {

            throw new IllegalArgumentException("combinedBaseName must not be blank");
        }
        this.combinedBaseName = combinedBaseName;
    }

    /**
     * Registers an entity for schema-documentation emission. The
     * last registration for a given entity simple name wins, so
     * re-processing across rounds is safe.
     *
     * {@snippet :
     *
     * writer.addEntity(metadata, mapping.keyColumns());
     * }
     *
     * @param metadata   the entity metadata to document
     * @param keyColumns the key columns the persistence backend declares
     *                   for the entity's table, or empty for the
     *                   conventional single {@code id} column of the id type
     */
    public void addEntity(final EntityMetadata metadata, final List<SchemaModel.Column> keyColumns) {

        entities.put(metadata.entitySimpleName(), metadata);
        keys.put(metadata.entitySimpleName(), List.copyOf(keyColumns));
    }

    /**
     * Returns whether no entity has been registered.
     *
     * @return {@code true} when the accumulated set is empty
     */
    public boolean isEmpty() {

        return entities.isEmpty();
    }

    /**
     * Writes per-entity and combined schema documentation to the
     * filer when at least one entity has been registered.
     *
     * <p>
     * I/O errors are swallowed: schema documentation is advisory
     * developer output and must never fail the build. A missing file
     * is obvious and self-correcting on the next successful build.
     * </p>
     *
     * @param environment the host compiler services
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (isEmpty()) {

            return;
        }
        final Map<String, String> idTypeByEntity = idTypeIndex();
        final Map<String, List<SchemaModel>> tablesByEntity = buildModels(idTypeByEntity);
        writePerEntity(environment, tablesByEntity);
        writeCombined(environment, tablesByEntity);
    }

    // A reference copies the key's value, so it takes the declared key's type without any generation clause.
    private Map<String, String> idTypeIndex() {

        final Map<String, String> index = new LinkedHashMap<>(entities.size());

        for (final EntityMetadata metadata: entities.values()) {

            final List<SchemaModel.Column> key = keys.getOrDefault(metadata.entitySimpleName(), List.of());

            if (isSingleColumn(key)) {

                index.put(metadata.entitySimpleName(), key.getFirst().referenceSqlType());
            } else {

                index.put(metadata.entitySimpleName(), SchemaModelFactory.idSqlType(metadata));
            }
        }
        return index;
    }

    private static boolean isSingleColumn(final List<SchemaModel.Column> key) {

        return key.size() == SINGLE_COLUMN;
    }

    private Map<String, List<SchemaModel>> buildModels(final Map<String, String> idTypeByEntity) {

        final Map<String, List<SchemaModel>> tablesByEntity = new LinkedHashMap<>(entities.size());

        for (final EntityMetadata metadata: entities.values()) {

            final SchemaModel model = keyed(SchemaModelFactory.from(metadata, idTypeByEntity::get),
                keys.getOrDefault(metadata.entitySimpleName(), List.of()));
            tablesByEntity.put(metadata.entitySimpleName(), SecondaryTables.split(model, metadata));
        }
        return tablesByEntity;
    }

    private static SchemaModel keyed(final SchemaModel model, final List<SchemaModel.Column> key) {

        if (key.isEmpty()) {

            return model;
        }
        final List<SchemaModel.Column> columns = new ArrayList<>(key.size() + model.columns().size());
        key.forEach(column -> columns.add(new SchemaModel.Column(column.name(), column.referenceSqlType(),
            column.nullable(), true, column.foreignKey())));
        model.columns().stream().filter(column -> !column.primaryKey()).forEach(columns::add);
        return model.withColumns(columns);
    }

    private void writePerEntity(final SourceEnvironment environment, final Map<String, List<SchemaModel>> tables) {

        for (final Map.Entry<String, List<SchemaModel>> entity: tables.entrySet()) {

            write(environment, entity.getKey() + MERMAID_EXTENSION, mermaidRenderer.render(entity.getValue()));
            write(environment, entity.getKey() + DBML_EXTENSION, dbmlRenderer.render(entity.getValue()));
        }
    }

    private void writeCombined(final SourceEnvironment environment, final Map<String, List<SchemaModel>> tables) {

        final List<SchemaModel> models = new ArrayList<>();
        tables.values().forEach(models::addAll);
        write(environment, combinedBaseName + MERMAID_EXTENSION, mermaidRenderer.render(models));
        write(environment, combinedBaseName + DBML_EXTENSION, dbmlRenderer.render(models));
    }

    private static void write(final SourceEnvironment environment, final String fileName, final String content) {

        environment.output().writeAggregateResource(SCHEMA_DOC_DIR + "/" + fileName, content);
    }
}
