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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The answer an {@link ErrorMapping} on an exception class prescribes, validated and ready for a transport.
 *
 * <p>
 * Every transport reads the mapping through here, so the status, the code and the wording are the same on a servlet
 * controller, a reactive one, a gRPC procedure and a GraphQL field.
 * </p>
 *
 * {@snippet :
 *
 * Optional<MappedError> mapped = MappedError.of(failure);
 * }
 *
 * @param  status  the HTTP status, 400 to 599.
 * @param  code    the stable code.
 * @param  message what the caller is told.
 * @author         Malcolm Rozé
 * @see            ErrorMapping
 * @since          0.9.0
 */
public record MappedError(int status, String code, String message) {

    /** What a plain exception without a wording of its own tells the caller. */
    public static final String DEFAULT_MESSAGE = "The request could not be completed";

    /** The lowest status an error can carry. */
    private static final int LOWEST_STATUS = 400;

    /** The highest status an error can carry. */
    private static final int HIGHEST_STATUS = 599;

    /** What a code may look like, so it is safe in a header, a JSON title and a log line. */
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_.:-]{1,64}");

    /**
     * Reads the mapping of a failure's class.
     *
     * {@snippet :
     *
     * MappedError.of(new NoMatchingTracks()).ifPresent(mapped -> respond(mapped.status(), mapped.code()));
     * }
     *
     * @param  failure the failure.
     * @return         the mapping, or empty when the class carries none or one a transport could not carry.
     */
    public static Optional<MappedError> of(final Throwable failure) {

        final ErrorMapping mapping = failure.getClass().getAnnotation(ErrorMapping.class);

        if (mapping == null
            || mapping.status() < LOWEST_STATUS
            || mapping.status() > HIGHEST_STATUS
            || !CODE.matcher(mapping.code()).matches()) {

            return Optional.empty();
        }
        return Optional.of(new MappedError(mapping.status(), mapping.code(), wording(mapping, failure)));
    }

    /**
     * The family of the status, for a transport with its own vocabulary.
     *
     * {@snippet :
     *
     * ErrorKind kind = MappedError.of(failure).orElseThrow().kind();
     * }
     *
     * @return the family.
     */
    public ErrorKind kind() {

        return ErrorKind.ofStatus(status);
    }

    private static String wording(final ErrorMapping mapping, final Throwable failure) {

        if (!mapping.message().isBlank()) {

            return mapping.message();
        }

        if (failure instanceof final BaseException framework && framework.getMessage() != null) {

            return framework.getMessage();
        }
        return DEFAULT_MESSAGE;
    }
}
