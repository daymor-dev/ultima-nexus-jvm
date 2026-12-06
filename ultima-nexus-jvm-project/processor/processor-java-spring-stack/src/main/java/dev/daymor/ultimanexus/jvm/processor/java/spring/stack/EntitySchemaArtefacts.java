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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.migration.RelationalMapping;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaDocWriter;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EmbeddedElementCollections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaRelationalMapping;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaSchemaConsistencyCheck;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The schema artefacts every generated entity contributes to: its schema
 * documentation, its tables in the compilation's migration, and the check
 * that the migration creates the schema the generated JPA mapping expects.
 *
 * <p>
 * The three read the same {@link RelationalMapping}, so it is resolved once
 * per entity and handed to each. Every front end that generates entities —
 * the javac stack and application processors and their KSP peers — goes
 * through this one type, so the documentation, the migration, and the check
 * never disagree about an entity's key columns or tables.
 * </p>
 *
 * {@snippet :
 *
 * EntitySchemaArtefacts artefacts = new EntitySchemaArtefacts("schema-generate-crud", registrar, extensions);
 *
 * artefacts.registerTables(metadata, source, detections, environment);
 * artefacts.registerMapping(metadata, detections, source, generatedFiles);
 * // at the end of processing
 * artefacts.flush(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntitySchemaArtefacts {

    /** Accumulates the entity schema documentation emitted once per compilation. */
    private final SchemaDocWriter schemaDocWriter;

    /** Accumulates the database migration the processors of the compilation share. */
    private final MigrationRegistrar migrationRegistrar;

    /** Checks that the migration creates the schema the generated entities expect. */
    private final JpaSchemaConsistencyCheck schemaCheck;

    /** The persistence-backend extensions contributing injected columns. */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates the artefacts of one processor.
     *
     * {@snippet :
     *
     * EntitySchemaArtefacts artefacts = new EntitySchemaArtefacts("schema-generate-crud", registrar, extensions);
     * }
     *
     * @param schemaDocBaseName the base name of the combined schema documentation.
     * @param registrar         the migration registrar of the compilation, shared with every processor
     *                          registering entities into the same schema.
     * @param extensions        the persistence-backend extensions.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The registrar is deliberately shared: every processor of the compilation registers into "
            + "it so their migrations form one numbered series, checked once.")
    public EntitySchemaArtefacts(
        final String schemaDocBaseName, final MigrationRegistrar registrar,
        final EntityGenerationExtensions extensions) {

        this.schemaDocWriter = new SchemaDocWriter(schemaDocBaseName);
        this.migrationRegistrar = registrar;
        this.schemaCheck = JpaSchemaConsistencyCheck.forMigration(registrar);
        this.extensions = extensions;
    }

    /**
     * Registers an entity's tables with the schema documentation and the
     * migration.
     *
     * {@snippet :
     *
     * artefacts.registerTables(metadata, source, detections, environment);
     * }
     *
     * @param metadata    the entity.
     * @param source      its declaration.
     * @param detections  the JPA detections its source yields.
     * @param environment the host compiler services.
     */
    public void registerTables(
        final EntityMetadata metadata, final SourceType source, final EntityJpaDetections detections,
        final SourceEnvironment environment) {

        final List<SpecialColumn> specialColumns = extensions.specialColumns(metadata, source, environment);
        final RelationalMapping mapping = JpaRelationalMapping.of(metadata, detections, specialColumns,
            EmbeddedElementCollections.resolve(metadata, environment, extensions));
        schemaDocWriter.addEntity(metadata, mapping.keyColumns());
        migrationRegistrar.register(metadata, source, mapping);
    }

    /**
     * Registers the files generated for an entity with the schema check.
     *
     * {@snippet :
     *
     * artefacts.registerMapping(metadata, detections, source, generatedFiles);
     * }
     *
     * @param metadata   the entity.
     * @param detections the JPA detections the files were generated from.
     * @param source     the entity's declaration.
     * @param generated  every file generated for the entity.
     */
    public void registerMapping(
        final EntityMetadata metadata, final EntityJpaDetections detections, final SourceType source,
        final List<JavaFile> generated) {

        schemaCheck.register(metadata, detections, source, generated);
    }

    /**
     * Writes the schema documentation and the migration, then reports, once
     * per compilation, every difference between the migration and the
     * generated mapping.
     *
     * {@snippet :
     *
     * artefacts.flush(environment);
     * }
     *
     * @param environment the host compiler services.
     */
    public void flush(final SourceEnvironment environment) {

        schemaDocWriter.writeIfNotEmpty(environment);
        migrationRegistrar.writeIfNotEmpty(environment);
        schemaCheck.report(migrationRegistrar.writtenScripts().values(), environment);
    }
}
