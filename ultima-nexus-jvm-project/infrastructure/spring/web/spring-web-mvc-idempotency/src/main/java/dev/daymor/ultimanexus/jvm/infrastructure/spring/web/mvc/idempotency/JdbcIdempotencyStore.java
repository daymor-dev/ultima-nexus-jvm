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

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Database-backed {@link IdempotencyStore} suitable for clustered,
 * multi-instance deployments that already own a relational data
 * store and prefer durable, transactionally-consistent idempotency
 * records over an in-memory or Redis cache.
 *
 * <p>
 * Entries live in a table named {@code un_idempotency_keys} that the
 * <em>application</em> must provision — this store neither creates the
 * table nor ships a Flyway / Liquibase migration, so the schema stays
 * under the application's control. A portable ANSI DDL is:
 * </p>
 *
 * {@snippet lang=sql:
 * CREATE TABLE un_idempotency_keys (
 *     idempotency_key   VARCHAR(255) PRIMARY KEY,
 *     status            INTEGER      NOT NULL,
 *     body_bytes        BLOB         NOT NULL,
 *     content_type      VARCHAR(255),
 *     request_body_hash VARCHAR(128),
 *     expires_at        TIMESTAMP    NOT NULL
 * );
 * }
 *
 * <p>
 * On PostgreSQL substitute {@code BYTEA} for {@code BLOB}; on most
 * other engines {@code BLOB} (or {@code VARBINARY}) is appropriate.
 * Expiry is enforced by the {@code expires_at} predicate on every
 * {@link #lookup(String)}, so an expired row is treated as absent;
 * applications may additionally schedule a periodic
 * {@code DELETE FROM un_idempotency_keys WHERE expires_at <= now}
 * sweep to reclaim space.
 * </p>
 *
 * {@snippet :
 * JdbcTemplate jdbc = new JdbcTemplate(dataSource);
 * IdempotencyStore store = new JdbcIdempotencyStore(jdbc, Duration.ofMinutes(10), Duration.ofSeconds(30));
 *
 * store.store("a1b2c3", new CachedIdempotentResponse(201, body, "application/json", null));
 * Optional<CachedIdempotentResponse> replay = store.lookup("a1b2c3");
 * }
 *
 * @author Malcolm Rozé
 * @see    IdempotencyStore
 * @see    CachedIdempotentResponse
 * @since  0.9.0
 */
public final class JdbcIdempotencyStore implements IdempotencyStore {

    /** Removes any existing row for a key before the matching insert (the upsert's delete half). */
    private static final String DELETE_SQL = "DELETE FROM un_idempotency_keys WHERE idempotency_key = ?";

    /** The start of both inserts: the table and its columns. */
    private static final String INSERT_PREFIX = "INSERT INTO un_idempotency_keys "
        + "(idempotency_key, status, body_bytes, content_type, request_body_hash, expires_at) ";

    /** Inserts a fresh cached-response row under a key. */
    private static final String INSERT_SQL = INSERT_PREFIX + "VALUES (?, ?, ?, ?, ?, ?)";

    /** Selects the unexpired row for a key, treating an expired row as absent. */
    private static final String SELECT_SQL = "SELECT status, body_bytes, content_type, request_body_hash "
        + "FROM un_idempotency_keys WHERE idempotency_key = ? AND expires_at > ?";

    /** The prefix of the key a claim is kept under, in the same table as the responses. */
    private static final String CLAIM_PREFIX = "claim:";

    /** Records a claim: a row with no response, which lapses at its expiry. */
    private static final String CLAIM_INSERT_SQL = INSERT_PREFIX + "VALUES (?, 0, ?, NULL, NULL, ?)";

    /** Takes over a claim that has lapsed; the row count says whether this caller won. */
    private static final String CLAIM_TAKE_OVER_SQL
        = "UPDATE un_idempotency_keys SET expires_at = ? WHERE idempotency_key = ? AND expires_at <= ?";

    /** Removes the lapsed claims, which no later claim of the same key would clear. */
    private static final String CLAIM_SWEEP_SQL
        = "DELETE FROM un_idempotency_keys WHERE idempotency_key LIKE 'claim:%' AND expires_at <= ?";

    /** One claim in this many sweeps the lapsed claims. */
    private static final int SWEEP_EVERY = 100;

    /** Extracts the single unexpired row (if any) onto a {@link CachedIdempotentResponse}. */
    private static final ResultSetExtractor<Optional<CachedIdempotentResponse>> RESULT_EXTRACTOR
        = JdbcIdempotencyStore::extract;

    /** The JDBC operations template used to read and write cached entries. */
    private final JdbcTemplate jdbcTemplate;

    /** The time-to-live used to compute each entry's {@code expires_at}. */
    private final Duration ttl;

    /** How long a claim holds its key before it lapses. */
    private final Duration claimTimeout;

    /** Counts the claims, to sweep the lapsed ones now and then. */
    private final AtomicLong claims = new AtomicLong();

    /**
     * Creates a database-backed store.
     *
     * @param jdbcTemplate the configured JDBC operations template
     *                     (never {@code null}).
     * @param ttl          the time-to-live used to compute each
     *                     entry's expiry (never {@code null}; must be
     *                     strictly positive).
     * @param claimTimeout how long a claim of a running request holds
     *                     its key before it lapses (never {@code null};
     *                     must be strictly positive).
     */
    public JdbcIdempotencyStore(final JdbcTemplate jdbcTemplate, final Duration ttl, final Duration claimTimeout) {

        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
        Objects.requireNonNull(ttl, "ttl");

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }
        this.ttl = ttl;
        Objects.requireNonNull(claimTimeout, "claimTimeout");

        if (claimTimeout.isZero() || claimTimeout.isNegative()) {

            throw new IllegalArgumentException("claimTimeout must be strictly positive");
        }
        this.claimTimeout = claimTimeout;
    }

    @Override
    public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

        final Optional<CachedIdempotentResponse> result
            = jdbcTemplate.query(SELECT_SQL, RESULT_EXTRACTOR, idempotencyKey, OffsetDateTime.now(ZoneOffset.UTC));

        if (result == null) {

            return Optional.empty();
        }
        return result;
    }

    @Override
    public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

        final OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(ttl);
        jdbcTemplate.update(DELETE_SQL, idempotencyKey);
        jdbcTemplate.update(INSERT_SQL, idempotencyKey, response.status(), response.bodyBytes(), response.contentType(),
            response.requestBodyHash(), expiresAt);
    }

    // The primary key makes the insert the atomic step: exactly one of several concurrent claims inserts the row, on
    // whichever instance. A row that has lapsed (its request died) is taken over by an update that only one caller
    // wins.
    @Override
    public InFlightKeys.Outcome claim(final String idempotencyKey) {

        final OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        final OffsetDateTime expiresAt = now.plus(claimTimeout);
        final String claimKey = CLAIM_PREFIX + idempotencyKey;

        if (claims.incrementAndGet() % SWEEP_EVERY == 0) {

            jdbcTemplate.update(CLAIM_SWEEP_SQL, now);
        }

        try {

            jdbcTemplate.update(CLAIM_INSERT_SQL, claimKey, new byte[0], expiresAt);
            return InFlightKeys.Outcome.ACQUIRED;
        } catch (final DuplicateKeyException held) {

            if (jdbcTemplate.update(CLAIM_TAKE_OVER_SQL, expiresAt, claimKey, now) > 0) {

                return InFlightKeys.Outcome.ACQUIRED;
            }
            return InFlightKeys.Outcome.DUPLICATE;
        }
    }

    @Override
    public void release(final String idempotencyKey) {

        jdbcTemplate.update(DELETE_SQL, CLAIM_PREFIX + idempotencyKey);
    }

    private static Optional<CachedIdempotentResponse> extract(final ResultSet rs) throws SQLException {

        if (!rs.next()) {

            return Optional.empty();
        }
        final int status = rs.getInt("status");
        final byte[] bodyBytes = rs.getBytes("body_bytes");
        @Nullable
        final String contentType = rs.getString("content_type");
        @Nullable
        final String requestBodyHash = rs.getString("request_body_hash");
        final byte[] safeBody;

        if (bodyBytes == null) {

            safeBody = new byte[0];
        } else {

            safeBody = bodyBytes;
        }
        return Optional.of(new CachedIdempotentResponse(status, safeBody, contentType, requestBodyHash));
    }
}
