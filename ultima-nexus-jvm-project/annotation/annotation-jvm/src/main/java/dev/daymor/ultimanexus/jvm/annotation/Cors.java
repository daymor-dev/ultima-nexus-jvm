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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Per-entity Cross-Origin Resource Sharing (CORS) opt-in, nested
 * inside {@link Secured}.
 *
 * <p>
 * When any attribute is set to a non-default value, the generated
 * {@code {Entity}Controller} is annotated
 * {@code @org.springframework.web.bind.annotation.CrossOrigin}
 * with the matching attribute values. The per-entity annotation
 * overlays the application-wide CORS configuration (driven by the
 * {@code ultima-nexus.cors.*} runtime properties) for routes on
 * this controller only — the global configuration continues to
 * apply to every other route.
 * </p>
 *
 * <p>
 * Leave every attribute at its default to defer entirely to the
 * runtime CORS configuration: the controller emits no
 * {@code @CrossOrigin} and the application-wide
 * {@code CorsConfigurationSource} bean handles every request.
 * The annotation is therefore an explicit per-entity opt-in, not
 * a per-entity disable mechanism (CORS itself is disabled by
 * leaving the runtime configuration unset, not by negating it
 * here).
 * </p>
 *
 * <p>
 * <b>Combination guard</b>: {@code allowCredentials = true} paired
 * with {@code origins = {"*"}} is a Spring 7 runtime error (the
 * CORS specification forbids wildcard origins with credentials).
 * The framework surfaces this at compile time rather than at
 * first pre-flight.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(writeRoles = "ADMIN", cors = @Cors(origins = "https://admin.example.com", methods = {
 *     "GET", "POST", "PUT"
 * }, allowCredentials = true))
 * public record Notification(@Nullable UUID id, String body) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured#cors()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface Cors {

    /**
     * Allowed origins for cross-origin requests. Wildcards are
     * accepted but {@code "*"} is rejected at compile time when
     * paired with {@link #allowCredentials()} {@code = true}.
     *
     * @return the allowed origins, or an empty array to inherit
     *         from the runtime configuration
     */
    String[] origins() default {};

    /**
     * Allowed HTTP methods for the pre-flight handshake. Empty
     * inherits from the runtime configuration (typically every
     * method the controller declares).
     *
     * @return the allowed methods (e.g. {@code "GET"},
     *         {@code "POST"}), or an empty array to inherit
     */
    String[] methods() default {};

    /**
     * Allowed request headers on cross-origin requests. Empty
     * inherits from the runtime configuration.
     *
     * @return the allowed headers, or an empty array to inherit
     */
    String[] headers() default {};

    /**
     * Whether the browser may include credentials (cookies,
     * authorization headers, client certificates) on the
     * cross-origin request. When {@code true}, the
     * {@link #origins()} list must not contain {@code "*"} (see
     * the class-level Javadoc).
     *
     * @return {@code true} to allow credentials
     */
    boolean allowCredentials() default false;
}
