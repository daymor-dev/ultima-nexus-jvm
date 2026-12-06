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

import java.util.Set;

import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.ExceptionHandlingConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;

/**
 * Answers a browser and an API client differently when either has to sign in.
 *
 * <p>
 * An application carrying an interactive sign-in still serves machine clients,
 * and the two need opposite answers to the same condition. A browser sent
 * {@code 401} shows an error page instead of the provider's form; an API client
 * sent a redirect receives HTML where it expected a status it can act on —
 * measured on a running application, where a request bearing an invalid token
 * was handed a {@code 302} to Google.
 * </p>
 *
 * <p>
 * The distinction is drawn from the request rather than from configuration,
 * because it is a property of the caller: anything presenting an
 * {@code Authorization} header, or asking for something other than HTML, is
 * treated as an API client.
 * </p>
 *
 * {@snippet :
 *
 * http.exceptionHandling(handling -> InteractiveLoginEntryPoints.applyServlet(handling, loginPath));
 * }
 *
 * @author Malcolm Rozé
 * @see    InteractiveLoginRequirement
 * @since  0.9.0
 */
public final class InteractiveLoginEntryPoints {

    /** The header whose presence marks a caller as a machine client. */
    private static final String AUTHORIZATION = "Authorization";

    private InteractiveLoginEntryPoints() {

        // Not instantiable
    }

    /**
     * Installs the servlet answers on a chain: redirect a browser, answer an
     * API client {@code 401}.
     *
     * <p>
     * Registered as the chain's default entry points rather than as its single
     * explicit one. Spring Security generates its sign-in page only while no
     * explicit entry point is set, and that page is where a browser lands when
     * several providers are configured and where every failed sign-in is sent
     * ({@code /login?error}). With an explicit entry point those requests found
     * no page, required authentication in turn, and were redirected back to
     * the provider — a loop the person could not leave. The last registration
     * answers every remaining caller {@code 401}, so a mechanism that
     * registers its own default later is never reached.
     * </p>
     *
     * {@snippet :
     *
     * http.exceptionHandling(handling -> InteractiveLoginEntryPoints.applyServlet(handling, loginPath));
     * }
     *
     * @param handling  The chain's exception handling.
     * @param loginPath Where an unauthenticated browser is sent to sign in.
     */
    public static void applyServlet(final ExceptionHandlingConfigurer<HttpSecurity> handling, final String loginPath) {

        final MediaTypeRequestMatcher wantsHtml = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);

        // `*/*` is ignored, and this is the line that decides the whole thing. A client that accepts
        // anything has said nothing about being a browser -- test clients, curl and most HTTP libraries
        // send it -- and treating it as a browser answers a script with a redirect it cannot follow.
        // Only an explicit `text/html` earns one.
        wantsHtml.setIgnoredMediaTypes(Set.of(MediaType.ALL));

        // A bearer-token caller is told to authenticate, never redirected: it cannot follow one, and
        // it is registered first so a client sending both an Authorization header and an HTML Accept
        // header still gets the machine answer. Being first also makes the API answer the default,
        // which is the safe one: a status is always interpretable by whatever asked, HTML is not.
        handling.defaultAuthenticationEntryPointFor(apiAnswer(), new RequestHeaderRequestMatcher(AUTHORIZATION));
        handling.defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint(loginPath), wantsHtml);
        handling.defaultAuthenticationEntryPointFor(apiAnswer(), AnyRequestMatcher.INSTANCE);
    }

    /**
     * The answer a machine client gets.
     *
     * @return An entry point answering {@code 401} with the framework's problem body.
     */
    private static AuthenticationEntryPoint apiAnswer() {

        return new ProblemResponses();
    }
}
