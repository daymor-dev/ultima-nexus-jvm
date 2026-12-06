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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import org.springframework.context.ApplicationContext;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.csrf.CsrfFilter;

/**
 * Reports whether the servlet security chain serving a path protects it
 * against cross-site request forgery.
 *
 * <p>
 * Whether a chain demands the anti-forgery token is decided at startup — by the
 * configured policy and by whether an interactive sign-in gives the chain a
 * session to protect — so a test cannot know it from the entity it exercises.
 * The running chain can: the protection is exactly the presence of a
 * {@link CsrfFilter} in the chain that handles the path. Reading that answers
 * the question the way a request would, without restating the rules that
 * decided it.
 * </p>
 *
 * {@snippet :
 *
 * final boolean enforced = ServletCsrfProbe.enforcedOn(applicationContext, getBasePath());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveCsrfProbe
 * @since  0.9.0
 */
public final class ServletCsrfProbe {

    private ServletCsrfProbe() {

        // Not instantiable
    }

    /**
     * Returns whether the chain that handles the path demands the
     * anti-forgery token.
     *
     * @param  context the running application's context
     * @param  path    the request path, API prefix included
     * @return         {@code true} when the handling chain carries a
     *                 {@link CsrfFilter}; {@code false} when it does not, or
     *                 when no security chain is installed
     */
    public static boolean enforcedOn(final ApplicationContext context, final String path) {

        final FilterChainProxy chains = context.getBeanProvider(FilterChainProxy.class).getIfAvailable();

        return chains != null && chains.getFilters(path).stream().anyMatch(CsrfFilter.class::isInstance);
    }
}
