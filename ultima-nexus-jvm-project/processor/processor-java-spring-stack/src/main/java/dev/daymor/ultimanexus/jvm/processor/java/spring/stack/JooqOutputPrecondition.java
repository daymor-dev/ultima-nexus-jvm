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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates the constraints the jOOQ output adapter places on an entity
 * before any jOOQ codegen runs: every relationship it declares must be one
 * the adapter maps, and the entity must not be versioned.
 *
 * <p>
 * The generated jOOQ adapter maps a to-one relationship through its
 * foreign-key column and a many-to-many through its join table, and reads
 * an inverse side through the owning side's key. A relationship shape
 * outside that set is rejected with a clear, actionable diagnostic rather
 * than silently miscompiling, and belongs on the JPA output adapter.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = JooqOutputPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
public final class JooqOutputPrecondition {

    private JooqOutputPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that every relationship a jOOQ-output entity declares is
     * one the adapter maps.
     *
     * <p>
     * For an entity that does not carry the jOOQ output adapter the check
     * is inert and returns {@code true}. Otherwise a relationship field or
     * a composite key emits a an error anchored on
     * {@code element} and the method returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity does not use the jOOQ
     *                     output adapter, or when every relationship it
     *                     declares is mappable; {@code false} otherwise.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasJooqOutput()) {

            return true;
        }

        final String violation = violationOf(metadata);

        if (violation != null) {

            environment.error(violation, origin);
            return false;
        }
        return true;
    }

    private static @Nullable String violationOf(final EntityMetadata metadata) {

        if (metadata.versioned()) {

            return versionedMessage(metadata);
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && !isMappable(property.relationship())) {

                return elementCollectionMessage(metadata, property);
            }
        }
        return null;
    }

    /**
     * Returns whether the jOOQ adapter can map the relationship: a to-one
     * through its foreign key, a many-to-many through its join table, and
     * an inverse side through the owning side's key.
     *
     * @param  relationship the relationship to test.
     * @return              whether the adapter maps it.
     */
    private static boolean isMappable(final RelationshipDescriptor relationship) {

        return relationship.isToOne() || relationship.isCollection();
    }

    private static String messagePrefix(final EntityMetadata metadata) {

        return "@PersistJooq on entity " + metadata.entitySimpleName();
    }

    private static String versionedMessage(final EntityMetadata metadata) {

        return messagePrefix(metadata)
            + " is versioned, and the jOOQ output adapter does not write a version column or check it on update. "
            + "Persist it with @PersistJpa, @PersistJdbc or @PersistR2dbc, which lock optimistically, or set "
            + "versioned = false.";
    }

    private static String elementCollectionMessage(final EntityMetadata metadata, final PropertyDescriptor property) {

        return messagePrefix(metadata)
            + " declares the relationship '"
            + property.fieldName()
            + "', which the jOOQ output adapter does not map. Model it with @PersistJpa, or remove it from the "
            + "jOOQ-persisted entity.";
    }
}
