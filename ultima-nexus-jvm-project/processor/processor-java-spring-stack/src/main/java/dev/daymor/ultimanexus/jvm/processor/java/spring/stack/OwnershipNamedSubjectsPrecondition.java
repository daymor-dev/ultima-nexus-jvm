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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Checks the members of {@code @OwnedBy} that name a subject other than the owner: {@code alsoReadableBy} and
 * {@code readableVia}.
 *
 * <p>
 * Both are resolved before a query runs: the grants to the identifiers they open, once per request, and the second
 * subject to a column compared beside the owner. Every relational store (R2DBC, JPA, JDBC and jOOQ) does both; an
 * entity persisted any other way is refused rather than generating a predicate that silently ignores them.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = OwnershipNamedSubjectsPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnershipNamedSubjectsPrecondition {

    /** The opening of every message about the second-subject member. */
    private static final String ALSO_READABLE_BY = "@OwnedBy(alsoReadableBy = \"";

    private OwnershipNamedSubjectsPrecondition() {

        // Not instantiable
    }

    // The grants and the second subject reach the predicate of the relational adapters only: on any other store the
    // generated predicate would silently ignore them and hide rows the application declared readable, so the
    // declaration is refused instead.
    static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final OwnershipConfig ownership = metadata.ownership();

        if (!ownership.twoParty() && !ownership.grantsReads()) {

            return true;
        }

        if (!metadata.adapterPlan().hasR2dbcOutput()
            && !metadata.adapterPlan().hasJpaOutput()
            && !metadata.adapterPlan().hasJdbcOutput()
            && !metadata.adapterPlan().hasJooqOutput()) {

            return refuse("@OwnedBy(alsoReadableBy / readableVia) on "
                + metadata.entitySimpleName()
                + " is generated for the relational stores only (@PersistR2dbc, @PersistJpa, @PersistJdbc, "
                + "@PersistJooq): any other adapter would ignore the named subjects and answer 'not found' to the "
                + "very subject the declaration admits.", origin, environment);
        }
        boolean supported = true;

        if (ownership.twoParty()) {

            supported = secondSubjectIsOwnerLike(metadata, origin, environment);
        }

        if (ownership.grantsReads()) {

            supported &= ReadGrantResolver.resolve(metadata, origin, environment).isPresent();
        }
        return supported;
    }

    private static boolean secondSubjectIsOwnerLike(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final OwnershipConfig ownership = metadata.ownership();
        final String second = ownership.alsoReadableBy();
        final String declaration = ALSO_READABLE_BY + second + "\") ";
        final boolean declared
            = metadata.properties().stream().anyMatch(property -> property.fieldName().equals(second));
        final boolean sameKind
            = OwnershipConfig.ownerIsRelationship(metadata.properties(), second) == metadata.ownerIsRelationship();
        final String problem;

        if (declared && sameKind && !second.equals(ownership.ownerProperty())) {

            problem = "";
        } else if (declared && sameKind) {

            problem = declaration + "names the owner property itself; the second subject must be another property.";
        } else if (declared) {

            problem = declaration
                + "must be the same kind of property as the owner '"
                + ownership.ownerProperty()
                + "' (both scalars or both to-one relationships): the authenticated subject is compared against both.";
        } else {

            problem = declaration
                + "must name a property declared on "
                + metadata.entitySimpleName()
                + " itself: the second subject is a column of the entity's own table.";
        }

        return problem.isEmpty() || refuse(problem, origin, environment);
    }

    private static
        boolean refuse(final String message, final SourceElement origin, final SourceEnvironment environment) {

        environment.error(message, origin);
        return false;
    }
}
