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

import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Base exception for handling HTTP-related errors in the web layer.
 *
 * <p>
 * {@code WebException} extends {@link BaseException} to carry additional
 * HTTP-specific information such as the status code, a problem-type URI,
 * and optional properties. Subclasses represent specific HTTP error
 * scenarios and can be converted to a standardised {@link WebError}
 * response via {@link #toError()} or {@link #toWebError(String)}.
 * </p>
 *
 * {@snippet :
 * public class YourException extends WebException {
 *
 *     public YourException(final int status, final String detail, final Throwable cause) {
 *
 *         super(YOUR_STATUS, "EXCEPTION_TITLE", detail, cause);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
@Getter
public class WebException extends BaseException {

    @Serial
    private static final long serialVersionUID = 4964617777949752018L;

    /**
     * A URI reference that identifies the problem type.
     */
    @Nullable
    private final URI type;

    /**
     * The HTTP status code of the exception.
     */
    private final int status;

    /**
     * A map of additional properties to include in the problem detail.
     */
    @Nullable
    private final Map<String, Object> properties;

    /**
     * Constructs a new BaseWebException with the given parameters.
     *
     * @param status The HTTP status code of the exception.
     * @param title  A short, human-readable summary of the problem type.
     * @param detail A human-readable explanation specific to this occurrence
     *               of the problem.
     */
    protected WebException(final int status, final String title, final String detail) {

        this(status, title, detail, null);
    }

    /**
     * Constructs a new BaseWebException with the given parameters and throwable
     * cause.
     *
     * @param status The HTTP status code of the exception.
     * @param title  A short, human-readable summary of the problem type.
     * @param detail A human-readable explanation specific to this occurrence
     *               of the problem.
     * @param cause  The cause of the exception as a Throwable.
     */
    protected WebException(final int status, final String title, final String detail, @Nullable final Throwable cause) {

        super(title, detail, cause);
        this.status = status;
        type = null;
        properties = null;
    }

    /**
     * Constructs a new BaseWebException with the given parameters.
     *
     * @param status     The HTTP status code of the exception.
     * @param type       A URI reference that identifies the problem type.
     * @param title      A short, human-readable summary of the problem type.
     * @param detail     A human-readable explanation specific to this
     *                   occurrence of the problem.
     * @param properties A map of additional properties to include in the
     *                   problem detail.
     */
    protected WebException(
        final int status, @Nullable final URI type, final String title, final String detail,
        @Nullable final Map<String, Object> properties) {

        this(status, type, title, detail, properties, null);
    }

    /**
     * Constructs a new BaseWebException with the given parameters and throwable
     * cause.
     *
     * @param status     The HTTP status code of the exception.
     * @param type       A URI reference that identifies the problem type.
     * @param title      A short, human-readable summary of the problem type.
     * @param detail     A human-readable explanation specific to this
     *                   occurrence of the problem.
     * @param properties A map of additional properties to include in the
     *                   problem detail.
     * @param cause      The cause of the exception as a Throwable.
     */
    protected WebException(
        final int status, @Nullable final URI type, final String title, final String detail,
        @Nullable final Map<String, Object> properties, @Nullable final Throwable cause) {

        super(title, detail, cause);
        this.status = status;
        this.type = type;

        if (properties != null) {

            this.properties = Map.copyOf(properties);
        } else {

            this.properties = null;
        }
    }

    @Override
    public WebError toError() {

        return toWebError(null);
    }

    /**
     * Converts this exception to a {@link WebError}.
     *
     * @param  path The request path where the exception occurred.
     * @return      A {@link WebError} representation of this
     *              exception.
     */
    public WebError toWebError(@Nullable final String path) {

        final WebError.WebErrorBuilder<?,
            ?> builder = WebError.builder()
                .status(getStatus())
                .code(getCode())
                .message(getMessage())
                .type(getType())
                .properties(getProperties());

        if (path != null) {

            builder.instance(URI.create(path));
        }

        return builder.build();
    }
}
