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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the expiry contract: {@link ExpiryPolicy}, {@link ExpiryTarget}, {@link ExpiryColumn} and
 * {@link ExpiryStatements}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryContractTest {

    /** The moment the cutoff fixtures are taken at. */
    private static final String MOMENT_TEXT = "2026-03-01T23:30:00Z";

    /** The moment, parsed. */
    private static final Instant MOMENT = Instant.parse(MOMENT_TEXT);

    /** The rows one run may delete under the capped fixture. */
    private static final long CAPPED_RUN = 10_000L;

    /** A batch size of the fixtures. */
    private static final int BATCH = 500;

    /** A batch count of the fixtures. */
    private static final int BATCHES = 20;

    /** The wording of the batch-size diagnostic. */
    private static final String BATCH_SIZE = "batch size";

    /** The wording of the batch-count diagnostic. */
    private static final String BATCH_COUNT = "batch count";

    /** A small bound of the fixtures. */
    private static final int SMALL = 10;

    /** A zone ahead of UTC, so a local cutoff differs from the UTC one. */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    /** The table of the fixtures. */
    private static final String TABLE = "login_attempt";

    /** The key column of the fixtures. */
    private static final String ID = "id";

    /** The expiry column of the fixtures. */
    private static final String EXPIRES = "attempted_at";

    /** The schedule name of the fixtures. */
    private static final String NAME = "login-attempt-expiry";

    private static ExpiryTarget target(final String table, final String id, final String expiry) {

        return new ExpiryTarget(NAME, table, id, expiry, ExpiryColumn.INSTANT);
    }

    @Test
    void shouldCapTheRowsOneRunMayDelete() {

        final ExpiryPolicy policy = new ExpiryPolicy(Duration.ofDays(1), BATCH, BATCHES);

        assertThat(policy.runLimit()).isEqualTo(CAPPED_RUN);
    }

    @Test
    void shouldRefuseNegativeRetention() {

        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ofSeconds(-1), SMALL, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("retention");
    }

    @Test
    void shouldRefuseBatchSizeOutsideItsBounds() {

        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ZERO, 0, 1)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(BATCH_SIZE);
        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ZERO, ExpiryPolicy.MAX_BATCH_SIZE + 1, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(BATCH_SIZE);
    }

    @Test
    void shouldRefuseBatchCountOutsideItsBounds() {

        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ZERO, 1, 0)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(BATCH_COUNT);
        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ZERO, 1, ExpiryPolicy.MAX_BATCHES + 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(BATCH_COUNT);
    }

    @Test
    void shouldLeaveTheDeclaredPolicyUntouchedWhenNothingRetunesIt() {

        final ExpiryPolicy declared = new ExpiryPolicy(Duration.ofHours(2), 100, 3);

        assertThat(ExpiryPolicies.declared().resolve(NAME, declared)).isSameAs(declared);
    }

    @Test
    void shouldRefuseNegativeResultCounts() {

        assertThatThrownBy(() -> new ExpiryResult(-1, 0, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExpiryResult(0, -1, false)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldBindAnInstantCutoffAsUtcOffsetDateTime() {

        final Object cutoff = ExpiryColumn.INSTANT.cutoff(MOMENT, TOKYO);

        assertThat(cutoff).isEqualTo(OffsetDateTime.parse(MOMENT_TEXT));
        assertThat(ExpiryColumn.OFFSET_DATE_TIME.cutoff(MOMENT, TOKYO)).isEqualTo(cutoff);
    }

    @Test
    void shouldReadLocalCutoffInTheZoneTheApplicationWroteIt() {

        assertThat(ExpiryColumn.LOCAL_DATE_TIME.cutoff(MOMENT, TOKYO))
            .isEqualTo(LocalDateTime.parse("2026-03-02T08:30:00"));
        assertThat(ExpiryColumn.LOCAL_DATE.cutoff(MOMENT, TOKYO)).isEqualTo(LocalDate.parse("2026-03-02"));
    }

    @Test
    void shouldComposeBoundedSelectOrderedByExpiry() {

        assertThat(ExpiryStatements.select(target(TABLE, ID, EXPIRES)))
            .isEqualTo("SELECT id FROM login_attempt WHERE attempted_at < :cutoff ORDER BY attempted_at LIMIT :limit");
    }

    @Test
    void shouldComposeDeleteThatRechecksTheExpiry() {

        assertThat(ExpiryStatements.delete(target("app.login_attempt", ID, "\"user\"")))
            .isEqualTo("DELETE FROM app.login_attempt WHERE id IN (:ids) AND \"user\" < :cutoff");
    }

    @Test
    void shouldRefuseAnIdentifierThatCouldEscapeTheStatement() {

        assertThatThrownBy(() -> target("login_attempt; DROP TABLE x", ID, EXPIRES))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("table");
        assertThatThrownBy(() -> target(TABLE, "id OR 1=1", EXPIRES)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("id column");
        assertThatThrownBy(() -> target(TABLE, ID, "a\" OR \"b")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("expiry column");
        assertThatThrownBy(() -> target("a.b.c", ID, EXPIRES)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseBlankName() {

        assertThatThrownBy(() -> new ExpiryTarget(" ", TABLE, ID, EXPIRES, ExpiryColumn.INSTANT))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
