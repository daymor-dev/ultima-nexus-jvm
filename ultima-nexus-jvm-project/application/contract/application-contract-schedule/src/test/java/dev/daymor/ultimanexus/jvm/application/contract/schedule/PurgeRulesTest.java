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
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the rules a purge applies beyond expiry: rows spent before they expire and parents without
 * children, as the statements and cutoffs they produce.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PurgeRulesTest {

    /** The moment the cutoff fixtures are taken at. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The moment an hour before {@link #NOW}. */
    private static final OffsetDateTime HOUR_AGO = OffsetDateTime.parse("2026-03-01T11:00:00Z");

    /** The moment a week before {@link #NOW}. */
    private static final OffsetDateTime WEEK_AGO = OffsetDateTime.parse("2026-02-22T12:00:00Z");

    /** The zone the fixtures read local columns in. */
    private static final ZoneId UTC = ZoneId.of("UTC");

    /** The table of the fixtures, which is also the child table of the childless fixtures. */
    private static final String TOKENS = "refresh_token";

    /** The expiry column of the fixtures. */
    private static final String EXPIRES = "expires_at";

    /** The flag column of the fixtures. */
    private static final String REVOKED = "revoked";

    /** The moment column of the fixtures. */
    private static final String CONSUMED = "consumed_at";

    /** The delete prefix of the fixtures' table. */
    private static final String DELETE_TOKENS = "DELETE FROM refresh_token WHERE id IN (:ids) AND ";

    /** The key column of the fixtures. */
    private static final String ID = "id";

    /** The column of the child pointing at the parent. */
    private static final String FAMILY = "family_id";

    /** The name of the purge fixtures. */
    private static final String NAME = "refresh-token-expiry";

    /** A batch size of the fixtures. */
    private static final int BATCH = 10;

    /** A spent retention longer than any other of the fixtures. */
    private static final Duration LONG_SPENT = Duration.ofDays(9);

    /** The retention of the fixtures. */
    private static final Duration WEEK = Duration.ofDays(7);

    /** The policy of the fixtures: a week for expired rows, an hour for consumed ones. */
    private static final ExpiryPolicy POLICY = new ExpiryPolicy(WEEK, BATCH, 1, Duration.ofHours(1));

    private static ExpiryTarget withSpent(final SpentColumn spent) {

        return new ExpiryTarget(NAME, TOKENS, ID, EXPIRES, ExpiryColumn.INSTANT, spent);
    }

    private static ChildlessTarget sessions(final List<ChildlessTarget.Child> children) {

        return new ChildlessTarget("sign-in-session-childless", "sign_in_session", ID, "created_at",
            ExpiryColumn.INSTANT, children);
    }

    private static ChildlessTarget.Child tokenChild() {

        return new ChildlessTarget.Child(TOKENS, FAMILY);
    }

    @Test
    void shouldPurgeOnlyExpiredRowsWhenNothingIsSpent() {

        final List<PurgeStep> steps = new ExpiryTarget(NAME, TOKENS, ID, EXPIRES, ExpiryColumn.INSTANT).steps();

        assertThat(steps).hasSize(1);
        assertThat(steps.getFirst().kind()).isEqualTo(PurgeStep.Kind.EXPIRED);
    }

    @Test
    void shouldAddTheFlaggedRuleAfterTheExpiredOne() {

        final List<PurgeStep> steps = withSpent(SpentColumn.flag(REVOKED)).steps();

        assertThat(steps).extracting(PurgeStep::kind).containsExactly(PurgeStep.Kind.EXPIRED, PurgeStep.Kind.SPENT);
        assertThat(steps.get(1).select())
            .isEqualTo("SELECT id FROM refresh_token WHERE revoked = TRUE ORDER BY id LIMIT :limit");
        assertThat(steps.get(1).delete()).isEqualTo(DELETE_TOKENS + "revoked = TRUE");
        assertThat(steps.get(1).cutoffType()).isNull();
    }

    @Test
    void shouldBindNoCutoffForTheFlaggedRule() {

        final PurgeStep flagged = withSpent(SpentColumn.flag(REVOKED)).steps().get(1);

        assertThat(flagged.cutoff(NOW, POLICY, UTC)).isNull();
    }

    @Test
    void shouldCompareTheConsumedMomentAgainstTheSpentRetention() {

        final PurgeStep consumed = withSpent(SpentColumn.moment(CONSUMED, ExpiryColumn.INSTANT)).steps().get(1);

        assertThat(consumed.select())
            .isEqualTo("SELECT id FROM refresh_token WHERE consumed_at < :cutoff ORDER BY consumed_at LIMIT :limit");
        assertThat(consumed.delete()).isEqualTo(DELETE_TOKENS + "consumed_at < :cutoff");
        assertThat(consumed.cutoff(NOW, POLICY, UTC)).isEqualTo(HOUR_AGO);
    }

    @Test
    void shouldKeepExpiredRowsForTheRetentionAndSpentRowsForTheSpentRetention() {

        final List<PurgeStep> steps = withSpent(SpentColumn.moment(CONSUMED, ExpiryColumn.INSTANT)).steps();

        assertThat(steps.get(0).cutoff(NOW, POLICY, UTC)).isEqualTo(WEEK_AGO);
        assertThat(steps.get(1).cutoff(NOW, POLICY, UTC)).isEqualTo(HOUR_AGO);
    }

    @Test
    void shouldRefuseNegativeSpentRetention() {

        assertThatThrownBy(() -> new ExpiryPolicy(Duration.ZERO, 1, 1, Duration.ofSeconds(-1)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("spent retention");
    }

    @Test
    void shouldRefuseMalformedSpentColumn() {

        assertThatThrownBy(() -> SpentColumn.flag("revoked OR 1=1")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("spent column");
    }

    @Test
    void shouldSelectParentsWithoutAnyChildOlderThanTheGrace() {

        final PurgeStep step = sessions(List.of(tokenChild())).steps().getFirst();

        assertThat(step.kind()).isEqualTo(PurgeStep.Kind.CHILDLESS);
        assertThat(step.select()).isEqualTo("SELECT p.id FROM sign_in_session p WHERE p.created_at < :cutoff"
            + " AND NOT EXISTS (SELECT 1 FROM refresh_token c0 WHERE c0.family_id = p.id)"
            + " ORDER BY p.created_at LIMIT :limit");
    }

    @Test
    void shouldRecheckTheChildrenInTheDeleteSoParentsThatGainedOneSurvive() {

        final PurgeStep step = sessions(List.of(tokenChild())).steps().getFirst();

        assertThat(step.delete()).isEqualTo("DELETE FROM sign_in_session p WHERE p.id IN (:ids)"
            + " AND p.created_at < :cutoff AND NOT EXISTS (SELECT 1 FROM refresh_token c0 WHERE c0.family_id = p.id)");
    }

    @Test
    void shouldRequireEveryChildTableToBeEmptyBeforeParentsGo() {

        final PurgeStep step
            = sessions(List.of(tokenChild(), new ChildlessTarget.Child("device", "session_id"))).steps().getFirst();

        assertThat(step.delete()).contains("NOT EXISTS (SELECT 1 FROM refresh_token c0 WHERE c0.family_id = p.id)")
            .contains("AND NOT EXISTS (SELECT 1 FROM device c1 WHERE c1.session_id = p.id)");
    }

    @Test
    void shouldAgeTheParentByTheRetentionOfThePolicy() {

        final PurgeStep step = sessions(List.of(tokenChild())).steps().getFirst();

        assertThat(step.cutoff(NOW, new ExpiryPolicy(Duration.ofHours(1), BATCH, 1, LONG_SPENT), UTC))
            .isEqualTo(HOUR_AGO);
    }

    @Test
    void shouldRefuseParentsWithoutChildTables() {

        final List<ChildlessTarget.Child> none = List.of();

        assertThatThrownBy(() -> sessions(none)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("child");
    }

    @Test
    void shouldRefuseChildIdentifiersThatCouldEscapeTheStatement() {

        assertThatThrownBy(() -> new ChildlessTarget.Child("refresh_token; DROP TABLE x", FAMILY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("child table");
        assertThatThrownBy(() -> new ChildlessTarget.Child(TOKENS, "family_id OR 1=1"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("child key column");
    }
}
