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

import java.util.List;
import java.util.Map;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;

import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;

/**
 * Builds the lookups a {@link JooqQueryExecutor} resolves a filter that reaches through a relationship with.
 *
 * <p>
 * The related rows come from the related entity's own output port, so its confinement applies. The owners reaching
 * them are one jOOQ statement: the join table's owner column, or the related rows' own foreign key. Table and column
 * names are the literals the generator wrote from the mapping and are quoted by jOOQ; every identifier is bound as a
 * value, and the statement stops at the limit the resolver asks with.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipFilters.Lookups lookups
 *     = JooqRelationshipLookups.of(dsl, Map.of("tags", PortRelatedRows.of(tagPorts::getObject)));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor
 * @since  0.9.0
 */
public final class JooqRelationshipLookups {

    /** The identifier column every table carries. */
    private static final String ID_COLUMN = "id";

    private JooqRelationshipLookups() {

        // Not instantiable
    }

    /**
     * Returns the lookups of a relationship set.
     *
     * @param  dsl     the context the owner statements run through.
     * @param  related the related rows of each relationship, by the relationship's name.
     * @return         the lookups.
     */
    public static RelationshipFilters.Lookups of(
        final DSLContext dsl, final Map<String, RelationshipFilters.RelatedRows> related) {

        return RelationshipFilters.Lookups.of(related,
            (relationship, relatedIds, limit) -> owners(dsl, relationship, relatedIds, limit));
    }

    private static List<?> owners(
        final DSLContext dsl, final RelationshipFilters.Relationship relationship, final List<?> relatedIds,
        final int limit) {

        final Field<Object> owner = DSL.field(DSL.name(relationship.ownerColumn()));
        final Field<Object> matched;

        if (relationship.kind() == RelationshipFilters.Kind.JOIN_TABLE) {

            matched = DSL.field(DSL.name(relationship.targetColumn()));
        } else {

            matched = DSL.field(DSL.name(ID_COLUMN));
        }
        return dsl.selectDistinct(owner)
            .from(DSL.table(DSL.name(relationship.table())))
            .where(matched.in(relatedIds.stream().map(DSL::val).toList()), owner.isNotNull())
            .limit(limit)
            .fetch(owner);
    }
}
