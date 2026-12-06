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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationshipSql;

/**
 * Builds the lookups a {@link JdbcQueryExecutor} resolves a filter that reaches through a relationship with.
 *
 * <p>
 * The related rows come from the related entity's own output port, so its confinement applies. The owners reaching
 * them are read with one statement from {@link RelationshipSql}: the join table, or the related rows' own foreign
 * key. Both are bounded by the limit the resolver asks with.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipFilters.Lookups lookups
 *     = JdbcRelationshipLookups.of(jdbc, Map.of("tags", PortRelatedRows.of(tagPorts::getObject)));
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.infrastructure.jdbc.JdbcAggregateExecutor#resolving
 * @since  0.9.0
 */
public final class JdbcRelationshipLookups {

    private JdbcRelationshipLookups() {

        // Not instantiable
    }

    /**
     * Returns the lookups of a relationship set.
     *
     * @param  jdbc    the named-parameter operations the owner statements run through.
     * @param  related the related rows of each relationship, by the relationship's name.
     * @return         the lookups.
     */
    public static RelationshipFilters.Lookups of(
        final NamedParameterJdbcOperations jdbc, final Map<String, RelationshipFilters.RelatedRows> related) {

        return RelationshipFilters.Lookups.of(related,
            (relationship, relatedIds, limit) -> owners(jdbc, relationship, relatedIds, limit));
    }

    private static List<?> owners(
        final NamedParameterJdbcOperations jdbc, final RelationshipFilters.Relationship relationship,
        final List<?> relatedIds, final int limit) {

        return jdbc.queryForList(RelationshipSql.ownerIds(relationship),
            Map.of(RelationshipSql.IDS_PARAM, relatedIds, RelationshipSql.LIMIT_PARAM, limit), Object.class);
    }
}
