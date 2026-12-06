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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Extension point contributed by a persistence or framework module to
 * shape how the base processor emits generated code.
 *
 * <p>
 * Implementations are discovered via {@link java.util.ServiceLoader}
 * and invoked in {@link #order()} order during entity generation. Every
 * method has a no-op or neutral default, so an implementation needs to
 * override only the hooks it cares about. This keeps the interface
 * usable for tiny per-concern extensions and full-stack extensions
 * alike.
 * </p>
 *
 * <p>
 * The SPI is intentionally persistence-agnostic — it references only
 * JavaPoet, {@code javax.lang.model}, and the common
 * {@link PropertyDescriptor}. Extensions own every vendor annotation
 * they emit ({@code @Entity}, {@code @SoftDelete},
 * {@code @CreatedDate}, etc.). The base processor fans out calls to
 * registered extensions via
 * {@link EntityGenerationExtensions}.
 * </p>
 *
 * {@snippet :
 *
 * public final class JpaEntityGenerationExtension implements EntityGenerationExtension {
 *
 *     @Override
 *     public int order() {
 *
 *         return 100;
 *     }
 *
 *     @Override
 *     public
 *         void contributeClassAnnotations(final TypeSpec.Builder typeBuilder, final EntityGenerationContext context) {
 *
 *         typeBuilder.addAnnotation(ClassName.get("jakarta.persistence", "Entity"));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface EntityGenerationExtension {

    /** The default priority — extensions with a lower value run first. */
    int DEFAULT_ORDER = 100;

    /**
     * Returns the priority for ordering among other registered
     * extensions; lower values run first. Stable tiebreaker is
     * alphabetical by class name.
     *
     * @return the priority, defaults to {@link #DEFAULT_ORDER}
     */
    default int order() {

        return DEFAULT_ORDER;
    }

    /**
     * Contributes class-level annotations on the generated entity
     * type. Called once per entity. The same {@code TypeSpec.Builder}
     * is shared across all extensions.
     *
     * @param typeBuilder the JavaPoet type builder for the entity
     * @param context     the generation context
     */
    default void contributeClassAnnotations(final TypeSpec.Builder typeBuilder, final EntityGenerationContext context) {

        // no-op by default
    }

    /**
     * Contributes annotations to the id field (for example
     * {@code @Id}, {@code @GeneratedValue}, {@code @UuidGenerator},
     * {@code @Tsid}). Called once per entity for the single id field.
     *
     * @param fieldBuilder the JavaPoet field builder for the id
     * @param idType       the resolved id type
     * @param context      the generation context
     */
    default void contributeIdField(
        final FieldSpec.Builder fieldBuilder, final TypeName idType, final EntityGenerationContext context) {

        // no-op by default
    }

    /**
     * Contributes annotations to a scalar (non-relationship) field —
     * for example {@code @Column}, {@code @Enumerated},
     * {@code @NaturalId}, {@code @Formula}.
     *
     * @param fieldBuilder the JavaPoet field builder
     * @param property     the property descriptor being materialised
     * @param context      the generation context
     */
    default void contributeScalarField(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property,
        final EntityGenerationContext context) {

        // no-op by default
    }

    /**
     * Contributes annotations to a relationship field — for example
     * {@code @ManyToOne}, {@code @OneToMany}, {@code @JoinColumn},
     * {@code @JoinTable}.
     *
     * @param fieldBuilder the JavaPoet field builder
     * @param property     the relationship property descriptor
     * @param context      the generation context
     */
    default void contributeRelationshipField(
        final FieldSpec.Builder fieldBuilder, final PropertyDescriptor property,
        final EntityGenerationContext context) {

        // no-op by default
    }

    /**
     * Contributes special (non-user-declared) fields — auditing
     * timestamps, version columns, soft-delete flags, etc. — along
     * with their getters, builder properties, and entity listeners.
     *
     * @param  context the generation context
     * @return         the contribution, or
     *                 {@link SpecialFieldsContribution#NONE} to skip
     */
    default SpecialFieldsContribution contributeSpecialFields(final EntityGenerationContext context) {

        return SpecialFieldsContribution.NONE;
    }

    /**
     * Contributes the framework-injected table columns this backend
     * adds for the given entity beyond its declared fields — auditing
     * timestamps, a version counter, a soft-delete marker — so the
     * generated database migration matches the generated entity.
     *
     * <p>
     * The backend that owns the special field supplies the column name
     * and SQL type, keeping the vendor-neutral migration generator free
     * of any persistence-library naming convention. The default returns
     * no columns.
     * </p>
     *
     * @param  metadata the entity whose special columns are requested;
     *                  exposes the {@code versioned} / {@code auditable}
     *                  / {@code softDelete} flags
     * @return          the special columns to append to the entity's
     *                  table, never {@code null}
     */
    default List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        return List.of();
    }

    /**
     * Returns the special columns the backend adds to the entity's
     * table, given both the resolved metadata and the source
     * declaration.
     *
     * <p>
     * The source-aware form exists for a column whose shape comes from
     * an annotation the neutral metadata does not carry — the
     * generated full-text {@code tsvector}, whose SQL expression is
     * built from the declared searchable fields. A backend that needs
     * nothing beyond the metadata leaves this alone; the default
     * delegates to {@link #specialColumns(EntityMetadata)}.
     * </p>
     *
     * {@snippet :
     *
     * List<SpecialColumn> columns = extension.specialColumns(metadata, sourceType, environment);
     * }
     *
     * @param  metadata    the entity whose special columns are requested.
     * @param  sourceType  the entity's source declaration.
     * @param  environment the host compiler services, for resolving the
     *                     declaration.
     * @return             the special columns to append to the entity's
     *                     table, never {@code null}.
     */
    default List<SpecialColumn> specialColumns(
        final EntityMetadata metadata, final SourceType sourceType, final SourceEnvironment environment) {

        return specialColumns(metadata);
    }

    /**
     * Returns whether an annotation present on a user field should
     * suppress auto-detection for that field (for example, a
     * user-written {@code @Transient} or {@code @Formula}).
     *
     * @param  annotation the annotation under inspection
     * @return            {@code true} to suppress auto-detection
     */
    default boolean suppressesAutoDetection(final SourceAnnotation annotation) {

        return false;
    }

    /**
     * Returns whether an annotation present on a scalar field turns
     * that field into a virtual / read-only column (for example a
     * Hibernate {@code @Formula} SQL expression). When any registered
     * extension returns {@code true}, the base JPA emission skips the
     * standard column / embedded / enum inferences that would either
     * be invalid or silently ignored on such a virtual column.
     *
     * <p>
     * Paired with {@link #suppressesAutoDetection(SourceAnnotation)},
     * but operates on the post-extraction {@link AnnotationSpec}
     * flowing through the scalar-field builder rather than on the
     * annotation as written in source.
     * </p>
     *
     * @param  spec the annotation spec under inspection
     * @return      {@code true} if the annotation marks the field as
     *              a virtual column
     */
    default boolean suppressesScalarInference(final AnnotationSpec spec) {

        return false;
    }

    /**
     * Returns whether an annotation present on a user field marks it
     * as an implicit business or natural key (for example Hibernate's
     * {@code @NaturalId}).
     *
     * @param  annotation the annotation under inspection
     * @return            {@code true} if the annotation implies a
     *                    natural / business key
     */
    default boolean isImplicitBusinessKey(final SourceAnnotation annotation) {

        return false;
    }

    /**
     * Returns whether a declaration is considered a persistence
     * entity — controls relationship auto-detection.
     *
     * @param  sourceType the declaration under inspection
     * @return            {@code true} if the declaration is an entity
     */
    default boolean isEntityType(final SourceType sourceType) {

        return false;
    }

    /**
     * Returns whether a declaration is considered an embeddable
     * value-object type.
     *
     * @param  sourceType the declaration under inspection
     * @return            {@code true} if the declaration is embeddable
     */
    default boolean isEmbeddableType(final SourceType sourceType) {

        return false;
    }

    /**
     * Returns the vendor-specific identity-method builder
     * ({@code equals} / {@code hashCode} / {@code compareTo})
     * this extension contributes — for example, Hibernate's
     * proxy-aware builder. Returns {@code null} when the extension
     * has no opinion; the processor falls back to the default
     * implementation when every registered extension returns
     * {@code null}.
     *
     * <p>
     * When more than one extension returns non-{@code null}, the
     * registry picks the first match in {@link #order()} order.
     * </p>
     *
     * @return the identity-method builder, or {@code null} for the
     *         default
     */
    default @Nullable AbstractIdentityMethodBuilder identityMethodBuilder() {

        return null;
    }
}
