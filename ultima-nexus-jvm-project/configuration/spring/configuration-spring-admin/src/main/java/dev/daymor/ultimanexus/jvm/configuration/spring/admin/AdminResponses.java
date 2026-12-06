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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Maps the outcomes of the operator routes to their statuses and typed bodies, once for both stacks.
 *
 * {@snippet :
 *
 * ResponseEntity<Object> response = AdminResponses.of(result);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AdminResponses {

    private AdminResponses() {

        // Not instantiable
    }

    /**
     * The refusal for a decision that is not {@link AdminDecision#ALLOWED}.
     *
     * @param  decision the decision.
     * @return          the {@code 401} or {@code 403} response.
     */
    static ResponseEntity<Object> refused(final AdminDecision decision) {

        if (decision == AdminDecision.UNAUTHENTICATED) {

            return error(HttpStatus.UNAUTHORIZED, AdminError.unauthenticated());
        }
        return error(HttpStatus.FORBIDDEN, AdminError.forbidden());
    }

    /**
     * A typed error response.
     *
     * @param  status the status.
     * @param  error  the body.
     * @return        the response.
     */
    static ResponseEntity<Object> error(final HttpStatus status, final AdminError error) {

        return ResponseEntity.status(status).body(error);
    }

    /**
     * The response of a run-now request.
     *
     * @param  result what the run ended with.
     * @return        {@code 200}, {@code 202}, {@code 400}, {@code 404}, {@code 409} or {@code 500}.
     */
    static ResponseEntity<Object> of(final RunResult result) {

        return switch (result.status()) {

            case COMPLETED -> ResponseEntity.ok(result.run());
            case STARTED -> ResponseEntity.accepted().body(result.started());
            case TIMED_OUT -> ResponseEntity.accepted().body(RunInProgressView.of(result.ref()));
            case RUNNING -> error(HttpStatus.CONFLICT, AdminError.scheduleRunning());
            case NOT_OWNED -> error(HttpStatus.CONFLICT, AdminError.scheduleNotOwned());
            case NOT_FOUND -> error(HttpStatus.NOT_FOUND, AdminError.scheduleNotFound());
            case INVALID_NAME -> error(HttpStatus.BAD_REQUEST, AdminError.invalidName());
            case ERROR -> error(HttpStatus.INTERNAL_SERVER_ERROR, AdminError.runFailed());
        };
    }
}
