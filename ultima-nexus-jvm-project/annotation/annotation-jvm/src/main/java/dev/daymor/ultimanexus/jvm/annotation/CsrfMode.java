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

/**
 * CSRF protection mode for a {@link Secured} entity's generated
 * controllers.
 *
 * <p>
 * The {@link #DISABLED} default matches the stateless JWT
 * resource-server pattern the framework's default
 * {@code SecurityFilterChain} ships: every request carries its
 * authentication token in the {@code Authorization} header, so
 * cross-site request forgery is structurally impossible and the
 * CSRF filter would only add latency. The cookie and header
 * variants exist for the small number of generated controllers
 * that legitimately need to interoperate with a session-bearing
 * front-end (e.g. a server-rendered admin console mounted under
 * the same origin as the API).
 * </p>
 *
 * <p>
 * The selected mode propagates to the generated
 * {@code {Entity}Controller}'s
 * {@code @org.springframework.security.web.csrf.CsrfTokenRepository}
 * wiring; selection is a per-entity codegen decision rather than a
 * runtime override because flipping the CSRF policy at runtime
 * would silently change the contract the client expects.
 * </p>
 *
 * {@snippet :
 * // Stateless JWT API — CSRF off (default).
 * @GenerateStack
 * @Secured(readRoles = "USER", writeRoles = "ADMIN")
 * public record Order(@Nullable UUID id, BigDecimal total) {}
 *
 * // Session-cookie admin console — CSRF token in a cookie.
 * @GenerateStack
 * @Secured(writeRoles = "ADMIN", csrf = CsrfMode.COOKIE)
 * public record DevSeed(@Nullable UUID id, String label) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured#csrf()
 * @since  0.9.0
 */
public enum CsrfMode {

    /**
     * CSRF protection is disabled for the entity's controllers.
     *
     * <p>
     * The right default for stateless JWT resource servers — the
     * {@code Authorization} bearer header is the authentication
     * vector and no cookie session is carried.
     * </p>
     */
    DISABLED,

    /**
     * CSRF protection is enabled and the token is stored in a
     * cookie ({@code XSRF-TOKEN} by default).
     *
     * <p>
     * Use when the front-end is a same-origin browser application
     * (server-rendered or single-page) that reads the cookie value
     * via JavaScript and echoes it back as the
     * {@code X-XSRF-TOKEN} header.
     * </p>
     */
    COOKIE,

    /**
     * CSRF protection is enabled and the token is exchanged via a
     * dedicated request header.
     *
     * <p>
     * Use when the front-end retrieves the token via a separate
     * {@code GET /csrf} endpoint and submits it on subsequent
     * mutating requests — typically a hybrid mobile / desktop
     * client that cannot read cookies set by the server.
     * </p>
     */
    HEADER
}
