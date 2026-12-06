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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.server.csrf.CsrfWebFilter;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.CsrfPolicy;

/**
 * Decides when both chains protect against cross-site request forgery, and
 * which requests that protection leaves alone.
 *
 * <p>
 * A forged request rides on a credential the browser attaches by itself — a
 * session cookie. Wherever the chain keeps one, which is whenever an
 * interactive sign-in is configured, every state-changing request carried by
 * it must present the anti-forgery token as well. {@code SameSite} on the
 * cookie narrows when the browser attaches it, but it is defence in depth,
 * never the control: a sibling subdomain is "same site", and older or
 * embedded browsers ignore the attribute.
 * </p>
 *
 * <p>
 * A request presenting an {@code Authorization} header is exempt. No browser
 * attaches that header to a request another site caused; a page can only set
 * it through a script, which the cross-origin rules refuse without the
 * application's consent. A bearer token is therefore never forgeable the way a
 * cookie is — which is also why a bearer token read from a cookie is only ever
 * accepted on a safe method: see {@link #isSafeMethod(String)}.
 * </p>
 *
 * {@snippet :
 *
 * // ultima-nexus.security.filter-chain.csrf = AUTO (default)
 * boolean protect = CsrfProtection.applies(CsrfPolicy.AUTO, interactiveLogin);
 * }
 *
 * @author Malcolm Rozé
 * @see    CsrfPolicy
 * @since  0.9.0
 */
final class CsrfProtection {

    /**
     * The methods that must never change state, and therefore need no
     * anti-forgery token — the set Spring Security's own CSRF filters leave
     * alone.
     */
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private CsrfProtection() {

        // Not instantiable
    }

    /**
     * Whether the chain protects against cross-site request forgery.
     *
     * @param  policy      The configured policy.
     * @param  interactive The interactive sign-in the chain carries, or
     *                     {@code null} when it keeps no session.
     * @return             Whether state-changing requests carried by a
     *                     session need the anti-forgery token.
     */
    static boolean applies(final CsrfPolicy policy, final @Nullable InteractiveLoginRequirement interactive) {

        return switch (policy) {

            case AUTO -> interactive != null;
            case ENABLED -> true;
            case DISABLED -> false;
        };
    }

    /**
     * Whether a method is one no request may change state with.
     *
     * @param  method The HTTP method.
     * @return        Whether it is safe.
     */
    static boolean isSafeMethod(final String method) {

        return SAFE_METHODS.contains(method);
    }

    /**
     * The route patterns every declared exemption names, in declaration
     * order.
     *
     * @param  exemptions The declared exemptions.
     * @return            The patterns.
     */
    static String[] exemptPatterns(final List<CsrfExemption> exemptions) {

        return exemptions.stream().flatMap(exemption -> exemption.pathPatterns().stream()).toArray(String[]::new);
    }

    /**
     * The reactive exchanges the protection applies to: a state-changing
     * method, without an {@code Authorization} header, on a route no
     * exemption names.
     *
     * @param  exemptPatterns The routes declared exempt.
     * @return                The matcher.
     */
    static ServerWebExchangeMatcher reactiveProtected(final String... exemptPatterns) {

        final ServerWebExchangeMatcher headerAuthenticated = exchange -> {

            if (exchange.getRequest().getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {

                return ServerWebExchangeMatcher.MatchResult.match();
            }

            return ServerWebExchangeMatcher.MatchResult.notMatch();
        };
        final List<ServerWebExchangeMatcher> required = new ArrayList<>();
        required.add(CsrfWebFilter.DEFAULT_CSRF_MATCHER);
        required.add(new NegatedServerWebExchangeMatcher(headerAuthenticated));

        if (exemptPatterns.length > 0) {

            required.add(new NegatedServerWebExchangeMatcher(ServerWebExchangeMatchers.pathMatchers(exemptPatterns)));
        }

        return new AndServerWebExchangeMatcher(required);
    }
}
