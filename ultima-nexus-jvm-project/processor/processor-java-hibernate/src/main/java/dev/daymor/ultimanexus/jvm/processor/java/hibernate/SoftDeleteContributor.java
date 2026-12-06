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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;

/**
 * Emits the class-level soft-delete annotations on a generated entity,
 * choosing the strategy by whether the entity is restorable.
 *
 * <p>
 * A plain soft-delete entity uses Hibernate's {@code @SoftDelete}, whose
 * indicator column is unmapped — simplest, but a deleted row can never be
 * read or restored. A restorable entity instead maps an explicit
 * {@code deleted} column (contributed by
 * {@link SoftDeleteColumnFieldFactory}) and pairs it with
 * {@code @SQLDelete} (a delete becomes {@code set deleted = true}) and
 * {@code @SQLRestriction("deleted = false")} (every read hides deleted
 * rows). Because the column is mapped, restore is a well-defined update
 * against it rather than a filter-bypassing hack on an unmapped column.
 * </p>
 *
 * {@snippet :
 *
 * if (config.softDelete()) {
 *
 *     SoftDeleteContributor.contribute(typeBuilder, config);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SoftDeleteColumnFieldFactory
 * @since  0.9.0
 */
final class SoftDeleteContributor {

    /** The Hibernate annotations package. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** Hibernate's {@code @SoftDelete} annotation. */
    private static final ClassName SOFT_DELETE = ClassName.get(HIBERNATE_ANNOTATIONS, "SoftDelete");

    /** Hibernate's {@code @SQLDelete} annotation. */
    private static final ClassName SQL_DELETE = ClassName.get(HIBERNATE_ANNOTATIONS, "SQLDelete");

    /** Hibernate's {@code @SQLRestriction} annotation. */
    private static final ClassName SQL_RESTRICTION = ClassName.get(HIBERNATE_ANNOTATIONS, "SQLRestriction");

    /** The annotation {@code value} member name. */
    private static final String VALUE_MEMBER = "value";

    /** The {@code @SQLDelete} {@code sql} member name. */
    private static final String SQL_MEMBER = "sql";

    /** Prefix of the soft-delete {@code UPDATE} statement up to the {@code SET} clause. */
    private static final String UPDATE_SET = "update %s set %s = true";

    private SoftDeleteContributor() {

        // Not instantiable
    }

    /**
     * Returns whether the entity uses the restorable mapped-column
     * soft-delete strategy rather than Hibernate's {@code @SoftDelete}.
     *
     * @param  config the entity generator config.
     * @return        {@code true} when the entity is both soft-delete and
     *                restorable.
     */
    static boolean isRestorable(final EntityGeneratorConfig config) {

        final PersistenceConfig persistence = config.persistenceConfig();
        return config.softDelete() && persistence != null && persistence.restorable();
    }

    /**
     * Returns whether the entity emits the mapped-{@code deleted}-column
     * soft-delete strategy ({@code @SQLDelete} + {@code @SQLRestriction} on the
     * root table) rather than Hibernate's class-level {@code @SoftDelete}.
     *
     * <p>
     * The mapped-column strategy is used when the entity is restorable, and also
     * when it owns an {@code @ElementCollection} or {@code @ManyToMany}
     * collection: Hibernate's {@code @SoftDelete} cascades onto those collection
     * tables and then fails a multi-element clear with
     * {@code BatchedTooManyRowsAffectedException}, because it issues one bulk
     * soft-delete row-mark under a single-row batch expectation. The
     * {@code @SQLDelete}/{@code @SQLRestriction} strategy targets only the root
     * table, so the owned collection rows are physically deleted with correct
     * per-row batch counts.
     * </p>
     *
     * @param  config the entity generator config.
     * @return        {@code true} when the mapped-column strategy applies.
     */
    static boolean usesMappedColumnStrategy(final EntityGeneratorConfig config) {

        return config.softDelete() && (isRestorable(config) || ownsCollection(config));
    }

    private static boolean ownsCollection(final EntityGeneratorConfig config) {

        if (!config.elementCollections().isEmpty()) {

            return true;
        }

        for (final PropertyDescriptor property: config.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null
                && relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY
                && relationship.mappedBy().isEmpty()) {

                return true;
            }
        }
        return false;
    }

    private static String sqlDelete(final EntityGeneratorConfig config, final String column) {

        final String setClause = String.format(UPDATE_SET, config.tableName(), column);

        if (config.versioned()) {

            return setClause + ", version = version + 1 where id = ? and version = ?";
        }
        return setClause + " where id = ?";
    }

    /**
     * Contributes the soft-delete class annotations to {@code typeBuilder}.
     *
     * @param typeBuilder the entity type being built.
     * @param config      the entity generator config (already known to be
     *                    soft-delete).
     */
    static void contribute(final TypeSpec.Builder typeBuilder, final EntityGeneratorConfig config) {

        if (!usesMappedColumnStrategy(config)) {

            typeBuilder.addAnnotation(SOFT_DELETE);
            return;
        }
        final String column = SoftDeleteColumnFieldFactory.DELETED_FIELD;
        typeBuilder.addAnnotation(
            AnnotationSpec.builder(SQL_DELETE).addMember(SQL_MEMBER, "$S", sqlDelete(config, column)).build());
        typeBuilder.addAnnotation(
            AnnotationSpec.builder(SQL_RESTRICTION).addMember(VALUE_MEMBER, "$S", column + " = false").build());
    }
}
