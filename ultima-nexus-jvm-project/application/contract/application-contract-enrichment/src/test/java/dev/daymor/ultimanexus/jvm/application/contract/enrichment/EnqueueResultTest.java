/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The result and the typed refusal of an enqueue by identifier.
 */
@DisplayName("EnqueueResult and EnrichmentRequestException")
class EnqueueResultTest {

    /** The source name. */
    private static final String SOURCE = "track-tags";

    @Test
    @DisplayName("should count every row as skipped when nothing is pending")
    void shouldCountSkippedRowsWhenNothingIsPending() {

        assertThat(EnqueueResult.nothingPending(SOURCE, 2))
            .isEqualTo(new EnqueueResult(SOURCE, EnqueueResult.Reason.NOTHING_PENDING, 0, 0, 2, 0, null));
    }

    @Test
    @DisplayName("should refuse a negative count")
    void shouldRefuseNegativeCountsWhenCreated() {

        assertThatThrownBy(() -> new EnqueueResult(SOURCE, EnqueueResult.Reason.QUEUED, 0, -1, 0, 0, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should name unknown identifiers outside the message only")
    void shouldKeepTheIdsOutOfTheMessageWhenRefusingUnknownIds() {

        final EnrichmentRequestException refused = EnrichmentRequestException.unknown(List.of("42"));

        assertThat(refused.reason()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_ID);
        assertThat(refused.ids()).containsExactly("42");
        assertThat(refused.getMessage()).isEqualTo(EnrichmentRequestException.Reason.UNKNOWN_ID.message())
            .doesNotContain("42");
    }

    @Test
    @DisplayName("should require identifiers for an unknown-id refusal and none for the others")
    void shouldMatchTheIdsToTheReasonWhenRefusing() {

        assertThat(EnrichmentRequestException.of(EnrichmentRequestException.Reason.INVALID_ID).ids()).isEmpty();
        assertThatThrownBy(() -> EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_ID))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EnrichmentRequestException.unknown(List.of()))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
