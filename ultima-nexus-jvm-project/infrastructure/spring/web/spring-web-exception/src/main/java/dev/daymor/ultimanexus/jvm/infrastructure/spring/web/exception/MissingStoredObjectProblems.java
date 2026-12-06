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

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

/**
 * Builds the RFC 9457 problem detail a web stack answers a stored file whose
 * object is missing in the store with.
 *
 * <p>
 * Shared by the servlet and the reactive exception handlers, so a row whose
 * object is gone answers exactly as a missing row does: {@code 404} with the
 * framework's not-found wording and code. The caller cannot act on the
 * difference between the two, and the body never names the bucket or key.
 * </p>
 *
 * {@snippet :
 * MissingStoredObjectProblems.classify(failure).ifPresent(problem -> respond(problem.getStatus(), problem));
 * }
 *
 * @author Malcolm Rozé
 * @see    StoredObjectNotFoundException
 * @since  0.9.0
 */
public final class MissingStoredObjectProblems {

    private MissingStoredObjectProblems() {

        // Not instantiable
    }

    /**
     * Classifies a failure and returns the problem detail answering it when a
     * missing stored object caused it.
     *
     * {@snippet :
     *
     * ProblemDetail problem = MissingStoredObjectProblems.classify(failure).orElse(null); // 404 for a missing object
     * }
     *
     * @param  failure the failure an operation raised.
     * @return         the {@code 404} problem detail, or empty when no missing
     *                 stored object is in the cause chain.
     */
    public static Optional<ProblemDetail> classify(final Throwable failure) {

        if (!StoredObjectNotFoundException.isCauseOf(failure)) {

            return Optional.empty();
        }
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, SafeMessage.NOT_FOUND);
        problem.setTitle(SafeMessage.NOT_FOUND_CODE);
        return Optional.of(problem);
    }
}
