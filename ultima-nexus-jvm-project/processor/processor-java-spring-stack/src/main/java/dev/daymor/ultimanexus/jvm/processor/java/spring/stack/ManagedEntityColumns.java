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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Names the generated entity members the Domain-to-Entity mapper must not write.
 *
 * <p>
 * The version, the audit columns and the row-level tenant discriminator belong to the framework: the domain type
 * carries none of them, so the mapper leaves them to the persistence layer instead of reporting them unmapped.
 * </p>
 *
 * {@snippet :
 *
 * Set<String> ignored = ManagedEntityColumns.of(metadata, false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ManagedEntityColumns {

    /** Generated row-level tenant discriminator field name. */
    private static final String TENANT_ID_FIELD = "tenantId";

    /** Generated optimistic-lock version field name. */
    private static final String VERSION_FIELD = "version";

    /** Generated audit field names, server-controlled and without a setter on the generated entity. */
    private static final List<String> AUDIT_FIELDS
        = List.of("createdAt", "lastModifiedAt", "createdBy", "lastModifiedBy");

    private ManagedEntityColumns() {

        // Not instantiable
    }

    /**
     * Returns the entity members the mapper must not write, and, when {@code relationshipsOnly}, the subset it must
     * not read either.
     *
     * <p>
     * The relationship subset is the reverse-direction ignore set, and it applies only where the store manages
     * associations itself: such a relationship is lazily loaded, and reading it after the persistence session has
     * closed fails. Where the adapter fetched the related rows itself they must be carried through. The
     * framework-managed columns are write-only concerns and stay out of it either way.
     * </p>
     *
     * @param  metadata          the entity metadata.
     * @param  relationshipsOnly whether to return only the relationships.
     * @return                   the member names to ignore.
     */
    static Set<String> of(final EntityMetadata metadata, final boolean relationshipsOnly) {

        final Set<String> managed = new LinkedHashSet<>();

        if (!relationshipsOnly) {

            managed.addAll(frameworkManaged(metadata));
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()
                && MapperRelationshipPolicy.isIgnored(metadata, property, relationshipsOnly)) {

                managed.add(property.fieldName());
            }
        }
        return managed;
    }

    /**
     * Returns the generated entity columns the framework writes itself: the optimistic-lock version, the audit
     * columns and the row-level tenant discriminator.
     *
     * @param  metadata the entity metadata.
     * @return          the framework-managed member names, in a stable order.
     */
    static Set<String> frameworkManaged(final EntityMetadata metadata) {

        final Set<String> managed = new LinkedHashSet<>();

        if (metadata.versioned()) {

            managed.add(VERSION_FIELD);
        }

        if (metadata.auditable()) {

            managed.addAll(AUDIT_FIELDS);
        }

        if (metadata.tenantScope().emitsDiscriminatorColumn() && !keepsInsertOnlyColumnsOutOfBuilder(metadata)) {

            managed.add(TENANT_ID_FIELD);
        }
        return managed;
    }

    /**
     * Returns whether the generated entity of the entity's store keeps its insert-only columns (the row-level tenant
     * discriminator, the soft-delete flag) out of its builder.
     *
     * <p>
     * The Spring Data JDBC and R2DBC entities declare those columns as private insert-only fields that the adapter
     * writes itself, outside the builder, the constructors and the equality. A mapper that names one as an ignored
     * target would be rejected for an unknown property of the builder, so the mapper names none.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity is stored through Spring Data JDBC or R2DBC.
     */
    static boolean keepsInsertOnlyColumnsOutOfBuilder(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasR2dbcOutput() || metadata.adapterPlan().hasJdbcOutput();
    }
}
