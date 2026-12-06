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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.io.Serial;

/**
 * The query text was refused before anything was embedded; the endpoint answers {@code 400} with the
 * {@link #code()}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class QueryRejectedException extends RuntimeException {

    /** The query was missing or only white space. */
    public static final String BLANK = "query_blank";

    /** The query was longer than the configured maximum, which it would cost a provider call to find out. */
    public static final String TOO_LONG = "query_too_long";

    @Serial
    private static final long serialVersionUID = 1L;

    /** The machine-readable reason. */
    private final String reason;

    /**
     * Creates the exception.
     *
     * @param code    the machine-readable reason, {@link #BLANK} or {@link #TOO_LONG}.
     * @param message what is wrong, without the query text.
     */
    public QueryRejectedException(final String code, final String message) {

        super(message);
        this.reason = code;
    }

    /**
     * The machine-readable reason.
     *
     * @return {@link #BLANK} or {@link #TOO_LONG}.
     */
    public String code() {

        return reason;
    }
}
