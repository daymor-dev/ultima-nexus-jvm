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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import org.h2.Driver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JdbcIdempotencyStore}, exercising the
 * upsert-store, the expiry-aware lookup, and the absent-key path
 * against an in-memory H2 database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcIdempotencyStoreTest {

    /** DDL provisioning the framework's idempotency table on H2. */
    private static final String CREATE_TABLE = "CREATE TABLE un_idempotency_keys ("
        + "idempotency_key VARCHAR(255) PRIMARY KEY, status INTEGER NOT NULL, body_bytes VARBINARY NOT NULL, "
        + "content_type VARCHAR(255), request_body_hash VARCHAR(128), expires_at TIMESTAMP NOT NULL)";

    /** The claim timeout of the stores under test. */
    private static final Duration CLAIM_TIMEOUT = Duration.ofSeconds(30);

    /** Sample idempotency key. */
    private static final String KEY = "a1b2c3";

    /** HTTP 201 Created status of the seeded response. */
    private static final int CREATED = 201;

    /** HTTP 200 OK status used for the overwrite case. */
    private static final int OK = 200;

    /** JSON content type of the seeded response. */
    private static final String JSON = "application/json";

    /** Request-body hash of the seeded response. */
    private static final String HASH = "deadbeef";

    /** Milliseconds slept past the 20 ms TTL so the entry is certainly expired. */
    private static final long PAST_TTL_MILLIS = 40L;

    /** The JDBC template wired to the H2 data source. */
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void createSchema() {

        final SimpleDriverDataSource dataSource
            = new SimpleDriverDataSource(new Driver(), "jdbc:h2:mem:idempotency;DB_CLOSE_DELAY=-1", "sa", "");
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute(CREATE_TABLE);
    }

    @AfterEach
    void dropSchema() {

        jdbcTemplate.execute("DROP TABLE un_idempotency_keys");
    }

    @Test
    void shouldStoreAndReplayWithinTtl() {

        final JdbcIdempotencyStore store
            = new JdbcIdempotencyStore(jdbcTemplate, Duration.ofMinutes(10), CLAIM_TIMEOUT);
        final CachedIdempotentResponse response = response();

        store.store(KEY, response);
        final Optional<CachedIdempotentResponse> result = store.lookup(KEY);

        assertThat(result).isPresent();
        assertThat(result.orElseThrow().status()).isEqualTo(CREATED);
        assertThat(result.orElseThrow().bodyBytes()).isEqualTo(response.bodyBytes());
        assertThat(result.orElseThrow().contentType()).isEqualTo(JSON);
        assertThat(result.orElseThrow().requestBodyHash()).isEqualTo(HASH);
    }

    @Test
    void shouldOverwriteEntryWhenSameKeyStoredTwice() {

        final JdbcIdempotencyStore store
            = new JdbcIdempotencyStore(jdbcTemplate, Duration.ofMinutes(10), CLAIM_TIMEOUT);

        store.store(KEY, response());
        store.store(KEY,
            new CachedIdempotentResponse(OK, "second".getBytes(StandardCharsets.UTF_8), "text/plain", null));

        final Optional<CachedIdempotentResponse> result = store.lookup(KEY);
        assertThat(result).isPresent();
        assertThat(result.orElseThrow().status()).isEqualTo(OK);
        assertThat(result.orElseThrow().requestBodyHash()).isNull();
    }

    @Test
    void shouldReturnEmptyForUnknownKey() {

        final JdbcIdempotencyStore store
            = new JdbcIdempotencyStore(jdbcTemplate, Duration.ofMinutes(10), CLAIM_TIMEOUT);

        assertThat(store.lookup("never-seen")).isEmpty();
    }

    @Test
    void shouldTreatExpiredEntryAsAbsent() throws InterruptedException {

        final JdbcIdempotencyStore store = new JdbcIdempotencyStore(jdbcTemplate, Duration.ofMillis(20), CLAIM_TIMEOUT);
        store.store(KEY, response());

        Thread.sleep(PAST_TTL_MILLIS);

        assertThat(store.lookup(KEY)).isEmpty();
    }

    @Test
    void shouldRejectNonPositiveTtl() {

        assertThatThrownBy(() -> new JdbcIdempotencyStore(jdbcTemplate, Duration.ZERO, CLAIM_TIMEOUT))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static CachedIdempotentResponse response() {

        return new CachedIdempotentResponse(CREATED, "{\"id\":1}".getBytes(StandardCharsets.UTF_8), JSON, HASH);
    }
}
