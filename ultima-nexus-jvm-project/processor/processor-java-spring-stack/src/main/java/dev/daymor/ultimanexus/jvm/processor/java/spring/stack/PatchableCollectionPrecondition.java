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

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses a {@code @Relationship(patchable = true)} collection the generated patch could not apply, or the store would
 * damage.
 *
 * <p>
 * Two declarations are refused, each with the reason:
 * </p>
 * <ul>
 * <li>a one-to-many collection of a Spring Data JDBC entity. Spring Data JDBC owns the children of a one-to-many: they
 * are part of the owner's aggregate, written with it and deleted with it. A wholesale replacement from ids names
 * children by identifier alone, so applying it would store each child as an empty stub and silently erase its data,
 * and children left out would be deleted rather than detached. The aggregate's children are patched through their own
 * endpoints instead; a many-to-many collection, which is a set of links between two aggregates, is patchable on every
 * store;</li>
 * <li>a collection whose members the patched model cannot hold as an id-only stub. A patch rebuilds each member from
 * its id through the related type's builder, which the entity and a generated model have and an author's own source
 * type does not. When the entity is not the domain model, the related type must therefore generate a model of its own
 * (or the entity must be its own model). When the application's domain type is the generated entity, as with a DTO
 * split that keeps the entity as the domain, the members are the related generated entity and the check passes.</li>
 * </ul>
 *
 * {@snippet :
 *
 * boolean ok = PatchableCollectionPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PatchableCollectionPrecondition {

    private PatchableCollectionPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that every patchable collection of the entity can be applied and stored.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source entity declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every patchable collection is sound; {@code false} otherwise.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        boolean sound = true;

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!isPatchableCollection(property)) {

                continue;
            }

            if (metadata.adapterPlan().hasJdbcOutput()
                && property.relationship().type() == RelationshipDescriptor.Type.ONE_TO_MANY) {

                environment.error(aggregateChildrenMessage(metadata, property), type);
                sound = false;
            } else if (!rebuildsMembers(metadata, property)) {

                environment.error(unbuildableMembersMessage(metadata, property), type);
                sound = false;
            }
        }
        return sound;
    }

    private static boolean isPatchableCollection(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().isCollection()
            && property.relationship().patchable();
    }

    // The applier patches the domain type the application binds. When that is the generated entity (a DTO split that
    // keeps the entity as the domain, or an entity carried end to end) the members are the related generated entity,
    // which has a builder or, on JPA, a managed row; a distinct domain model holds the related generated model, which
    // has one, or the author's source type, which has none.
    private static boolean rebuildsMembers(final EntityMetadata metadata, final PropertyDescriptor property) {

        return DomainTypes.domainOf(metadata).equals(metadata.entityTypeName())
            || DomainReferences.heldAsRelatedModel(property);
    }

    private static String aggregateChildrenMessage(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.entitySimpleName()
            + '.'
            + property.fieldName()
            + " is a one-to-many collection of a Spring Data JDBC entity, whose children belong to the owner's "
            + "aggregate: replacing them from ids would store each one as an empty stub and delete the ones left out. "
            + "Remove patchable = true and patch the children through their own endpoints, or make the collection a "
            + "many-to-many, whose links are replaceable on every store.";
    }

    private static String unbuildableMembersMessage(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.entitySimpleName()
            + '.'
            + property.fieldName()
            + " is patchable, but a patch rebuilds each member from its id through the builder of "
            + property.relationship().targetSourceType().simpleName()
            + ", which only a generated entity or model has, and the patched model holds "
            + property.relationship().targetSourceType().simpleName()
            + " as the type you declared. Give "
            + property.relationship().targetSourceType().simpleName()
            + " a generated model (@GenerateDto), use @GenerateDto(mode = NONE) on "
            + metadata.entitySimpleName()
            + ", or remove patchable = true.";
    }
}
