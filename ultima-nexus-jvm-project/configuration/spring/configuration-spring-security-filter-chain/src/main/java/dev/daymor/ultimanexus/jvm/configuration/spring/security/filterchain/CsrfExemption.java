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

import java.util.List;

/**
 * Names routes whose state-changing requests prove themselves by something
 * other than the browser's session, and so are not asked for the anti-forgery
 * token.
 *
 * <p>
 * The chain asks every state-changing request carried by a session for the
 * token. A route whose request is authorised by a secret the request itself
 * carries — a one-time code and its proof-key verifier, a signed webhook, a
 * credential in the {@code Authorization} header — cannot be forged by another
 * site, which never holds that secret, and a caller that is not a browser page
 * has no token to send. Declaring such a route here exempts it on both stacks;
 * every other route stays protected. A route that reads the session to decide
 * who is acting must never be declared.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * CsrfExemption codeExchangeCarriesItsOwnProof() {
 *
 *     return () -> List.of("/auth/federated/token");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainProperties.CsrfPolicy
 * @since  0.9.0
 */
@FunctionalInterface
public interface CsrfExemption {

    /**
     * The exempted routes, as path patterns from the application root.
     *
     * {@snippet :
     *
     * List<String> exempted = exemption.pathPatterns(); // ["/auth/federated/token"]
     * }
     *
     * @return The patterns, never {@code null}.
     */
    List<String> pathPatterns();
}
