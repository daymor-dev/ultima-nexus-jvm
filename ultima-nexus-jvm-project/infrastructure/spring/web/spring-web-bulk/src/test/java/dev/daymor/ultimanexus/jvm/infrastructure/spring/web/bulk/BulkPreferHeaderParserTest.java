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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.exception.BulkUpsertNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkPreferHeaderParser}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkPreferHeaderParserTest {

    /** Bespoke {@code Prefer: max-affected} value used in a parser test. */
    private static final int MAX_AFFECTED = 250;

    /** Bespoke {@code ?limit} value used in a parser test. */
    private static final int LIMIT = 100;

    /** A unique ordering-column fixture. */
    private static final String ORDER_COLUMN = "createdAt";

    /** Query-parameter value treated as boolean true. */
    private static final String TRUE_PARAM = "true";

    /** Parser under test — stateless. */
    private final BulkPreferHeaderParser parser = new BulkPreferHeaderParser();

    @Test
    void shouldReturnEmptyPreferencesWhenNothingSupplied() {

        final BulkPreferences prefs = parser.parse(null, BulkQueryParams.none());

        assertThat(prefs.dryRun()).isFalse();
        assertThat(prefs.strategyOverride()).isNull();
        assertThat(prefs.returnRepresentation()).isEqualTo(BulkReturnRepresentation.FULL);
        assertThat(prefs.strictHandling()).isNull();
        assertThat(prefs.limit()).isNull();
        assertThat(prefs.confirmEmpty()).isFalse();
    }

    @Test
    void shouldParseCommaSeparatedDirectivesFromOneHeader() {

        final BulkPreferences prefs
            = parser.parse(List.of("tx=rollback, handling=strict, return=minimal"), BulkQueryParams.none());

        assertThat(prefs.dryRun()).isTrue();
        assertThat(prefs.strictHandling()).isEqualTo(Boolean.TRUE);
        assertThat(prefs.returnRepresentation()).isEqualTo(BulkReturnRepresentation.MINIMAL);
    }

    @Test
    void shouldMapTxStrategyDirectivesToStrategyOverride() {

        assertThat(parser.parse(List.of("tx=all-or-nothing"), BulkQueryParams.none()).strategyOverride())
            .isEqualTo(BulkStrategy.ALL_OR_NOTHING);
        assertThat(parser.parse(List.of("tx=best-effort"), BulkQueryParams.none()).strategyOverride())
            .isEqualTo(BulkStrategy.BEST_EFFORT);
        assertThat(parser.parse(List.of("tx=partial"), BulkQueryParams.none()).strategyOverride())
            .isEqualTo(BulkStrategy.PARTIAL);
    }

    @Test
    void shouldHonourDryRunQueryParameterIndependentOfHeader() {

        final BulkPreferences prefs = parser.parse(null, new BulkQueryParams(TRUE_PARAM, null, null, null));

        assertThat(prefs.dryRun()).isTrue();
    }

    @Test
    void shouldParseMaxAffectedAndLimitAndOrderAndConfirmEmpty() {

        final BulkPreferences prefs = parser.parse(List.of("max-affected=" + MAX_AFFECTED),
            new BulkQueryParams(null, String.valueOf(LIMIT), ORDER_COLUMN, TRUE_PARAM));

        assertThat(prefs.maxAffectedOverride()).isEqualTo(MAX_AFFECTED);
        assertThat(prefs.limit()).isEqualTo(LIMIT);
        assertThat(prefs.order()).isEqualTo(ORDER_COLUMN);
        assertThat(prefs.confirmEmpty()).isTrue();
    }

    @Test
    void shouldHonourMissingDefaultDirective() {

        final BulkPreferences prefs = parser.parse(List.of("missing=default"), BulkQueryParams.none());

        assertThat(prefs.missingAsDefault()).isTrue();
    }

    @Test
    void shouldAcceptCountExactAsNoOp() {

        final BulkPreferences prefs = parser.parse(List.of("count=exact, return=minimal"), BulkQueryParams.none());

        assertThat(prefs.returnRepresentation()).isEqualTo(BulkReturnRepresentation.MINIMAL);
    }

    @Test
    void shouldRejectUnsupportedCountDirective() {

        assertThatThrownBy(() -> parser.parse(List.of("count=planned"), BulkQueryParams.none()))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("exact");
    }

    @Test
    void shouldRejectUpsertResolutionDirectiveAsNotSupported() {

        assertThatThrownBy(() -> parser.parse(List.of("resolution=merge-duplicates"), BulkQueryParams.none()))
            .isInstanceOf(BulkUpsertNotSupportedException.class)
            .hasMessageContaining("business key");
        assertThatThrownBy(() -> parser.parse(List.of("resolution=ignore-duplicates"), BulkQueryParams.none()))
            .isInstanceOf(BulkUpsertNotSupportedException.class);
    }

    @Test
    void shouldRejectMalformedResolutionDirective() {

        assertThatThrownBy(() -> parser.parse(List.of("resolution=upsert"), BulkQueryParams.none()))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("resolution");
    }

    @Test
    void shouldIgnoreUnknownDirectivesForForwardCompatibility() {

        final BulkPreferences prefs
            = parser.parse(List.of("respond-async, wait=10, return=minimal"), BulkQueryParams.none());

        assertThat(prefs.returnRepresentation()).isEqualTo(BulkReturnRepresentation.MINIMAL);
    }

    @Test
    void shouldRejectMalformedTxDirective() {

        assertThatThrownBy(() -> parser.parse(List.of("tx=maybe"), BulkQueryParams.none()))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("tx");
    }

    @Test
    void shouldRejectNonNumericLimitParameter() {

        assertThatThrownBy(() -> parser.parse(null, new BulkQueryParams(null, "abc", ORDER_COLUMN, null)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("?limit");
    }

    @Test
    void shouldRejectNonPositiveLimitParameter() {

        assertThatThrownBy(() -> parser.parse(null, new BulkQueryParams(null, "0", ORDER_COLUMN, null)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("positive");
    }
}
