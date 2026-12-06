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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.HttpSecurityCustomizer;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.InteractiveLoginRequirement;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainAutoConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a Vaadin frontend keeps working on a chain that protects against
 * cross-site request forgery, and that nothing else loses the protection.
 *
 * <p>
 * Driven through the real chain: a request the anti-forgery check refuses
 * answers {@code 403}; one it lets through and nobody authenticates answers
 * {@code 401}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaadinCsrfAutoConfigTest {

    /** The query parameter Vaadin marks its internal requests with. */
    private static final String REQUEST_TYPE = "v-r";

    /** The chain, with an interactive sign-in so it keeps a session, and the Vaadin exemption. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(VaadinAndSignInConfig.class);

    @Test
    void shouldLetVaadinInternalRequestPassTheAntiForgeryCheck() {

        runner.run(context -> assertThat(post(context.getBean(SecurityFilterChain.class), "uidl"))
            .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldKeepProtectingEveryOtherRequest() {

        runner.run(context -> assertThat(post(context.getBean(SecurityFilterChain.class), null))
            .isEqualTo(HttpServletResponse.SC_FORBIDDEN));
    }

    private static int post(final SecurityFilterChain chain, final @Nullable String requestType)
        throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/");

        if (requestType != null) {

            request.setParameter(REQUEST_TYPE, requestType);
        }
        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request, response, new MockFilterChain());

        return response.getStatus();
    }

    /** The exemption the auto-configuration installs, over a stand-in for Vaadin's recognition of its requests. */
    @Configuration
    static class VaadinAndSignInConfig {

        @Bean
        HttpSecurityCustomizer vaadinExemption() {

            return VaadinCsrfAutoConfig.exempting(request -> request.getParameter(REQUEST_TYPE) != null);
        }

        @Bean
        InteractiveLoginRequirement interactiveLogin() {

            return () -> "/oauth2/authorization/google";
        }
    }
}
