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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

/**
 * Declares HTTP routes that must be reachable without authentication.
 *
 * <p>
 * Every route the framework's filter chain knows about is derived from an
 * entity's {@code @Secured} rules, and everything else falls to the
 * catch-all. That leaves no way to express the one route an application
 * always needs open: the endpoint that <em>issues</em> credentials cannot
 * require the credential it issues. A sign-in endpoint, a public health
 * probe, a webhook receiver and a password-reset callback all share that
 * shape.
 * </p>
 *
 * <p>
 * Before this contract the only way to open a route was a hand-written
 * {@code HttpSecurityCustomizer} that reached into Spring Security's DSL,
 * which made a vendor-neutral declaration into vendor-specific
 * configuration. A bean implementing this interface says only <em>which
 * routes are public</em>; the chain decides how to express that, so the
 * same declaration holds if the authorisation surface changes.
 * </p>
 *
 * <p>
 * By default, paths are matched relative to the API prefix, exactly as
 * {@link EntitySecurityContribution#basePath()} is — a contribution
 * naming {@code /auth/sign-in} opens {@code /api/auth/sign-in} when the
 * prefix is {@code /api}. Declaring the prefix in the path would break
 * the moment an application changed it.
 * </p>
 *
 * <p>
 * A few routes are not the API's and are served at a fixed address whatever
 * the prefix is — the OAuth2 authorization and callback endpoints a provider
 * redirects a browser to are the usual case. Declare those with
 * {@link #atApplicationRoot(List)}, which opens the paths exactly as written.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * PublicEndpointContribution signInIsPublic() {
 *
 *     return () -> List.of("/auth/sign-in");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySecurityContribution
 * @since  0.9.0
 */
@FunctionalInterface
public interface PublicEndpointContribution {

    /**
     * The routes to open, relative to {@link #root()} — the API prefix
     * unless the contribution states otherwise.
     *
     * <p>
     * Ant-style patterns are supported, so {@code /webhooks/**} opens a
     * whole subtree. An empty list contributes nothing.
     * </p>
     *
     * @return The public route patterns; never {@code null}.
     */
    List<String> publicPaths();

    /**
     * What {@link #publicPaths()} are relative to.
     *
     * <p>
     * The API prefix unless the contribution says otherwise; only a
     * contribution created with {@link #atApplicationRoot(List)} opens paths at
     * the application root.
     * </p>
     *
     * {@snippet :
     *
     * String pattern = contribution.root().prefix("/api") + path;
     * }
     *
     * @return The root the paths are resolved against.
     */
    default PublicEndpointRoot root() {

        return PublicEndpointRoot.API_PREFIX;
    }

    /**
     * A contribution opening paths served at the application root, outside
     * the API prefix.
     *
     * {@snippet :
     *
     * @Bean
     * PublicEndpointContribution providerCallbackIsPublic() {
     *
     *     // Opens /login/oauth2/code/**, not /api/login/oauth2/code/**.
     *     return PublicEndpointContribution.atApplicationRoot(List.of("/login/oauth2/code/**"));
     * }
     * }
     *
     * @param  paths The absolute route patterns to open; Ant-style patterns
     *               are supported.
     * @return       The contribution.
     */
    static PublicEndpointContribution atApplicationRoot(final List<String> paths) {

        return new ApplicationRootPublicEndpoints(paths);
    }
}
