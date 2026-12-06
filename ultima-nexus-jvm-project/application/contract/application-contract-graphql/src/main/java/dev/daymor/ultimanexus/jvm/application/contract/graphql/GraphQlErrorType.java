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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

/**
 * How a GraphQL failure is classified for the caller.
 *
 * <p>
 * GraphQL answers {@code 200 OK} even when a field fails, so the status
 * code carries no meaning and the classification must travel in the
 * error itself. These constants are the neutral vocabulary the framework
 * maps its own exceptions onto; a transport binding then renders each one
 * in whatever form its engine expects.
 * </p>
 *
 * <p>
 * The set deliberately mirrors the categories a REST surface already
 * distinguishes, so an entity exposed over both transports reports the
 * same failure the same way on each.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlError error = GraphQlError.of(GraphQlErrorType.NOT_FOUND, "No Order with that id");
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlError
 * @since  0.9.0
 */
public enum GraphQlErrorType {

    /**
     * The request was malformed or carried an invalid argument — the
     * caller must change it before retrying.
     */
    BAD_REQUEST,

    /** The caller is not authenticated. */
    UNAUTHORIZED,

    /** The caller is authenticated but not permitted. */
    FORBIDDEN,

    /** No entity matched the identifier or criteria given. */
    NOT_FOUND,

    /**
     * The write conflicted with the current state — a stale version, a
     * duplicate business key, or a transition the state machine forbids.
     */
    CONFLICT,

    /**
     * A service the request depends on failed — the request was sound and
     * may be retried unchanged. The message names neither the service nor
     * its answer.
     */
    UNAVAILABLE,

    /**
     * The failure was not caused by the request. The message is
     * deliberately generic so that an unexpected server fault never
     * leaks internal detail to the caller.
     */
    INTERNAL_ERROR
}
