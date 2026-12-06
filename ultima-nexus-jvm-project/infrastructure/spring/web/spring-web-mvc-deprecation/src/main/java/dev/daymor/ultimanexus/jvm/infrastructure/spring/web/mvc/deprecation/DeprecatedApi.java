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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runtime marker driving the RFC 9745 {@code Deprecation}, RFC 8594
 * {@code Sunset}, and RFC 8288 {@code Link; rel="successor-version"}
 * response headers, read at request time by
 * {@link DeprecationHeaderInterceptor}.
 *
 * <p>
 * <b>Targets</b>. Legal on both a controller class and an individual
 * handler method:
 * </p>
 * <ul>
 * <li><b>Class</b> — the framework's code generator stamps this on
 * every generated {@code @RestController} whose entity carries
 * {@code @ApiMeta(deprecated = true)}. Every request handled by
 * that controller carries the headers.</li>
 * <li><b>Method</b> — hand-written controller methods (custom
 * endpoints sitting alongside generated CRUD, or user-defined
 * controllers entirely) can carry it on a single
 * {@code @GetMapping} / {@code @PostMapping} / … to deprecate that
 * one operation without touching the rest of the controller.</li>
 * </ul>
 *
 * <p>
 * <b>Resolution order</b>. The interceptor reads the
 * <b>method-level</b> annotation first; if none is present it falls
 * back to the <b>class-level</b> annotation. A method that carries
 * its own {@code @DeprecatedApi} therefore fully overrides any
 * class-level marker for that one request — including the case
 * where the method opts out of class-level deprecation by carrying
 * a no-arg {@code @DeprecatedApi()} with every field blank (no
 * headers emitted for that method).
 * </p>
 *
 * <p>
 * <b>Spec-side</b>. For springdoc to flag the operation as
 * {@code deprecated: true} in the OpenAPI document, add the
 * standard JDK {@link Deprecated @Deprecated} annotation next to
 * {@code @DeprecatedApi} on the method or class. Springdoc reads
 * JDK {@code @Deprecated} natively; this framework annotation only
 * drives the runtime response headers.
 * </p>
 *
 * <p>
 * Values are ISO-8601 date strings: {@link #deprecatedSince()} is
 * re-encoded as the RFC 9651 sf-date at request time
 * ({@code @<unix-time>}); {@link #sunsetAt()} is re-encoded as an
 * IMF-fixdate; {@link #replacedBy()} is a URL embedded verbatim in
 * the {@code Link; rel="successor-version"} value.
 * </p>
 *
 * <p>
 * Empty strings mean "skip the corresponding header". A class or
 * method carrying {@code @DeprecatedApi} with no
 * {@code deprecatedSince} emits NO {@code Deprecation} header. The
 * framework deliberately does not synthesise a timestamp from the
 * request time: the deprecation date is a semantic property of the
 * API contract, not of any individual request, and inferring it
 * would mislead clients that compute sunset windows from the
 * header.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/tags")
 * public final class TagController {
 *
 *     @GetMapping
 *     public List<Tag> findAll() {
 *
 *         return ...;
 *     }
 *
 *     // Per-method deprecation: only this one endpoint advertises sunset.
 *     @DeprecatedApi(
 *         deprecatedSince = "2026-06-01",
 *         sunsetAt = "2026-12-31",
 *         replacedBy = "https://api.example.com/v2/tags/legacy")
 *     @Deprecated(since = "2026-06-01")
 *     @GetMapping("/legacy")
 *     public List<Tag> findLegacy() {
 *
 *         return ...;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DeprecationHeaderInterceptor
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.RUNTIME)
public @interface DeprecatedApi {

    /**
     * ISO-8601 date the endpoint became deprecated, or empty to
     * skip the {@code Deprecation} header. The framework does not
     * synthesise a fallback timestamp from the request time.
     *
     * @return the deprecation date
     */
    String deprecatedSince() default "";

    /**
     * ISO-8601 date the endpoint will be removed (RFC 8594), or
     * empty to skip the {@code Sunset} header.
     *
     * @return the sunset date
     */
    String sunsetAt() default "";

    /**
     * URL of the successor version (RFC 8288), or empty to skip the
     * {@code Link; rel="successor-version"} header.
     *
     * @return the successor-version URL
     */
    String replacedBy() default "";
}
