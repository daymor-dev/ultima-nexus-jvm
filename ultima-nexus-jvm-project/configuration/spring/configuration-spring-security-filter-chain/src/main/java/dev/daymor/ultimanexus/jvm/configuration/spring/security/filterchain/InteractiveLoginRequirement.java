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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

/**
 * Declares that something on the chain performs a browser-redirect sign-in, so
 * the two defaults such a flow cannot survive are relaxed for it.
 *
 * <p>
 * The framework's chain is built for bearer tokens: it creates no session and
 * answers an unauthenticated request {@code 401} rather than redirecting. Both
 * are right for an API and both break an interactive flow — a redirect-based
 * sign-in has to remember, across the round trip to the provider and back,
 * which authorization request it issued and where the person was going, and a
 * browser sent {@code 401} shows an error instead of the provider's page.
 * </p>
 *
 * <p>
 * Rather than let the chain guess from what is on the classpath, a
 * contribution states the need explicitly. Presence of one bean is the whole
 * signal; the chain then creates sessions on demand and installs a redirecting
 * entry point. Applications keep the hardened API defaults unless something
 * actually asks for the interactive ones.
 * </p>
 *
 * <p>
 * Adding a bean of this type <strong>widens</strong> the chain, so it is a
 * deliberate act. An application serving only machine clients should never
 * have one, and the federated-login configuration contributes it only when
 * federated login is genuinely configured.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * InteractiveLoginRequirement myLoginNeedsASession() {
 *
 *     return () -> "/login";
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpSecurityCustomizer
 * @since  0.9.0
 */
@FunctionalInterface
public interface InteractiveLoginRequirement {

    /**
     * Where an unauthenticated browser request is sent to sign in.
     *
     * <p>
     * Returned rather than configured centrally because only the mechanism
     * knows its own entry path — the OAuth2 client's differs from a form
     * login's, and a single provider skips the chooser page entirely.
     * </p>
     *
     * @return The path an unauthenticated browser is redirected to.
     */
    String loginPath();
}
