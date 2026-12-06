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

import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Locks one stored row, by id, only while it matches a condition — the database deciding in the locking read
 * ({@code SELECT … FOR UPDATE}) rather than code checking a row it read earlier.
 *
 * <p>
 * The lock is held until the caller's transaction ends, so a second caller racing for the same row waits on
 * it and then has its condition evaluated against the row as the first left it. Shared by the compare-and-set
 * write and the owned-row writes, which differ only in the condition they lock under.
 * </p>
 *
 * {@snippet :
 *
 * boolean locked = JdbcRowLock.lock(jdbc, mapped, id, null, condition);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdbcRowLock {

    /** The id parameter's name. */
    private static final String ID_PARAM = "lockedId";

    /** The version parameter's name. */
    private static final String VERSION_PARAM = "lockedVersion";

    /** A named-parameter comparison's middle. */
    private static final String EQUALS_PARAMETER = " = :";

    /** The conjunction between predicates. */
    private static final String AND = " AND ";

    /** The locking read's usual length. */
    private static final int SQL_INITIAL_CAPACITY = 128;

    private JdbcRowLock() {

        // Not instantiable
    }

    /**
     * Locks the row with the given id when it matches the condition and, when given, the version.
     *
     * @param  jdbc      the named-parameter JDBC entry point.
     * @param  mapped    the mapped entity whose table holds the row.
     * @param  id        the row's id.
     * @param  version   the version the row must carry, or {@code null} to accept any.
     * @param  condition the condition the row must match; an empty clause matches every row.
     * @return           whether a row was locked.
     */
    static boolean lock(
        final NamedParameterJdbcOperations jdbc, final RelationalPersistentEntity<?> mapped, final Object id,
        final @Nullable Object version, final JdbcFilterSql condition) {

        final Map<String, @Nullable Object> parameters = new LinkedHashMap<>(condition.parameters());
        final String idColumn = column(mapped.getRequiredIdProperty());
        final StringBuilder sql = new StringBuilder(SQL_INITIAL_CAPACITY).append("SELECT ")
            .append(idColumn)
            .append(" FROM ")
            .append(SqlIdentifiers.quoted(mapped.getTableName().getReference()))
            .append(" WHERE ")
            .append(idColumn)
            .append(EQUALS_PARAMETER)
            .append(ID_PARAM);
        parameters.put(ID_PARAM, id);
        final RelationalPersistentProperty versionProperty = mapped.getVersionProperty();

        if (versionProperty != null && version != null) {

            sql.append(AND).append(column(versionProperty)).append(EQUALS_PARAMETER).append(VERSION_PARAM);
            parameters.put(VERSION_PARAM, version);
        }

        if (!condition.whereClause().isEmpty()) {

            sql.append(AND).append('(').append(condition.whereClause()).append(')');
        }
        sql.append(" FOR UPDATE");

        return !jdbc.queryForList(sql.toString(), parameters, Object.class).isEmpty();
    }

    private static String column(final RelationalPersistentProperty property) {

        return SqlIdentifiers.quoted(property.getColumnName().getReference());
    }
}
