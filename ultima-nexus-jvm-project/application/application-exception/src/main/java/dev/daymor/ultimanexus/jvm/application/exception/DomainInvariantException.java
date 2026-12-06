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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that a request was syntactically valid but
 * violated a domain invariant enforced by a domain type.
 *
 * <p>
 * Raised when a domain-type canonical constructor (or a similarly
 * positioned domain-side validator) refuses to construct an
 * instance because the supplied scalars combine into an illegal
 * domain state — a negative {@code price} on a {@code Widget}, a
 * blank tenant identifier, a {@code startDate} after
 * {@code endDate}. The request body matched the schema and passed
 * bean validation; the server declines the operation because the
 * resulting domain object would be ill-formed, so the adapter
 * layer maps this to HTTP 422 Unprocessable Entity rather than the
 * 400 Bad Request used for malformed input.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "domain_invariant"}. The
 * framework's generated input adapters catch
 * {@link IllegalArgumentException} from the domain-construction
 * step of the mapper pipeline and re-throw as
 * {@code DomainInvariantException}, so adopters typically do not
 * throw this type by hand — declaring the invariant inside the
 * domain record's canonical constructor is enough. Throw it
 * explicitly when the invariant is enforced outside the
 * constructor (for example, in a domain service).
 * </p>
 *
 * {@snippet :
 *
 * public record Widget(UUID id, String name, double price) {
 *
 *     public Widget {
 *
 *         if (price < 0) {
 *
 *             throw new IllegalArgumentException("price must not be negative (was " + price + ")");
 *         }
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class DomainInvariantException extends BaseException {

    /**
     * Fixed {@code BaseException#getCode()} value carried by every
     * instance — surfaced as the RFC 9457 {@code title} member of
     * the problem-detail body.
     */
    public static final String DOMAIN_INVARIANT_CODE = "domain_invariant";

    @Serial
    private static final long serialVersionUID = 6_174_399_812_503_661_287L;

    /**
     * Constructs a new {@code DomainInvariantException} with the
     * given message.
     *
     * @param message the error message.
     */
    public DomainInvariantException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new {@code DomainInvariantException} with the
     * given message and cause.
     *
     * @param message the error message.
     * @param cause   the cause of the exception as a Throwable.
     */
    public DomainInvariantException(final String message, @Nullable final Throwable cause) {

        super(DOMAIN_INVARIANT_CODE, message, cause);
    }
}
