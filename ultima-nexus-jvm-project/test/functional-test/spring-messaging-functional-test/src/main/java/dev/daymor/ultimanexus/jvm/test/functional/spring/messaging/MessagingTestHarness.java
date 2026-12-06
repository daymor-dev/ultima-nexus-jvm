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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.util.List;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The template hooks a message-driven functional test supplies, and the shared
 * mechanics the messaging suites drive through them.
 *
 * <p>
 * A message-driven entity publishes no HTTP controller, so its functional test
 * cannot speak to a {@code RestTestClient}. It sends each command through the
 * {@link MessagingCommandHarness} hooks and asserts the write against the real
 * table. This interface is the messaging peer of the HTTP {@code FTTestBase}:
 * the generator implements its accessors, and the write / patch / restore suites
 * extend it for their {@code @Test} methods.
 * </p>
 *
 * {@snippet :
 * class DispatchMessagingFT implements FTMessagingWriteTest {
 *
 *     @Autowired
 *     private InputDestination input;
 *
 *     @Autowired
 *     private BaseSerializer<String> serializer;
 *
 *     @Autowired
 *     private DataSource dataSource;
 *
 *     @Override
 *     public InputDestination getInput() {
 *
 *         return input;
 *     }
 *
 *     @Override
 *     public BaseSerializer<String> getMessageSerializer() {
 *
 *         return serializer;
 *     }
 *
 *     @Override
 *     public DataSource getDataSource() {
 *
 *         return dataSource;
 *     }
 *
 *     @Override
 *     public String getEntityType() {
 *
 *         return "DispatchEntity";
 *     }
 *
 *     @Override
 *     public String getConsumerPrefix() {
 *
 *         return "dispatch";
 *     }
 *
 *     @Override
 *     public String getTableName() {
 *
 *         return "dispatch";
 *     }
 *
 *     @Override
 *     public String getSavePayload() {
 *
 *         return "{\"reference\":\"D-1\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingCommandHarness
 * @since  0.9.0
 */
public interface MessagingTestHarness extends MessagingCommandHarness {

    /** SQL prefix selecting the id column from the entity's table. */
    String SELECT_ID_FROM = "SELECT id FROM ";

    /** The head of every row-count query the suites assert with. */
    String COUNT_FROM = "SELECT count(*) FROM ";

    /**
     * Returns the data source the persisted write is asserted against.
     *
     * @return the application data source
     */
    DataSource getDataSource();

    /**
     * Returns the snake-case table the entity persists to, asserted against
     * directly because a message-driven entity exposes no read endpoint.
     *
     * @return the entity's table name
     */
    String getTableName();

    /**
     * Returns the column the entity's rows record their tenant in, or
     * {@code null} when the rows carry none (no tenant scope, or a tenant held
     * by schema rather than by column).
     *
     * @return the tenant column, or {@code null} for none
     */
    default @Nullable String getTenantColumn() {

        return null;
    }

    /**
     * Counts the rows of the entity's table recorded under {@code tenant} in
     * {@code tenantColumn}.
     *
     * @param  tenantColumn the column holding the tenant
     * @param  tenant       the tenant to count
     * @return              the number of the tenant's rows
     */
    default long rowCountOfTenant(final String tenantColumn, final String tenant) {

        final Long count = jdbc().queryForObject(COUNT_FROM + getTableName() + " WHERE " + tenantColumn + " = ?",
            Long.class, tenant);

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Empties the entity's table before each test so one command's rows do not
     * leak into the next assertion. A message-driven entity has no HTTP surface
     * to clean through, so the table is truncated directly.
     */
    @BeforeEach
    default void clearTable() {

        jdbc().execute("TRUNCATE TABLE " + getTableName() + " CASCADE");
    }

    /**
     * Counts every row in the entity's table.
     *
     * @return the current row count
     */
    default long rowCount() {

        final Long count = jdbc().queryForObject(COUNT_FROM + getTableName(), Long.class);

        if (count == null) {

            return 0L;
        }
        return count;
    }

    /**
     * Returns the id of the single seeded row, or {@code null} when the table is empty.
     *
     * @return the persisted row's id as text, or {@code null}
     */
    default String firstId() {

        return jdbc().query(SELECT_ID_FROM + getTableName() + " LIMIT 1", resultSet -> {

            if (resultSet.next()) {

                return resultSet.getString(1);
            }
            return null;
        });
    }

    /**
     * Returns every row id in the entity's table as text — the ids a bulk
     * delete-by-id command targets after a bulk save.
     *
     * @return the persisted rows' ids as text
     */
    default List<String> allIds() {

        return jdbc().query(SELECT_ID_FROM + getTableName(), (resultSet, rowNum) -> resultSet.getString(1));
    }

    /**
     * Returns the rows a default read would still see after a delete.
     *
     * <p>
     * A hard delete removes the row, so the default counts every row. A
     * soft-deletable entity keeps the row with its delete marker set, so the
     * restore suite overrides this to count only the visible ones.
     * </p>
     *
     * @return the count of rows still visible to a default read
     */
    default long remainingRowCount() {

        return rowCount();
    }

    /**
     * Returns a {@link JdbcTemplate} over the application data source.
     *
     * @return a template for the assertion queries
     */
    default JdbcTemplate jdbc() {

        return new JdbcTemplate(getDataSource());
    }
}
