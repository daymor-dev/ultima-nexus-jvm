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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.time.Duration;
import java.util.UUID;

import org.h2.Driver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.JdbcIdempotencyStore;

/** Runs the claim contract against the database store, on an in-memory H2 database of its own per store. */
class JdbcIdempotencyStoreClaimIT extends AbstractIdempotencyStoreClaimTest {

    /** DDL provisioning the framework's idempotency table. */
    private static final String CREATE_TABLE = "CREATE TABLE un_idempotency_keys ("
        + "idempotency_key VARCHAR(255) PRIMARY KEY, status INTEGER NOT NULL, body_bytes VARBINARY NOT NULL, "
        + "content_type VARCHAR(255), request_body_hash VARCHAR(128), expires_at TIMESTAMP WITH TIME ZONE NOT NULL)";

    @Override
    IdempotencyStore newStore(final Duration claimTimeout) {

        final SimpleDriverDataSource dataSource
            = new SimpleDriverDataSource(new Driver(), "jdbc:h2:mem:claim-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        final JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute(CREATE_TABLE);
        return new JdbcIdempotencyStore(jdbcTemplate, RESPONSE_TTL, claimTimeout);
    }
}
