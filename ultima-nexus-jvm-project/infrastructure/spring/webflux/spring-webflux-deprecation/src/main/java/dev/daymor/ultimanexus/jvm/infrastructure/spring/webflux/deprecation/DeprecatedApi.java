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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runtime marker driving the RFC 9745 {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288
 * {@code Link; rel="successor-version"} response headers of a reactive controller, read at request time by
 * {@link DeprecationHeaderWebFilter}.
 *
 * <p>
 * It is the reactive peer of the servlet stack's marker of the same name and the same attributes. Legal on a
 * controller class (the code generator stamps it on every reactive controller whose entity carries
 * {@code @ApiMeta(deprecated = true)}) and on a single handler method; the method-level annotation wins, and a
 * method carrying a no-attribute {@code @DeprecatedApi()} opts out of the class-level headers.
 * </p>
 *
 * <p>
 * Values are ISO-8601 dates; an empty value skips the matching header. The framework never synthesises a
 * deprecation date from the request time: it is a property of the API contract, not of a request. For springdoc to
 * flag the operation {@code deprecated: true} in the specification, the entity declares
 * {@code @ApiMeta(deprecated = true)} and the processor adds the standard {@code @Operation(deprecated = true)}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecationHeaderWebFilter
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.RUNTIME)
public @interface DeprecatedApi {

    /**
     * ISO-8601 date the endpoint became deprecated, or empty to skip the {@code Deprecation} header.
     *
     * @return the deprecation date
     */
    String deprecatedSince() default "";

    /**
     * ISO-8601 date the endpoint will be removed (RFC 8594), or empty to skip the {@code Sunset} header.
     *
     * @return the sunset date
     */
    String sunsetAt() default "";

    /**
     * URL of the successor version (RFC 8288), or empty to skip the {@code Link; rel="successor-version"} header.
     *
     * @return the successor URL
     */
    String replacedBy() default "";
}
