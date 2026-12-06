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

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.ChildLinks;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalLinks;

/**
 * Rewrites the collection relationships a Spring Data JDBC aggregate does not own: a many-to-many join table and a
 * one-to-many collection stored by the child's foreign key.
 *
 * <p>
 * Spring Data JDBC writes only the aggregate's own rows, so a membership the caller supplied (a created or replaced
 * owner, or a patched {@code patchable} collection) is written here, by the generated adapter, in the transaction of
 * the write that carries it. The supplied collection is the owner's whole desired set of ids: a many-to-many's links
 * are deleted and inserted again, a one-to-many's other children are detached and the given ones attached. Callers
 * pass only ids the caller may reach: the adapter refuses a member outside the caller's tenant before calling.
 * </p>
 *
 * {@snippet :
 *
 * JdbcRelationRows rows = new JdbcRelationRows(jdbcOperations);
 *
 * rows.replaceLinks(new RelationalLinks("track_tag", "track_id", "tag_id"), trackId, tagIds);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalLinks
 * @see    ChildLinks
 * @since  0.9.0
 */
public final class JdbcRelationRows {

    /** The named-parameter operations the statements run through. */
    private final NamedParameterJdbcOperations jdbc;

    /**
     * Creates the writer over the named-parameter operations.
     *
     * @param jdbcOperations the operations the statements run through.
     */
    public JdbcRelationRows(final NamedParameterJdbcOperations jdbcOperations) {

        this.jdbc = Objects.requireNonNull(jdbcOperations, "jdbcOperations");
    }

    /**
     * Replaces the owner's whole membership of a join table.
     *
     * @param links     the join table.
     * @param ownerId   the owning row's id.
     * @param targetIds the ids of the related rows the owner must be linked to; empty clears the membership.
     */
    public void replaceLinks(final RelationalLinks links, final Object ownerId, final Collection<?> targetIds) {

        jdbc.update(links.deleteSql(), Map.of(RelationalLinks.OWNER_PARAM, ownerId));
        final Set<Object> distinct = new LinkedHashSet<>(targetIds);

        if (distinct.isEmpty()) {

            return;
        }
        final List<SqlParameterSource> batch = new ArrayList<>(distinct.size());

        for (final Object target: distinct) {

            batch.add(new MapSqlParameterSource().addValue(RelationalLinks.OWNER_PARAM, ownerId)
                .addValue(RelationalLinks.TARGET_PARAM, target));
        }
        jdbc.batchUpdate(links.insertSql(), batch.toArray(SqlParameterSource[]::new));
    }

    /**
     * Makes the given rows the whole set of the owner's children.
     *
     * @param children the child table.
     * @param ownerId  the owning row's id.
     * @param childIds the ids of the children the owner must have; empty detaches every child.
     */
    public void replaceChildren(final ChildLinks children, final Object ownerId, final Collection<?> childIds) {

        final Set<Object> distinct = new LinkedHashSet<>(childIds);

        if (distinct.isEmpty()) {

            jdbc.update(children.detachAllSql(), Map.of(ChildLinks.OWNER_PARAM, ownerId));
            return;
        }
        final Map<String, Object> parameters
            = Map.of(ChildLinks.OWNER_PARAM, ownerId, ChildLinks.TARGETS_PARAM, List.copyOf(distinct));
        jdbc.update(children.detachOthersSql(), parameters);
        jdbc.update(children.attachSql(), parameters);
    }
}
