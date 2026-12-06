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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

/**
 * Builds the RFC 9457 problem detail a web stack answers a failed outbound
 * HTTP call with.
 *
 * <p>
 * Shared by the servlet and the reactive exception handlers, so a dependency's
 * failure answers the same on both: {@code 502 Bad Gateway}, the status for a
 * server that could not complete a request because a service it called did not
 * answer as it should. Unclassified, the failure would answer {@code 500} and
 * read as a defect of this server. The body carries only the framework's safe
 * wording — never the service called, its status or its response.
 * </p>
 *
 * {@snippet :
 * UpstreamFailureProblems.classify(failure).ifPresent(problem -> respond(problem.getStatus(), problem));
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientException
 * @since  0.9.0
 */
public final class UpstreamFailureProblems {

    private UpstreamFailureProblems() {

        // Not instantiable
    }

    /**
     * Classifies a failure and returns the problem detail answering it when a
     * failed outbound HTTP call caused it.
     *
     * {@snippet :
     *
     * ProblemDetail problem = UpstreamFailureProblems.classify(failure).orElse(null); // 502 for a call failure
     * }
     *
     * @param  failure the failure an operation raised.
     * @return         the {@code 502} problem detail, or empty when no
     *                 outbound call's failure is in the cause chain.
     */
    public static Optional<ProblemDetail> classify(final Throwable failure) {

        if (!HttpClientException.isCauseOf(failure)) {

            return Optional.empty();
        }
        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, SafeMessage.UPSTREAM_FAILURE);
        problem.setTitle(SafeMessage.UPSTREAM_FAILURE_CODE);
        return Optional.of(problem);
    }
}
