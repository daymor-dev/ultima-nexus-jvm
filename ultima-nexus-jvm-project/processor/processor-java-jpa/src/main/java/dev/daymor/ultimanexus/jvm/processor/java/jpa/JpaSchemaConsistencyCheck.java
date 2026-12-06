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

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MappedSchemaReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MigrationScriptReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaConsistency;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaMismatch;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Checks, once per compilation, that the generated migration creates the
 * schema the generated JPA entities expect, and reports every mismatch as
 * one compilation error.
 *
 * <p>
 * The persistence provider validates the schema at startup and stops at the
 * first mismatch, so a drift between the two generators would otherwise cost
 * one failed boot per mismatch. Every processor that generates a JPA entity
 * registers it here; the processor that flushes the migration then compares
 * the registered mapping with the scripts it wrote, through
 * {@link SchemaConsistency}. Processors of one compilation share one check,
 * just as they share one migration, so the comparison runs once over the
 * whole schema whichever processor flushes first.
 * </p>
 *
 * <p>
 * Only entities the migration creates are registered: an entity persisted by
 * another backend has no JPA mapping, and one whose {@code @GenerateMigration}
 * is disabled has a schema the application owns.
 * </p>
 *
 * {@snippet :
 *
 * JpaSchemaConsistencyCheck check = JpaSchemaConsistencyCheck.forMigration(registrar);
 *
 * check.register(metadata, detections, source, generatedFiles);
 * // after the migration is flushed
 * check.report(registrar.writtenScripts().values(), environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JpaSchemaConsistencyCheck {

    /** The field a strongly-typed identifier's column is named after unless renamed. */
    private static final String ID_FIELD = "id";

    /**
     * The check of each running compilation, keyed weakly on the migration
     * registrar every processor of that compilation shares, so the check is
     * scoped exactly like the migration it compares against.
     */
    private static final Map<MigrationRegistrar, JpaSchemaConsistencyCheck> BY_MIGRATION
        = Collections.synchronizedMap(new WeakHashMap<>());

    /** The mapping registered so far. */
    private final MappedSchemaReader mapping = new MappedSchemaReader();

    /** The first registered declaration, where the report is attached. */
    private @Nullable SourceElement origin;

    /** Whether the comparison has run, so a second processor's flush adds nothing. */
    private boolean reported;

    /**
     * Returns the check of the migration a registrar writes, creating it on
     * first use. Every processor of a compilation shares one registrar, so
     * every processor that asks with it shares one check.
     *
     * {@snippet :
     *
     * JpaSchemaConsistencyCheck check = JpaSchemaConsistencyCheck.forMigration(registrar);
     * }
     *
     * @param  registrar the compilation's migration registrar.
     * @return           the check of that migration.
     */
    public static JpaSchemaConsistencyCheck forMigration(final MigrationRegistrar registrar) {

        return BY_MIGRATION.computeIfAbsent(Objects.requireNonNull(registrar, "registrar"),
            key -> new JpaSchemaConsistencyCheck());
    }

    /**
     * Registers the mapping generated for one entity when its table is
     * created by the generated migration and mapped by JPA.
     *
     * {@snippet :
     *
     * check.register(metadata, detections, source, orchestrator.generateAll(metadata, detections, ...));
     * }
     *
     * @param metadata   the entity.
     * @param detections the JPA detections the entity was generated from.
     * @param source     the entity's declaration.
     * @param generated  every file generated for the entity; the entity, its
     *                   embeddables, and its composite key are read, the
     *                   rest ignored.
     */
    public void register(
        final EntityMetadata metadata, final EntityJpaDetections detections, final SourceType source,
        final List<JavaFile> generated) {

        if (!metadata.adapterPlan().hasJpaOutput()
            || !metadata.adapterPlan().hasRelationalStore()
            || !MigrationDirectiveReader.resolve(source).enabled()) {

            return;
        }

        if (origin == null) {

            origin = source;
        }
        generated.forEach(mapping::add);
        registerKeyWrapper(detections.compositeKey());
    }

    /**
     * Compares the registered mapping with the written migration and reports
     * every mismatch as one compilation error; runs at most once per
     * compilation.
     *
     * {@snippet :
     *
     * check.report(registrar.writtenScripts().values(), environment);
     * }
     *
     * @param scripts     the written migration scripts.
     * @param environment the host compiler services.
     */
    public void report(final Collection<String> scripts, final SourceEnvironment environment) {

        final @Nullable SourceElement reportedOn = origin;

        if (reported || reportedOn == null || scripts.isEmpty()) {

            return;
        }
        reported = true;
        final List<SchemaMismatch> mismatches
            = SchemaConsistency.compare(mapping.read(), MigrationScriptReader.read(scripts));

        if (!mismatches.isEmpty()) {

            final String message = SchemaConsistency.describe(mismatches);
            environment.error(message, reportedOn);
        }
    }

    // A strongly-typed identifier's wrapper is written as raw source, so its single column is stated here.
    private void registerKeyWrapper(final EntityJpaDetections.CompositeKeyInfo key) {

        final EntityJpaDetections.@Nullable StronglyTypedKey wrapped = key.stronglyTyped();
        final @Nullable ClassName wrapper = key.type();

        if (wrapped == null || wrapper == null) {

            return;
        }
        final @Nullable TypeName value = wrapped.detection().innerValueType();

        if (value != null) {

            mapping.addKeyWrapper(wrapper,
                StronglyTypedIdEmbeddableGenerator.resolveColumnName(ID_FIELD, wrapped.idStrategyConfig().columnName()),
                value);
        }
    }
}
