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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Rejects {@code @OwnedThrough} declarations that name no owned parent, and
 * relationships that would reach an entity owned through a parent unnarrowed.
 *
 * <p>
 * A child inherits the ownership of the parent its to-one relationship points
 * at, so the declaration only means something when that relationship exists,
 * holds the child's foreign key, and leads to an entity that declares
 * {@code @OwnedBy} itself. Anything else would compile and then leave the child
 * either unowned or owned by a column that does not exist, which is a silent
 * disclosure rather than a refusal. Ownership does not chain: a parent that is
 * itself owned through another entity is refused, because every store narrows a
 * child by the parent's own owner columns.
 * </p>
 *
 * <p>
 * A link surface that targets an entity owned through a parent is refused
 * too: linking changes the target's rows, and there is no owner column on them
 * to narrow the link by.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = OwnedThroughPrecondition.check(metadata, type, source, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipStorePrecondition
 * @since  0.9.0
 */
final class OwnedThroughPrecondition {

    private OwnedThroughPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies the entity's {@code @OwnedThrough} declaration, and that no link
     * of the entity targets an entity owned through a parent.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  source      the annotated type.
     * @param  environment the environment diagnostics are reported through.
     * @param  bulk        the entity's bulk configuration.
     * @return             {@code true} when the declaration is sound.
     */
    static boolean check(
        final EntityMetadata metadata, final SourceElement origin, final SourceType source,
        final SourceEnvironment environment, final BulkConfig bulk) {

        boolean sound = linksTargetNoDerivedEntity(metadata, origin, environment);

        if (!metadata.ownership().derived()) {

            return sound;
        }
        sound &= declaresOneOwnership(metadata, source, origin, environment);
        sound &= reachesAnOwnedParent(metadata, origin, environment);
        sound &= declaresNoFilteredRewrite(metadata, origin, environment, bulk);

        return sound;
    }

    private static boolean declaresOneOwnership(
        final EntityMetadata metadata, final SourceType source, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!SourceOwnershipConfigReader.declaresBoth(source)) {

            return true;
        }
        final String message = "@OwnedBy and @OwnedThrough both declare whose rows "
            + metadata.entitySimpleName()
            + " holds. Declare @OwnedBy when the entity has an owner of its own, or @OwnedThrough when it "
            + "belongs to an owned parent.";
        environment.error(message, origin);
        return false;
    }

    // A filtered replacement or patch writes one template over every matching row, and the template names the
    // parent: the rows would all move to whichever parent it names, which no per-row check can stop.
    private static boolean declaresNoFilteredRewrite(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment,
        final BulkConfig bulk) {

        final boolean rewrites = bulk.operations().contains(BulkOperation.UPDATE_FILTERED)
            || bulk.operations().contains(BulkOperation.PATCH_FILTERED);

        if (!rewrites) {

            return true;
        }
        final String message = "@Bulk on "
            + metadata.entitySimpleName()
            + " declares a filtered update or patch, which writes one template over every matching row and so could "
            + "move them all to the parent the template names. An entity owned through a parent supports the "
            + "bulk operations that address rows by identifier (SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID) and "
            + "DELETE_FILTERED, which check each row's parent.";
        environment.error(message, origin);
        return false;
    }

    private static boolean reachesAnOwnedParent(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final String problem = parentProblem(metadata);

        if (problem.isEmpty()) {

            return true;
        }
        environment.error(problem, origin);
        return false;
    }

    // The diagnostic for a declaration that does not lead to a directly owned parent, empty when it does.
    private static String parentProblem(final EntityMetadata metadata) {

        final String through = metadata.ownership().through();
        final Optional<PropertyDescriptor> reference = metadata.ownerParentReference();
        final String prefix = "@OwnedThrough(\"" + through + "\") on " + metadata.entitySimpleName();

        if (reference.isEmpty()) {

            return prefix
                + " must name a relationship property of "
                + metadata.entitySimpleName()
                + ": the parent it inherits its owner from.";
        }
        final RelationshipDescriptor relationship = reference.get().relationship();

        if (relationship == null || !relationship.isToOne() || !relationship.mappedBy().isEmpty()) {

            return prefix
                + " must name a to-one relationship that holds the foreign key "
                + "(@Relationship(type = MANY_TO_ONE)): the child belongs to exactly one parent.";
        }
        return targetProblem(prefix, relationship.targetAccess());
    }

    private static String targetProblem(final String prefix, final TargetAccess parent) {

        if (parent.ownedThroughParent()) {

            return prefix
                + " leads to "
                + parent.entityName()
                + ", which is itself owned through a parent. Ownership is inherited from a directly owned "
                + "parent only: declare @OwnedThrough on the child against the entity that declares @OwnedBy.";
        }

        if (!parent.owned()) {

            return prefix
                + " leads to an entity that declares no @OwnedBy, so there is no ownership "
                + "to inherit. Declare @OwnedBy on the parent.";
        }
        return "";
    }

    private static boolean linksTargetNoDerivedEntity(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (property.isRelationship()
                && relationship != null
                && relationship.link()
                && relationship.targetAccess().ownedThroughParent()) {

                final String message = "'"
                    + property.fieldName()
                    + "' links "
                    + metadata.entitySimpleName()
                    + " to "
                    + relationship.targetAccess().entityName()
                    + ", which is owned through a parent and has no owner column of its own to narrow a link by. "
                    + "Declare the association on the parent side as a to-one relationship instead.";
                environment.error(message, origin);
                return false;
            }
        }
        return true;
    }
}
