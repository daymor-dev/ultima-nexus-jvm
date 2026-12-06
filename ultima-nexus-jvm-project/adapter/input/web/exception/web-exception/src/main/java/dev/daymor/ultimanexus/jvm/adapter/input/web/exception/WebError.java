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

package dev.daymor.ultimanexus.jvm.adapter.input.web.exception;

import java.io.Serial;
import java.net.URI;
import java.util.Map;
import java.util.Objects;

import lombok.Getter;
import lombok.SuperBuilder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.BaseError;

/**
 * Immutable data transfer object representing an HTTP problem detail
 * response conforming to RFC 9457.
 *
 * <p>
 * {@code WebError} extends {@link BaseError} with HTTP-specific fields
 * such as {@code status}, {@code type}, {@code instance}, and
 * {@code properties}. It can be built with the Lombok-generated
 * builder or constructed directly, and is typically produced by
 * {@link WebException#toWebError(String)}.
 * </p>
 *
 * {@snippet :
 *
 * WebError error = WebError.builder()
 *     .status(404)
 *     .code("not_found")
 *     .message("Company not found")
 *     .type(URI.create("/errors/not-found"))
 *     .instance(URI.create("/api/companies/123"))
 *     .build();
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseError
 * @see    <a href="https://datatracker.ietf.org/doc/html/rfc9457">RFC 9457</a>
 * @since  0.9.0
 */
@Getter
@SuperBuilder(toBuilder = true)
public final class WebError extends BaseError {

    @Serial
    private static final long serialVersionUID = -5255778644904719904L;

    /**
     * The default URI for the problem type when none is specified.
     */
    private static final URI ABOUT_BLANK = URI.create("about:blank");

    /**
     * Minimum valid HTTP status code.
     */
    private static final int MIN_STATUS_CODE = 100;

    /**
     * Maximum valid HTTP status code.
     */
    private static final int MAX_STATUS_CODE = 599;

    /**
     * The problem type URI.
     * Should provide a human-readable documentation for the error type if
     * necessary.
     */
    @Nullable
    private final URI type;

    /**
     * The problem status code.
     */
    private final int status;

    /**
     * The problem instance URI.
     * This URI identifies the specific occurrence of the problem.
     */
    @Nullable
    private final URI instance;

    /**
     * The problem properties.
     * Additional values to be included in the error response.
     */
    @Nullable
    private final Map<String, Object> properties;

    /**
     * Constructs a new WebError with the given status, title, and detail.
     *
     * @param status The HTTP status code of the exception.
     * @param title  A short, human-readable summary of the problem type.
     * @param detail A human-readable explanation specific to this occurrence
     *               of the problem.
     */
    public WebError(final int status, final String title, final String detail) {

        this(status, null, title, detail, null, null);
    }

    /**
     * Constructs a new WebError with the given parameters.
     *
     * @param status     The HTTP status code of the exception.
     * @param type       The URI reference that identifies the problem type.
     * @param title      A short, human-readable summary of the problem type.
     * @param detail     A human-readable explanation specific to this
     *                   occurrence of the problem.
     * @param instance   A URI reference that identifies the specific
     *                   occurrence of the problem.
     * @param properties A map of additional properties that provide more
     *                   context about the problem.
     */
    public WebError(
        final int status, @Nullable final URI type, final String title, final String detail,
        @Nullable final URI instance, @Nullable final Map<String, Object> properties) {

        super(title, detail);

        if (status >= MIN_STATUS_CODE && status <= MAX_STATUS_CODE) {

            this.status = status;
        } else {

            throw new IllegalArgumentException(
                "Status code must be between " + MIN_STATUS_CODE + " and " + MAX_STATUS_CODE);
        }
        this.type = Objects.requireNonNullElse(type, ABOUT_BLANK);
        this.instance = instance;

        if (properties != null) {

            this.properties = Map.copyOf(properties);
        } else {

            this.properties = null;
        }
    }
}
