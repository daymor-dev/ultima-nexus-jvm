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
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MappedSchemaReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.MigrationScriptReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaConsistency;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaMismatch;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck.SchemaSnapshot;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * Generates, for a set of entities, both the JPA mapping and the database
 * migration the way a compilation does — the entity through
 * {@link EntityClassGenerator} with every persistence extension on the
 * classpath, the migration through {@link MigrationRegistrar} fed by
 * {@link JpaRelationalMapping} — and compares the schema each implies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GeneratedSchema {

    /** The processor name stamped into the generated types. */
    private static final String PROCESSOR = "schema-consistency-test";

    /** The conventional key field of a strongly-typed identifier. */
    private static final String ID_FIELD = "id";

    /** Every persistence extension on the test classpath, as a compilation loads them. */
    private static final EntityGenerationExtensions EXTENSIONS
        = EntityGenerationExtensions.load(Thread.currentThread().getContextClassLoader());

    /** The entities of the compilation, in registration order. */
    private final List<Shape> shapes = new ArrayList<>();

    /**
     * Adds an entity declared without schema annotations beyond its metadata.
     *
     * @param  metadata   the entity.
     * @param  detections the JPA detections its source yields.
     * @return            this compilation.
     */
    GeneratedSchema add(final EntityMetadata metadata, final EntityJpaDetections detections) {

        return add(metadata, detections, sourceOf(metadata));
    }

    /**
     * Adds an entity whose source carries annotations the extensions read.
     *
     * @param  metadata   the entity.
     * @param  detections the JPA detections its source yields.
     * @param  source     its annotated source.
     * @return            this compilation.
     */
    GeneratedSchema
        add(final EntityMetadata metadata, final EntityJpaDetections detections, final FakeSourceType source) {

        shapes.add(new Shape(metadata, detections, source));
        return this;
    }

    /**
     * Returns every difference between the generated mapping and the generated
     * migration.
     *
     * @return the mismatches, empty when the two agree.
     */
    List<SchemaMismatch> mismatches() {

        return SchemaConsistency.compare(mapped(), migrated());
    }

    /**
     * Returns the schema the generated entities expect.
     *
     * @return the mapped schema.
     */
    SchemaSnapshot mapped() {

        final MappedSchemaReader reader = new MappedSchemaReader();

        for (final Shape shape: shapes) {

            reader.add(entityOf(shape));
            final EntityJpaDetections.CompositeKeyInfo key = shape.detections().compositeKey();
            final @Nullable JavaFile companion = key.companionFile();

            if (companion != null) {

                reader.add(companion);
            }
            final EntityJpaDetections.@Nullable StronglyTypedKey wrapped = key.stronglyTyped();
            final @Nullable ClassName wrapper = key.type();

            if (wrapped != null && wrapper != null) {

                final @Nullable TypeName value = wrapped.detection().innerValueType();

                if (value != null) {

                    reader.addKeyWrapper(wrapper, StronglyTypedIdEmbeddableGenerator.resolveColumnName(ID_FIELD,
                        wrapped.idStrategyConfig().columnName()), value);
                }
            }
        }
        return reader.read();
    }

    /**
     * Returns the schema the generated migration creates.
     *
     * @return the migrated schema.
     */
    SchemaSnapshot migrated() {

        return MigrationScriptReader.read(migrationScripts().values());
    }

    /**
     * Returns the generated migration scripts, by path.
     *
     * @return the scripts.
     */
    Map<String, String> migrationScripts() {

        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        for (final Shape shape: shapes) {

            registrar.register(shape.metadata(), shape.source(),
                JpaRelationalMapping.of(shape.metadata(), shape.detections(),
                    EXTENSIONS.specialColumns(shape.metadata(), shape.source(), environment), Map.of()));
        }
        registrar.writeIfNotEmpty(environment);
        return environment.recorded().writtenResources();
    }

    private static JavaFile entityOf(final Shape shape) {

        final EntityMetadata metadata = shape.metadata();
        final EntityJpaDetections detections = shape.detections();
        final EntityGeneratorConfig config = EntityGeneratorConfig.builder()
            .naming(metadata.packageName(), metadata.entityTypeName().simpleName(), metadata.sourceTypeName(),
                metadata.sourceKind(), metadata.tableName())
            .flags(new PersistenceFlags(metadata.versioned(), metadata.auditable(), metadata.softDelete(),
                metadata.tenantScope(), OwnershipConfig.none()))
            .inheritance(metadata.inheritanceStrategy(), metadata.discriminatorColumn(), metadata.discriminatorValue(),
                parentLinkOf(metadata))
            .idModel(
                new SourceIdFieldReader.IdField(metadata.idType(),
                    FakeSourceProperty.of(ID_FIELD, metadata.idType().toString())),
                detections.idStrategyConfig(), detections.compositeKey().type())
            .properties(metadata.properties())
            .detections(detections.toAutoDetections(metadata.persistenceConfig(), CachedConfig.disabled()))
            .processing(new ProcessingContext(identityMethodBuilder(), PROCESSOR, Set.of(), false))
            .build();
        return new EntityClassGenerator(config, ExtensionDispatcher.forGenerator(EXTENSIONS, config)).generate();
    }

    private static @Nullable ParentLink parentLinkOf(final EntityMetadata metadata) {

        if (metadata.parentEntityType() == null) {

            return null;
        }
        return new ParentLink(metadata.parentEntityType(), metadata.parentInheritanceStrategy(),
            metadata.parentProperties());
    }

    private static AbstractIdentityMethodBuilder identityMethodBuilder() {

        final @Nullable AbstractIdentityMethodBuilder contributed = EXTENSIONS.resolveIdentityMethodBuilder();

        if (contributed == null) {

            return new DefaultIdentityMethodBuilder();
        }
        return contributed;
    }

    private static FakeSourceType sourceOf(final EntityMetadata metadata) {

        return FakeSourceType.of(metadata.sourceTypeName().canonicalName(), SourceShape.RECORD, List.of(), List.of());
    }

    /**
     * One entity of the compilation.
     *
     * @param  metadata   the entity.
     * @param  detections its JPA detections.
     * @param  source     its source declaration.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    private record Shape(EntityMetadata metadata, EntityJpaDetections detections, FakeSourceType source) {}
}
