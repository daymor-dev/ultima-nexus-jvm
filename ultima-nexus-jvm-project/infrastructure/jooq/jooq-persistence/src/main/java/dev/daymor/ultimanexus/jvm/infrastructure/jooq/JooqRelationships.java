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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import org.jooq.Condition;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;

/**
 * The relationships a jOOQ entity's filter paths may start at, with the lookups that resolve them.
 *
 * <p>
 * A {@link JooqQueryExecutor} turns every filter request into a condition through this: a criterion such as
 * {@code album.title} is first replaced, through the registered relationships, by one on the table's own foreign key
 * or identifier — the related rows come from the related entity's own output port, so its tenant, owner and
 * soft-delete restriction apply — and {@link JooqConditionFactory} then renders what every row holds. Without any
 * registered relationship a request is rendered as it is.
 * </p>
 *
 * {@snippet :
 *
 * JooqRelationships relationships = JooqRelationships.of(RelationshipFilters.builder().toOne("album").build(),
 *     JooqRelationshipLookups.of(dsl, Map.of("album", albums)));
 *
 * JooqQueryExecutor<TrackEntity> tracks
 *     = new JooqQueryExecutor<>(dsl, TRACK, TrackEntity.class).resolving(relationships);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor#resolving
 * @since  0.9.0
 */
public final class JooqRelationships {

    /** The relationships registered, none for an entity that reaches through none. */
    private static final JooqRelationships UNRESOLVING
        = new JooqRelationships(RelationshipFilters.builder().build(), RelationshipFilters.Lookups.NONE);

    /** The relationships a filter path may start at. */
    private final RelationshipFilters registered;

    /** The related rows and owners the relationships are resolved with. */
    private final RelationshipFilters.Lookups lookups;

    private JooqRelationships(final RelationshipFilters relationships, final RelationshipFilters.Lookups related) {

        this.registered = relationships;
        this.lookups = related;
    }

    /**
     * Returns the relationships and the lookups that resolve them.
     *
     * @param  relationships the relationships a filter path may start at.
     * @param  related       the related rows and owners they are resolved with.
     * @return               the resolution.
     */
    public static
        JooqRelationships of(final RelationshipFilters relationships, final RelationshipFilters.Lookups related) {

        return new JooqRelationships(relationships, related);
    }

    static JooqRelationships none() {

        return UNRESOLVING;
    }

    Condition condition(final Table<? extends Record> table, final FilterRequest filter) {

        return JooqConditionFactory.toCondition(table, registered.resolve(filter, lookups));
    }

    Condition condition(final Table<? extends Record> table, final FilterRequest filter, final Condition restriction) {

        return DSL.and(condition(table, filter), restriction);
    }

    static @Nullable String fullTextTerm(final FilterRequest filter) {

        return JooqConditionFactory.fullTextTerm(filter);
    }
}
