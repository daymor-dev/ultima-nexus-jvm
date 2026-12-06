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
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.dto.CompiledJsonAnnotator;
import dev.daymor.ultimanexus.jvm.processor.java.jdbc.JdbcEntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jooq.PlainEntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.ExtensionDispatcher;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.ProcessingContext;
import dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcEntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits the {@code {Entity}Entity} class, choosing the shape the entity's
 * persistence backend requires.
 *
 * <p>
 * Each backend maps its table differently, so each needs a differently
 * shaped entity: jOOQ maps by its generated {@code Tables.*} and takes a
 * bare POJO; Spring Data JDBC and R2DBC read Spring Data's relational
 * mapping and take {@code @Table} / {@code @Id} / {@code @Column} — the
 * blocking and reactive twins of one shape; JPA takes the full
 * mapping-aware generator with its detections, inheritance, and embeddable
 * resolution. Keeping that choice and the JPA property mapping it feeds
 * here leaves the stack orchestrator to orchestrating.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile entity = new EntityClassEmitter(processorName, identityMethodBuilder, extensions, excludedPackages)
 *     .generateEntity(metadata, detections);
 * }
 *
 * @author Malcolm Rozé
 * @see    StackGenerationOrchestrator
 * @since  0.9.0
 */
final class EntityClassEmitter {

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The identity-method builder the JPA generator emits with. */
    private final AbstractIdentityMethodBuilder identityMethodBuilder;

    /** The SPI extension registry the JPA generator dispatches to. */
    private final EntityGenerationExtensions extensions;

    /** Packages excluded from generated-source imports. */
    private final Set<String> excludedPackages;

    /**
     * Creates an emitter bound to the processor's generation context.
     *
     * @param processor the canonical processor name.
     * @param identity  the identity-method builder.
     * @param spis      the SPI extension registry.
     * @param excluded  the packages excluded from generated imports.
     */
    EntityClassEmitter(
        final String processor, final AbstractIdentityMethodBuilder identity, final EntityGenerationExtensions spis,
        final Set<String> excluded) {

        this.processorName = processor;
        this.identityMethodBuilder = identity;
        this.extensions = spis;
        this.excludedPackages = excluded;
    }

    /**
     * Returns the entity class emitted by a non-JPA persistence backend, or
     * {@code null} when the entity is persisted through JPA and the
     * mapping-aware JPA generator shapes it instead.
     *
     * <p>
     * jOOQ maps by generated table rather than by annotation, so its entity
     * is a bare POJO; Spring Data JDBC and R2DBC both read Spring Data's
     * relational mapping, so theirs carry {@code @Table} / {@code @Id} /
     * {@code @Column} — blocking and reactive twins of the same shape.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  environment the environment used to probe the compile
     *                     classpath, or {@code null} when unavailable.
     * @return             the generated entity class, or {@code null} for JPA.
     */
    @Nullable
    JavaFile generateNonJpaEntity(final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        final AdapterPlan plan = metadata.adapterPlan();
        final JavaFile entity;

        if (emitsPlainPojoEntity(plan)) {

            entity = new PlainEntityClassGenerator(metadata, processorName).generate();
        } else if (plan.hasJdbcOutput()) {

            entity = new JdbcEntityClassGenerator(metadata, processorName).generate();
        } else if (plan.hasR2dbcOutput()) {

            entity = new R2dbcEntityClassGenerator(metadata, processorName,
                wireTypeSerializerAnnotations(metadata, environment)).generate();
        } else {

            entity = null;
        }
        return entity;
    }

    /**
     * Resolves the serializer annotations the generated entity must carry
     * because the reactive stack sends and receives the entity itself.
     *
     * <p>
     * The blocking stack always puts a DTO on the wire, so its entity needs
     * no serializer marker. The reactive controller binds the entity in
     * every body position, so a compile-time serializer that finds no marker
     * on it has no converter and every request fails to deserialize.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  environment the environment used to probe the compile
     *                     classpath, or {@code null} when unavailable.
     * @return             the class-level annotations the entity must carry,
     *                     empty on every stack that puts a DTO on the wire.
     */
    private static List<AnnotationSpec> wireTypeSerializerAnnotations(
        final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        if (environment == null || !metadata.adapterPlan().hasReactiveRestInput()) {

            return List.of();
        }
        return CompiledJsonAnnotator.annotations(environment);
    }

    private static @Nullable ParentLink parentLinkOf(final EntityMetadata metadata) {

        if (metadata.parentEntityType() == null) {

            return null;
        }
        return new ParentLink(metadata.parentEntityType(), metadata.parentInheritanceStrategy(),
            metadata.parentProperties());
    }

    JavaFile generateEntity(
        final EntityMetadata metadata, final EntityJpaDetections detections,
        final @Nullable SourceEnvironment environment) {

        // Checked first: the JPA-only property mapping, embeddable type map and parent link below are
        // wasted work for a backend that shapes its own entity.
        final JavaFile nonJpaEntity = generateNonJpaEntity(metadata, environment);

        if (nonJpaEntity != null) {

            return nonJpaEntity;
        }
        final SourceIdFieldReader.IdField idInfo = new SourceIdFieldReader.IdField(metadata.idType(), null);

        final List<AnnotationSpec> nullableAnnotation
            = List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());

        final List<PropertyDescriptor> entityProperties = JpaEntityProperties.map(metadata, nullableAnnotation);

        final EntityGeneratorConfig config = EntityGeneratorConfig.builder()
            .naming(metadata.packageName(), metadata.entityTypeName().simpleName(), metadata.sourceTypeName(),
                metadata.sourceKind(), metadata.tableName())
            .flags(new PersistenceFlags(metadata.versioned(), metadata.auditable(), metadata.softDelete(),
                metadata.tenantScope(), OwnershipConfig.none()))
            .inheritance(metadata.inheritanceStrategy(), metadata.discriminatorColumn(), metadata.discriminatorValue(),
                parentLinkOf(metadata))
            .idModel(idInfo, detections.idStrategyConfig(), detections.compositeKey().type())
            .properties(entityProperties)
            .detections(detections.toAutoDetections(metadata.persistenceConfig(), metadata.dtoContext().cachedConfig()))
            .processing(new ProcessingContext(identityMethodBuilder, processorName, excludedPackages,
                !metadata.naming().dtoTypology().isSame()))
            .build();

        return new EntityClassGenerator(config, ExtensionDispatcher.forGenerator(extensions, config)).generate();
    }

    /**
     * Returns whether the entity is generated as a plain POJO carrying no
     * persistence-mapping annotations: a jOOQ-backed entity (mapped by the
     * generated {@code Tables.*}, not annotations) or a store-free entity —
     * one whose only output is a messaging producer, an HTTP client, an AI
     * model, or a notification, blocking or reactive.
     *
     * <p>
     * A store-free entity is never persisted, so it has no table. Mapping it
     * with {@code @Entity} would declare one anyway: the persistence provider
     * then expects that table at start-up — failing schema validation against
     * a migrated database, or creating an unused table under {@code ddl-auto}
     * — and a reactive application would need JPA on its classpath for a
     * class that never touches it.
     * </p>
     *
     * @param  adapterPlan the entity's resolved adapter plan.
     * @return             {@code true} when the entity is a plain POJO.
     */
    private static boolean emitsPlainPojoEntity(final AdapterPlan adapterPlan) {

        return adapterPlan.hasJooqOutput() || !adapterPlan.hasRelationalStore();
    }
}
