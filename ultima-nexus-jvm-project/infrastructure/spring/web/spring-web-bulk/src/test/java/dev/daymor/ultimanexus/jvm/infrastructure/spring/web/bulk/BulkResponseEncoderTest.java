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
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkResponseEncoder} — the transport half
 * of bulk-response production, mapping an already-shaped
 * {@link BulkResponseBody} to the {@link ResponseEntity} (status +
 * headers-only projection). Representation shaping is covered by
 * the contract-layer
 * {@code dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper}
 * tests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkResponseEncoderTest {

    /** HTTP {@code 200 OK}. */
    private static final int OK = 200;

    /** HTTP {@code 207 Multi-Status}. */
    private static final int MULTI_STATUS = 207;

    /** HTTP {@code 409 Conflict} — the per-item error status fixture. */
    private static final int CONFLICT = 409;

    /** A filtered-write affected-row count fixture. */
    private static final int AFFECTED = 1247;

    /** Echoed idempotency-key fixture. */
    private static final String KEY = "key-1";

    /** Response header carrying the successful-item count under {@code return=headers-only}. */
    private static final String SUCCESS_COUNT_HEADER = "X-Bulk-Success-Count";

    /** Response header carrying the affected-row count under {@code return=headers-only}. */
    private static final String AFFECTED_ROWS_HEADER = "X-Bulk-Affected-Rows";

    /** Encoder under test — stateless. */
    private final BulkResponseEncoder encoder = new BulkResponseEncoder();

    private static BulkResponseBody allSucceeded() {

        return new BulkResponseBody(2, 0, 2, KEY,
            List.of(BulkItemOutcome.success(0, "ref-a", BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.success(1, null, BulkItemStatus.CREATED, "B")));
    }

    private static BulkResponseBody partlyFailed() {

        return new BulkResponseBody(1, 1, 1, null,
            List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.failure(1, null, BulkItemError.of(CONFLICT, "conflict"))));
    }

    @Test
    void shouldReturnOkWhenBodyDrivenBatchAllSucceeded() {

        final ResponseEntity<?> response
            = encoder.toBodyDrivenResponseEntity(allSucceeded(), BulkReturnRepresentation.FULL, MULTI_STATUS);

        assertThat(response.getStatusCode().value()).isEqualTo(OK);
        assertThat(response.getBody()).isInstanceOf(BulkResponseBody.class);
    }

    @Test
    void shouldReturnMultiStatusWhenBodyDrivenBatchHasAnyFailedItem() {

        final ResponseEntity<?> response
            = encoder.toBodyDrivenResponseEntity(partlyFailed(), BulkReturnRepresentation.FULL, MULTI_STATUS);

        assertThat(response.getStatusCode().value()).isEqualTo(MULTI_STATUS);
    }

    @Test
    void shouldHonourTheConfiguredFallbackStatusWhenClientCannotConsumeMultiStatus() {

        final ResponseEntity<?> response
            = encoder.toBodyDrivenResponseEntity(partlyFailed(), BulkReturnRepresentation.FULL, OK);

        assertThat(response.getStatusCode().value()).isEqualTo(OK);
    }

    @Test
    void shouldAlwaysReturnOkWithEmptyOutcomesForFilteredWrite() {

        final ResponseEntity<?> response = encoder.toFilteredResponseEntity(
            new BulkResponseBody(1, 0, AFFECTED, null, List.of()), BulkReturnRepresentation.FULL);

        assertThat(response.getStatusCode().value()).isEqualTo(OK);
        final BulkResponseBody body = (BulkResponseBody) response.getBody();
        assertThat(body.outcomes()).isEmpty();
        assertThat(body.affectedRows()).isEqualTo(AFFECTED);
    }

    @Test
    void shouldProjectCountsOntoHeadersWithoutBodyUnderHeadersOnlyRepresentation() {

        final ResponseEntity<?> response
            = encoder.toBodyDrivenResponseEntity(allSucceeded(), BulkReturnRepresentation.HEADERS_ONLY, MULTI_STATUS);

        assertThat(response.getBody()).isNull();
        assertThat(response.getHeaders().getFirst(SUCCESS_COUNT_HEADER)).isEqualTo("2");
        assertThat(response.getHeaders().getFirst(AFFECTED_ROWS_HEADER)).isEqualTo("2");
    }
}
