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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourcePersistenceConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SecondaryTableConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.validate.RelationshipValidator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Every check an entity declaration passes before code is generated from it, whichever front end read it.
 *
 * <p>
 * This is the one registry: {@link EntityChecks#passed} runs each constant whose {@link CheckScope} the front end
 * generates code for, and a check is added here, never at a front end, so no front end can miss it. A check that
 * reports only a note returns {@code true}; one that reports an error either returns {@code false} or, where its
 * validator returns nothing, fails the compilation through that error.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = EntityCheck.STACK_PRECONDITIONS.holds(entity, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum EntityCheck {

    /** An unknown {@code @Queryable(pagination = ...)} mode. */
    QUERYABLE_PAGINATION(CheckScope.DECLARATION, EntityCheck::paginationKnown),

    /**
     * A {@code @Persistence} configuration that contradicts the entity's flags or tables, or a unique constraint or
     * index no single table can hold.
     */
    PERSISTENCE_CONFIG(CheckScope.DECLARATION, EntityCheck::persistenceConsistent),

    /** Write operations requested on an entity mapped read-only. */
    IMMUTABLE_WRITES(CheckScope.DECLARATION, EntityCheck::immutableWritesNoted),

    /** Relationship features declared where they generate nothing. */
    RELATIONSHIP_DECLARATIONS(CheckScope.DECLARATION, EntityCheck::relationshipsNoted),

    /** {@code @GenerateDto} naming both the combined and the split mapper. */
    DTO_MAPPER_CONFLICT(CheckScope.DECLARATION, EntityCheck::mappersNoted),

    /** A cache that would serve one principal's, owner's or tenant's rows to another. */
    CACHE_PRINCIPAL_LEAK(CheckScope.DECLARATION, EntityCheck::cacheConfined),

    /** An indexed PATCH on a list that keeps no order. */
    PATCH_ORDER_COLUMN(CheckScope.DECLARATION, EntityCheck::patchOrderNoted),

    /** A tenant scope, reactive capability or soft delete the resolved store does not honour. */
    HONOURED_CAPABILITIES(CheckScope.STORE, EntityCheck::capabilitiesHonoured),

    /** An {@code @OwnedBy} or {@code @OwnedThrough} that did not reach the resolved entity. */
    DECLARED_OWNERSHIP(CheckScope.STORE, EntityCheck::ownershipResolved),

    /** A business key on a store that generates no lookup for it. */
    BUSINESS_KEY_LOOKUP(CheckScope.STORE, EntityCheck::businessKeyServed),

    /** {@code @PersistOnly} on an entity that also names a transport. */
    PERSIST_ONLY(CheckScope.STORE, EntityCheck::persistOnlyConsistent),

    /**
     * Every declaration the generated server stack would accept and not honour: the transports, the output
     * adapters, the row-ownership store shapes, the restricted fields a transport would disclose, the bulk and
     * reactive surfaces.
     */
    STACK_PRECONDITIONS(CheckScope.STACK, EntityCheck::stackHonours);

    /** What the check judges. */
    private final CheckScope judged;

    /** The check itself. */
    private final Rule rule;

    EntityCheck(final CheckScope judged, final Rule rule) {

        this.judged = judged;
        this.rule = rule;
    }

    /**
     * Returns what this check judges, which decides the front ends that run it.
     *
     * {@snippet :
     *
     * CheckScope scope = EntityCheck.PERSIST_ONLY.scope(); // STORE
     * }
     *
     * @return the scope.
     */
    public CheckScope scope() {

        return judged;
    }

    /**
     * Runs this check on one entity, reporting every violation through the environment.
     *
     * {@snippet :
     *
     * boolean ok = EntityCheck.PERSIST_ONLY.holds(entity, environment);
     * }
     *
     * @param  entity      the entity, as its front end resolved it.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} when the check refused the declaration.
     */
    public boolean holds(final CheckedEntity entity, final SourceEnvironment environment) {

        return rule.holds(entity, environment);
    }

    private static boolean paginationKnown(final CheckedEntity entity, final SourceEnvironment environment) {

        return QueryablePaginationPrecondition.check(entity.source(), environment);
    }

    private static boolean persistenceConsistent(final CheckedEntity entity, final SourceEnvironment environment) {

        final EntityMetadata metadata = entity.metadata();
        SourcePersistenceConfigReader.validate(metadata.persistenceConfig(), metadata.persistence().flags(),
            entity.source(), environment);
        final List<String> unplaceable = SecondaryTableConstraints.unplaceable(metadata);
        unplaceable.forEach(refusal -> environment.error(refusal, entity.source()));
        return unplaceable.isEmpty();
    }

    private static boolean immutableWritesNoted(final CheckedEntity entity, final SourceEnvironment environment) {

        ImmutableWritesNote.report(entity.source(), entity.metadata().persistenceConfig(), environment);
        return true;
    }

    private static boolean relationshipsNoted(final CheckedEntity entity, final SourceEnvironment environment) {

        RelationshipValidator.validate(entity.declaredProperties(), entity.source(), environment);
        return true;
    }

    private static boolean mappersNoted(final CheckedEntity entity, final SourceEnvironment environment) {

        DtoConfigValidator.warnIfMapperAttributesConflict(entity.metadata().dtoContext().dtoConfig(), entity.source(),
            environment);
        return true;
    }

    private static boolean cacheConfined(final CheckedEntity entity, final SourceEnvironment environment) {

        CachePrincipalLeakValidator.validateEntity(entity.metadata(), entity.source(), environment);
        return true;
    }

    private static boolean patchOrderNoted(final CheckedEntity entity, final SourceEnvironment environment) {

        PatchOrderColumnValidator.validate(entity.metadata().patch(), entity.metadata().properties(), entity.source(),
            environment);
        return true;
    }

    private static boolean capabilitiesHonoured(final CheckedEntity entity, final SourceEnvironment environment) {

        return HonouredCapabilityPreconditions.met(entity.metadata(), entity.source(), environment);
    }

    private static boolean ownershipResolved(final CheckedEntity entity, final SourceEnvironment environment) {

        return DeclaredOwnershipPrecondition.check(entity.frontEnd(), entity.metadata(), entity.source(), environment);
    }

    private static boolean businessKeyServed(final CheckedEntity entity, final SourceEnvironment environment) {

        return BusinessKeyLookupPrecondition.check(entity.declaredBusinessKey(), entity.metadata().adapterPlan(),
            entity.source(), environment);
    }

    private static boolean persistOnlyConsistent(final CheckedEntity entity, final SourceEnvironment environment) {

        return PersistOnlyPrecondition.check(entity.source(), entity.metadata().adapterPlan(), environment);
    }

    private static boolean stackHonours(final CheckedEntity entity, final SourceEnvironment environment) {

        return StackPreconditions.met(entity.metadata(), entity.surfaces(), entity.source(), environment);
    }

    /** One check over a checked entity. */
    @FunctionalInterface
    private interface Rule {

        /**
         * Runs the check.
         *
         * @param  entity      the entity, as its front end resolved it.
         * @param  environment the environment diagnostics are reported through.
         * @return             {@code false} when the check refused the declaration.
         */
        boolean holds(CheckedEntity entity, SourceEnvironment environment);
    }
}
