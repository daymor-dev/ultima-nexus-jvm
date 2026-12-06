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

import org.jspecify.annotations.Nullable;

/**
 * Runtime configuration for RFC 9457 problem-detail responses.
 *
 * <p>
 * Instances of this record are constructed by Spring Boot when
 * binding {@code ultima-nexus.errors.*} application properties.
 * The single setting — {@link #baseUri()} — opts the framework into
 * emitting an RFC 9457 {@code type} URI on every response that
 * names a recognised problem slug. When unset (the default), the
 * {@code type} member is omitted from the body, which RFC 9457
 * treats as equivalent to {@code about:blank} — "no additional type
 * information available". This lets adopters point at their own
 * documentation site without the framework prescribing a host.
 * </p>
 *
 * <pre>{@code
 * ultima-nexus.errors.base-uri = https://docs.example.com/errors/
 * }</pre>
 *
 * @param  baseUri the absolute URI prefix appended with a problem
 *                 slug to form the response {@code type}; when
 *                 {@code null} or blank, no {@code type} is emitted.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record ErrorResponseProperties(@Nullable String baseUri) {

    /**
     * The defaults applied when the application supplies no
     * {@code ultima-nexus.errors.*} properties — no base URI, so no
     * {@code type} member is emitted.
     */
    public static final ErrorResponseProperties DEFAULTS = new ErrorResponseProperties(null);

    /**
     * Returns whether a base URI has been configured.
     *
     * @return {@code true} when {@link #baseUri()} is non-null and
     *         non-blank.
     */
    public boolean hasBaseUri() {

        return baseUri != null && !baseUri.isBlank();
    }
}
