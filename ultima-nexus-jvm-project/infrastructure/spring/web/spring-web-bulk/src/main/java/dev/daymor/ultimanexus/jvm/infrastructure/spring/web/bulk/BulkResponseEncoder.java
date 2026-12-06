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

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;

/**
 * The transport half of bulk-response production: turns the
 * already-shaped {@link BulkResponseBody} into the
 * {@link ResponseEntity} a bulk or filtered-write controller
 * returns — resolving the HTTP status and, for
 * {@link BulkReturnRepresentation#HEADERS_ONLY}, projecting the
 * counts onto response headers instead of a body.
 *
 * <p>
 * <strong>Representation shaping</strong> (which fields the body
 * carries) is a vendor-neutral concern owned by the adapter layer
 * via
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper};
 * the generated bulk input-adapter already produces a
 * {@link BulkResponseBody}. This encoder adds only the
 * Spring-specific transport mapping on top, keeping the HTTP
 * concern in the infrastructure layer where it belongs.
 * </p>
 *
 * <p>
 * Status, by operation flavour:
 * </p>
 * <ul>
 * <li><b>Body-driven</b> ({@code SAVE_ALL} / {@code UPDATE_ALL} /
 * {@code PATCH_ALL} / {@code DELETE_ALL_BY_ID}, the {@code /bulk}
 * sub-path) — an all-success batch carries {@code 200 OK}; a batch
 * with any failed item carries the configured multi-status code
 * ({@code 207 Multi-Status} by default, {@code 200 OK} when a
 * client cannot consume {@code 207}).</li>
 * <li><b>Predicate-driven</b> ({@code *_FILTERED}) — always
 * {@code 200 OK}; the affected-row count is the payload, not a
 * per-item breakdown.</li>
 * </ul>
 *
 * {@snippet :
 *
 * BulkResponseEncoder encoder = new BulkResponseEncoder();
 *
 * ResponseEntity<?> response = encoder.toBodyDrivenResponseEntity(body, BulkReturnRepresentation.FULL, 207);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkResponseBody
 * @since  0.9.0
 */
public final class BulkResponseEncoder {

    /** Require-non-null label for the bulk body argument. */
    private static final String BODY = "body";

    /** Require-non-null label for the representation argument. */
    private static final String REPRESENTATION = "representation";

    /** HTTP {@code 200 OK} — every filtered write and every all-success body-driven batch. */
    private static final int OK_STATUS = HttpStatus.OK.value();

    /** Response header carrying the successful-item count under {@code return=headers-only}. */
    private static final String SUCCESS_COUNT_HEADER = "X-Bulk-Success-Count";

    /** Response header carrying the failed-item count under {@code return=headers-only}. */
    private static final String FAILURE_COUNT_HEADER = "X-Bulk-Failure-Count";

    /** Response header carrying the affected-row count under {@code return=headers-only}. */
    private static final String AFFECTED_ROWS_HEADER = "X-Bulk-Affected-Rows";

    /**
     * Builds the {@link ResponseEntity} for a predicate-driven
     * {@code *_FILTERED} body — always {@code 200 OK}, body emitted
     * unless {@code representation} is
     * {@link BulkReturnRepresentation#HEADERS_ONLY}.
     *
     * @param  body           the already-shaped filtered-write body;
     *                        never {@code null}.
     * @param  representation the requested body shape; never
     *                        {@code null}.
     * @return                the response entity.
     */
    public ResponseEntity<?> toFilteredResponseEntity(
        final BulkResponseBody body, final BulkReturnRepresentation representation) {

        return toResponseEntity(body, representation, false, OK_STATUS);
    }

    /**
     * Builds the {@link ResponseEntity} for a body-driven
     * {@code /bulk} body — {@code 200 OK} when every item
     * succeeded, {@code multiStatusCode} ({@code 207} or
     * {@code 200}) otherwise; body emitted unless
     * {@code representation} is
     * {@link BulkReturnRepresentation#HEADERS_ONLY}.
     *
     * @param  body            the already-shaped body-driven body;
     *                         never {@code null}.
     * @param  representation  the requested body shape; never
     *                         {@code null}.
     * @param  multiStatusCode the status for a partial-success
     *                         batch ({@code 207} or {@code 200}).
     * @return                 the response entity.
     */
    public ResponseEntity<?> toBodyDrivenResponseEntity(
        final BulkResponseBody body, final BulkReturnRepresentation representation, final int multiStatusCode) {

        return toResponseEntity(body, representation, true, multiStatusCode);
    }

    private ResponseEntity<?> toResponseEntity(
        final BulkResponseBody body, final BulkReturnRepresentation representation, final boolean bodyDriven,
        final int multiStatusCode) {

        Objects.requireNonNull(body, BODY);
        Objects.requireNonNull(representation, REPRESENTATION);
        final int status = resolveStatus(body, bodyDriven, multiStatusCode);

        if (representation == BulkReturnRepresentation.HEADERS_ONLY) {

            return ResponseEntity.status(status)
                .header(SUCCESS_COUNT_HEADER, Integer.toString(body.successCount()))
                .header(FAILURE_COUNT_HEADER, Integer.toString(body.failureCount()))
                .header(AFFECTED_ROWS_HEADER, Integer.toString(body.affectedRows()))
                .build();
        }
        return ResponseEntity.status(status).body(body);
    }

    private static int resolveStatus(final BulkResponseBody body, final boolean bodyDriven, final int multiStatusCode) {

        if (bodyDriven && body.failureCount() > 0) {

            return multiStatusCode;
        }
        return OK_STATUS;
    }
}
