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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.util.Optional;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;
import dev.daymor.ultimanexus.jvm.application.exception.MappedError;

/**
 * Builds the RFC 9457 problem an {@link ErrorMapping} on an exception class prescribes.
 *
 * <p>
 * The servlet and the reactive handler both answer through here, so a mapped exception has the same status, title and
 * detail on either stack. The detail is the mapped wording; the exception's own message is never part of it unless the
 * exception is a framework one.
 * </p>
 *
 * {@snippet :
 *
 * ProblemDetail problem = MappedErrorProblems.classify(failure).orElse(null);
 * }
 *
 * @author Malcolm Rozé
 * @see    MappedError
 * @since  0.9.0
 */
public final class MappedErrorProblems {

    private MappedErrorProblems() {

        // Not instantiable
    }

    /**
     * Builds the problem of a mapped failure.
     *
     * {@snippet :
     *
     * Optional<ProblemDetail> problem = MappedErrorProblems.classify(new NoMatchingTracks());
     * }
     *
     * @param  failure the failure.
     * @return         the problem, or empty when the failure's class carries no usable mapping.
     */
    public static Optional<ProblemDetail> classify(final Throwable failure) {

        return MappedError.of(failure).map(mapped -> {

            final ProblemDetail problem
                = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(mapped.status()), mapped.message());
            problem.setTitle(mapped.code());
            problem.setProperty(ProblemMembers.CODE, mapped.code());
            return problem;
        });
    }
}
