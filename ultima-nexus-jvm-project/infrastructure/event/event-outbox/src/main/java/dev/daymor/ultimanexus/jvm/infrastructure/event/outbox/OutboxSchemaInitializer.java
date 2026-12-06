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

package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Provisions the {@code un_event_outbox} table the transactional-outbox
 * backend writes to.
 *
 * <p>
 * The outbox is an opt-in event backend, so its table exists only when that
 * backend is active — a broker-backed application never writes to it and needs
 * no such table. This initializer belongs to the outbox backend's wiring: it is
 * registered only alongside {@link EventOutboxPublisher}, so the table is
 * created exactly when the outbox is selected and never otherwise. The DDL is
 * idempotent ({@code CREATE TABLE IF NOT EXISTS}), so it composes with an
 * application that already provisions the table through its own migrations —
 * the create is skipped when the table is present. The class is annotated
 * {@link DependsOnDatabaseInitialization}, so it runs only once the migration
 * tool has finished, whichever configuration registers it.
 * </p>
 *
 * {@snippet :
 * OutboxSchemaInitializer initializer = new OutboxSchemaInitializer(new JdbcTemplate(dataSource));
 * initializer.afterPropertiesSet();
 * }
 *
 * @author Malcolm Rozé
 * @see    EventOutboxPublisher
 * @since  0.9.0
 */
@DependsOnDatabaseInitialization
public final class OutboxSchemaInitializer implements InitializingBean {

    /** The JDBC operations template the DDL is run through. */
    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates an initializer running its DDL through the given template.
     *
     * @param outboxJdbcTemplate the template over the application's data source,
     *                           never {@code null}.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The JdbcTemplate is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public OutboxSchemaInitializer(final JdbcTemplate outboxJdbcTemplate) {

        this.jdbcTemplate = outboxJdbcTemplate;
    }

    @Override
    public void afterPropertiesSet() {

        jdbcTemplate.execute(OutboxSchema.createTableSql());
    }
}
